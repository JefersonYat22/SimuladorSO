package uni.edu.pe.kernel;

import uni.edu.pe.hardware.CPU;
import uni.edu.pe.hardware.MMU;
import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.hardware.PageFaultException;
import uni.edu.pe.hardware.ResultadoTraduccionMMU;
import uni.edu.pe.memory.AlgoritmoReemplazo;
import uni.edu.pe.memory.MemoryManager;
import uni.edu.pe.memory.ResultadoReemplazo;
import uni.edu.pe.memory.SwapManager;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.EventoIO;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoSegmento;
import uni.edu.pe.scheduler.AlgoritmoPlanificacion;
import uni.edu.pe.scheduler.CPUScheduler;
import uni.edu.pe.scheduler.Dispatcher;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/**
 * Motor principal del Sistema Operativo (Arquitectura de Núcleo Monolítico Modular por ticks).
 * Integra Job Scheduler, Memory Manager, SwapManager, CPUScheduler, Dispatcher, CPU, MMU,
 * IOManager (5 dispositivos) y generador de localidad de referencia 80/20 + abortos 0.5%.
 */
public final class MotorSO {

    public static final int DURACION_DISCO_SWAP_POR_DEFECTO = 5;
    public static final int INTERVALO_LIMPIEZA_NRU_POR_DEFECTO = 10;
    public static final double PROBABILIDAD_LOCALIDAD_POR_DEFECTO = 0.80;
    public static final double PROBABILIDAD_ABORTO_POR_DEFECTO = 0.005;
    private static final int MAX_LINEAS_CONSOLA = 500;

    private record AccesoMemoria(
            int direccionVirtual,
            boolean escritura,
            int nuevoPcSiHit,
            boolean alcanzaFinText) {}

    private static final String[] MOTIVOS_ABORTO = {
            "Fallo de segmentación fatal (SIGSEGV)",
            "Instrucción ilegal detectada en CPU (SIGILL)",
            "Excepción aritmética o de protección fatal"
    };

    private final MemoriaRAM ram;
    private final MMU mmu;
    private final CPU cpu;
    private final SwapManager swapManager;
    private final MemoryManager memoryManager;
    private final CPUScheduler cpuScheduler;
    private final Dispatcher dispatcher;
    private final IOManager ioManager;
    private final GeneradorProcesos generadorProcesos;
    private final Random random;

    private final List<PCB> procesosKernel = new ArrayList<>();
    private final List<PCB> bandejaCreados = new ArrayList<>();
    private final LinkedList<PCB> colaNuevos = new LinkedList<>();
    private final List<PCB> todosLosProcesosUsuario = new ArrayList<>();
    private final Map<Integer, AccesoMemoria> accesosPendientes = new HashMap<>();
    private final LinkedList<String> consolaEventos = new LinkedList<>();

    private long tickActual = 0L;
    private int duracionDiscoSwap = DURACION_DISCO_SWAP_POR_DEFECTO;
    private int intervaloLimpiezaNruTicks = INTERVALO_LIMPIEZA_NRU_POR_DEFECTO;
    private double probabilidadLocalidadSecuencial = PROBABILIDAD_LOCALIDAD_POR_DEFECTO;
    private double probabilidadAborto = PROBABILIDAD_ABORTO_POR_DEFECTO;

    public MotorSO() {
        this(new Random());
    }

    public MotorSO(Random random) {
        this.random = Objects.requireNonNull(random, "random no puede ser null");
        this.ram = new MemoriaRAM();
        this.mmu = new MMU();
        this.cpu = new CPU();
        this.swapManager = new SwapManager();
        this.memoryManager = new MemoryManager(ram, swapManager, AlgoritmoReemplazo.LRU, random);
        this.cpuScheduler = new CPUScheduler(AlgoritmoPlanificacion.ROUND_ROBIN, 4);
        this.dispatcher = new Dispatcher(cpu, mmu);
        this.ioManager = new IOManager();
        this.generadorProcesos = new GeneradorProcesos(random);
        inicializarKernel();
    }

    private void inicializarKernel() {
        procesosKernel.clear();
        List<PCB> kernel = generadorProcesos.crearProcesosKernel();
        procesosKernel.addAll(kernel);
        memoryManager.inicializarKernel(kernel.get(0), kernel.get(1));
        registrarLog("Kernel inicializado: PID 0 (Idle/System) y PID 1 (Init/Core) fijados en marcos 0..3.");
    }

    /**
     * Genera un lote de 20 procesos en bandeja (estado NUEVO) listos para ser encolados.
     */
    public List<PCB> generarLote20EnBandeja() {
        List<PCB> lote = generadorProcesos.generarLote20();
        bandejaCreados.addAll(lote);
        registrarLog("Generados " + lote.size() + " procesos de usuario en bandeja (NUEVO).");
        return List.copyOf(lote);
    }

    /**
     * Crea un proceso manual en bandeja (estado NUEVO) con porcentajes por defecto (20% DATA, 25% STACK_HEAP).
     */
    public PCB crearProcesoManualEnBandeja(
            String nombre,
            int tamanoEjecutableKb,
            int burstTotal,
            int prioridad) {
        return crearProcesoManualEnBandeja(
                nombre,
                tamanoEjecutableKb,
                burstTotal,
                prioridad,
                GeneradorProcesos.PCT_DATA_MANUAL_POR_DEFECTO,
                GeneradorProcesos.PCT_STACK_HEAP_MANUAL_POR_DEFECTO,
                true
        );
    }

    /**
     * Crea un proceso manual parametrizado en bandeja (estado NUEVO).
     */
    public PCB crearProcesoManualEnBandeja(
            String nombre,
            int tamanoEjecutableKb,
            int burstTotal,
            int prioridad,
            double pctData,
            double pctStackHeap,
            boolean generarEventosIo) {
        PCB manual = generadorProcesos.crearProcesoManual(
                nombre, tamanoEjecutableKb, burstTotal, prioridad, pctData, pctStackHeap, generarEventosIo);
        bandejaCreados.add(manual);
        registrarLog(String.format(
                "Creado proceso manual PID %d (%s): %d KB (DATA=%.0f%%, S/H=%.0f%%), burst=%d, prio=%d.",
                manual.getPid(), manual.getNombre(), tamanoEjecutableKb, pctData, pctStackHeap, burstTotal, prioridad));
        return manual;
    }

    /**
     * Pasa los procesos creados en bandeja a la cola de admisión (NUEVO) para su ejecución.
     */
    public int iniciarEjecucionBandeja() {
        if (bandejaCreados.isEmpty()) {
            return 0;
        }
        int cantidad = bandejaCreados.size();
        agregarProcesosANuevo(bandejaCreados);
        bandejaCreados.clear();
        return cantidad;
    }

    public void agregarProcesoANuevo(PCB proceso) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (proceso.isProcesoSistema()) {
            throw new IllegalArgumentException("No se puede encolar un proceso del Kernel como usuario");
        }
        if (proceso.getEstado() != EstadoProceso.NUEVO) {
            throw new IllegalStateException("El proceso debe estar en estado NUEVO: PID " + proceso.getPid());
        }
        colaNuevos.addLast(proceso);
        if (!todosLosProcesosUsuario.contains(proceso)) {
            todosLosProcesosUsuario.add(proceso);
        }
    }

    public void agregarProcesosANuevo(List<PCB> procesos) {
        Objects.requireNonNull(procesos, "procesos no puede ser null");
        for (PCB proceso : procesos) {
            agregarProcesoANuevo(proceso);
        }
        registrarLog("Encolados " + procesos.size() + " procesos en cola de admisión (NUEVO).");
    }

    /**
     * Ejecuta el paso de Job Scheduler + Memory Manager: admite procesos NUEVO a LISTO
     * mediante Paginación por Demanda Pura (0 marcos en RAM, páginas reservadas en Swap).
     */
    public int admitirProcesosNuevos() {
        int admitidos = 0;
        boolean despertarEvaluacion = false;
        while (!colaNuevos.isEmpty()) {
            PCB candidato = colaNuevos.removeFirst();
            memoryManager.admitirProcesoPorDemanda(candidato, (int) tickActual);
            cpuScheduler.encolarListo(candidato);
            registrarLog(String.format(
                    "JobScheduler: PID %d (%s) admitido NUEVO -> LISTO (%d págs en Swap, 0 marcos RAM).",
                    candidato.getPid(), candidato.getNombre(), candidato.getTotalPaginas()));
            admitidos++;
            despertarEvaluacion = true;
        }
        if (despertarEvaluacion && !cpu.estaLibre()) {
            evaluarApropiacionConLog();
        }
        return admitidos;
    }

    /**
     * Ejecuta 1 tick discreto de reloj completo del sistema operativo.
     */
    public long tick() {
        tickActual++;

        // 0. Admisión Job Scheduler (NUEVO -> LISTO con 0 marcos en RAM)
        admitirProcesosNuevos();

        // 1. Procesar controladores de E/S y Disco_Swap (IO_COMPLETE -> LISTO)
        boolean huboDespertares = procesarInterrupcionesIO();

        // 2. Re-planificación si hubo despertados o despacho si la CPU está libre
        if (huboDespertares && !cpu.estaLibre()) {
            evaluarApropiacionConLog();
        }
        if (cpu.estaLibre()) {
            PCB despachado = dispatcher.despacharSiguienteSiCpuLibre(cpuScheduler, (int) tickActual);
            if (despachado != null) {
                registrarLog(String.format(
                        "Dispatcher: Context Switch -> PID %d (%s) entra a CPU (PC=0x%04X).",
                        despachado.getPid(), despachado.getNombre(), despachado.getPcVirtual()));
            }
        }

        // Contabilizar espera de los procesos que permanecen en LISTO este tick
        cpuScheduler.registrarTickEspera();

        // 3. Ejecutar 1 ciclo de instrucción / acceso a memoria en CPU + MMU
        ejecutarCicloCpu();

        // 4. Interrupción periódica de reloj para NRU: limpia bit_R = 0 cada N ticks
        if (memoryManager.getAlgoritmoReemplazo() == AlgoritmoReemplazo.NRU
                && tickActual % intervaloLimpiezaNruTicks == 0) {
            int limpiados = memoryManager.limpiarBitsReferenciaUsuario();
            if (limpiados > 0) {
                registrarLog(String.format(
                        "Reloj NRU (cada %d ticks): bit_R = 0 aplicado a %d páginas residentes.",
                        intervaloLimpiezaNruTicks, limpiados));
            }
        }

        return tickActual;
    }

    private boolean procesarInterrupcionesIO() {
        List<SolicitudIO> completadas = ioManager.actualizarDispositivos();
        for (SolicitudIO sol : completadas) {
            PCB proc = sol.getProceso();
            if (sol.esSwapIn()) {
                memoryManager.completarSwapIn(
                        proc,
                        sol.getPaginaSolicitada(),
                        sol.getMarcoReservado(),
                        tickActual
                );
                proc.transicionarA(EstadoProceso.LISTO);
                cpuScheduler.encolarListo(proc);
                registrarLog(String.format(
                        "IO_COMPLETE [Disco_Swap]: PID %d pág %d -> marco %d; estado BLOQUEADO -> LISTO.",
                        proc.getPid(), sol.getPaginaSolicitada(), sol.getMarcoReservado()));
            } else {
                proc.transicionarA(EstadoProceso.LISTO);
                cpuScheduler.encolarListo(proc);
                registrarLog(String.format(
                        "IO_COMPLETE [%s]: PID %d (%s) BLOQUEADO -> LISTO.",
                        sol.getDispositivo().getNombreMostrado(), proc.getPid(), proc.getNombre()));
            }
        }
        return !completadas.isEmpty();
    }

    private void evaluarApropiacionConLog() {
        PCB anterior = cpu.getProcesoActivo();
        PCB nuevo = dispatcher.evaluarApropiacion(cpuScheduler, (int) tickActual);
        if (nuevo != null && anterior != null && anterior != nuevo) {
            registrarLog(String.format(
                    "Planificador [%s]: PID %d apropiado -> LISTO; entra PID %d (%s).",
                    cpuScheduler.getAlgoritmo().getNombreMostrado(),
                    anterior.getPid(),
                    nuevo.getPid(),
                    nuevo.getNombre()));
        }
    }

    private void ejecutarCicloCpu() {
        PCB activo = cpu.getProcesoActivo();
        if (activo == null) {
            cpu.registrarTick(false);
            return;
        }

        cpu.registrarTick(true);
        AccesoMemoria acceso = determinarAccesoMemoria(activo);
        activo.registrarAccesoMemoria();

        ResultadoTraduccionMMU traduccion;
        try {
            traduccion = mmu.traducir(acceso.direccionVirtual(), tickActual, acceso.escritura());
        } catch (PageFaultException pf) {
            manejarPageFault(activo, acceso, pf);
            return;
        }

        // Page Hit en MMU
        accesosPendientes.remove(activo.getPid());
        cpu.registrarExitoMmu(traduccion);
        cpu.actualizarPcVirtual(acceso.nuevoPcSiHit());
        String tipoOperacion = traduccion.escritura() ? "ESCRITURA -> M=1" : "LECTURA";
        registrarLog(String.format(
                "Page Hit PID %d [%s]: dirVirtual=%s (p=%d, d=%d, %s) -> marco %d (dirFísica=%s).",
                activo.getPid(),
                tipoOperacion,
                traduccion.direccionVirtualHex(),
                traduccion.paginaVirtual(),
                traduccion.desplazamiento(),
                traduccion.tipoSegmento().getEtiqueta(),
                traduccion.marcoFisico(),
                traduccion.direccionFisicaHex()));

        // Probabilidad de aborto fatal (0.5%)
        if (random.nextDouble() < probabilidadAborto) {
            String motivo = MOTIVOS_ABORTO[random.nextInt(MOTIVOS_ABORTO.length)];
            dispatcher.finalizarProcesoActivo((int) tickActual, true, motivo);
            memoryManager.liberarMemoriaProceso(activo);
            accesosPendientes.remove(activo.getPid());
            registrarLog(String.format(
                    "ABORT (0.5%%) PID %d (%s): %s -> TERMINADO con error (PC=%s).",
                    activo.getPid(), activo.getNombre(), motivo, traduccion.direccionVirtualHex()));
            return;
        }

        // Consumir 1 tick útil de CPU
        activo.consumirTickCpu();

        // Verificar terminación normal (burst agotado o salto al final del segmento TEXT)
        if (activo.getBurstRestante() == 0 || acceso.alcanzaFinText()) {
            boolean porFinText = acceso.alcanzaFinText() && activo.getBurstRestante() > 0;
            String motivo = porFinText
                    ? "Fin del segmento TEXT (última instrucción alcanzada)"
                    : "Completado (burst 100%)";
            dispatcher.finalizarProcesoActivo((int) tickActual, false, motivo);
            memoryManager.liberarMemoriaProceso(activo);
            accesosPendientes.remove(activo.getPid());
            registrarLog(String.format(
                    "TERMINADO PID %d (%s): %s. Turnaround=%d ticks, PageFaults=%d.",
                    activo.getPid(),
                    activo.getNombre(),
                    motivo,
                    activo.getTurnaroundTime(),
                    activo.getPageFaults()));
            return;
        }

        // Verificar Syscall de E/S programada para este progreso de ráfaga
        EventoIO eventoIo = buscarSiguienteEventoIo(activo);
        if (eventoIo != null) {
            eventoIo.marcarEjecutado();
            dispatcher.bloquearProcesoActivo();
            ioManager.encolarUsuario(activo, eventoIo.getDispositivo(), eventoIo.getDuracionIo());
            registrarLog(String.format(
                    "Syscall E/S PID %d (%s): solicita %s (%d ticks) -> BLOQUEADO.",
                    activo.getPid(),
                    activo.getNombre(),
                    eventoIo.getDispositivo().getNombreMostrado(),
                    eventoIo.getDuracionIo()));
            return;
        }

        // Verificar vencimiento de Quantum en Round Robin
        if (cpuScheduler.getAlgoritmo().isUsaQuantum() && cpu.decrementarQuantum()) {
            dispatcher.desalojarAColaListos(cpuScheduler);
            registrarLog(String.format(
                    "Fin de Quantum (%d) PID %d (%s): EJECUTANDO -> LISTO.",
                    cpuScheduler.getQuantum(), activo.getPid(), activo.getNombre()));
        }
    }

    private void manejarPageFault(PCB activo, AccesoMemoria acceso, PageFaultException pf) {
        accesosPendientes.put(activo.getPid(), acceso);
        cpu.registrarFalloMmu(pf);
        activo.incrementarPageFaults();
        dispatcher.bloquearProcesoActivo();

        ResultadoReemplazo prep = memoryManager.prepararMarcoParaPageFault(
                activo, pf.getPaginaVirtual(), tickActual);
        ioManager.encolarSwapIn(activo, duracionDiscoSwap, pf.getPaginaVirtual(), prep);

        String tipoOperacion = acceso.escritura() ? "ESCRITURA" : "LECTURA";
        if (prep.huboReemplazo()) {
            registrarLog(String.format(
                    "PAGE FAULT PID %d [%s] pág %d (%s) -> BLOQUEADO en Disco_Swap (%dt). Reemplazo %s: víctima PID %d pág %d -> marco %d%s.",
                    activo.getPid(),
                    tipoOperacion,
                    pf.getPaginaVirtual(),
                    pf.getTipoSegmento().getEtiqueta(),
                    duracionDiscoSwap,
                    memoryManager.getAlgoritmoReemplazo(),
                    prep.pidVictima(),
                    prep.paginaVictima(),
                    prep.marcoAsignado(),
                    prep.swapOutRealizado() ? " [Swap-out Dirty]" : ""));
        } else {
            registrarLog(String.format(
                    "PAGE FAULT PID %d [%s] pág %d (%s) -> BLOQUEADO en Disco_Swap (%dt). Asignado marco libre %d.",
                    activo.getPid(),
                    tipoOperacion,
                    pf.getPaginaVirtual(),
                    pf.getTipoSegmento().getEtiqueta(),
                    duracionDiscoSwap,
                    prep.marcoAsignado()));
        }
    }

    private AccesoMemoria determinarAccesoMemoria(PCB activo) {
        // Si la instrucción/acceso anterior sufrió Page Fault, al volver a CPU reintenta exactamente esa misma operación
        AccesoMemoria pendiente = accesosPendientes.get(activo.getPid());
        if (pendiente != null) {
            return pendiente;
        }

        int limiteRealTextBytes = activo.getTamTextKb() * 1024;
        int pcActual = Math.min(activo.getPcVirtual(), Math.max(0, limiteRealTextBytes - PCB.TAMANO_INSTRUCCION_BYTES));

        // Primer acceso absoluto del proceso: arranca siempre en PC=0x0000 (página 0 del segmento TEXT)
        if (activo.getAccesosMemoria() == 0) {
            return crearAccesoInstruccionText(pcActual, limiteRealTextBytes);
        }

        // Cálculo al vuelo (tick por tick) de la localidad de referencia 80/20
        double rol = random.nextDouble();
        if (rol < probabilidadLocalidadSecuencial) {
            // 80%: ejecuta instrucción actual en TEXT y avanza secuencialmente PC = PC + 4
            return crearAccesoInstruccionText(pcActual, limiteRealTextBytes);
        }

        // 20% restante: 50% JUMP dentro del rango TEXT, 50% acceso a datos (25% DATA / 25% STACK_HEAP)
        double subRol = random.nextDouble();
        if (subRol < 0.50) {
            int dirSaltoText = direccionAleatoriaEnSegmentoLogico(activo, TipoSegmento.TEXT, true);
            return crearAccesoInstruccionText(dirSaltoText, limiteRealTextBytes);
        }

        int siguientePc = pcActual + PCB.TAMANO_INSTRUCCION_BYTES;
        boolean finDeText = siguientePc >= limiteRealTextBytes;
        int nuevoPcSiHit = finDeText ? pcActual : siguientePc;
        TipoSegmento segmentoDatos = (subRol < 0.75) ? TipoSegmento.DATA : TipoSegmento.STACK_HEAP;
        int dirDatos = direccionAleatoriaConFallback(activo, segmentoDatos);
        boolean escritura = random.nextBoolean();
        return new AccesoMemoria(dirDatos, escritura, nuevoPcSiHit, finDeText);
    }

    private AccesoMemoria crearAccesoInstruccionText(int direccionInstruccion, int limiteRealTextBytes) {
        int siguientePc = direccionInstruccion + PCB.TAMANO_INSTRUCCION_BYTES;
        boolean finDeText = siguientePc >= limiteRealTextBytes;
        int nuevoPcSiHit = finDeText ? direccionInstruccion : siguientePc;
        return new AccesoMemoria(direccionInstruccion, false, nuevoPcSiHit, finDeText);
    }

    private int direccionAleatoriaConFallback(PCB activo, TipoSegmento segmentoPreferido) {
        int tamLogico = getTamanoLogicoBytes(activo, segmentoPreferido);
        if (tamLogico > 0) {
            return direccionAleatoriaEnSegmentoLogico(activo, segmentoPreferido, false);
        }
        return direccionAleatoriaEnSegmentoLogico(activo, TipoSegmento.TEXT, true);
    }

    private int direccionAleatoriaEnSegmentoLogico(PCB activo, TipoSegmento segmento, boolean alinearA4Bytes) {
        int inicio = activo.getInicioSegmentoBytes(segmento);
        int tamanoLogico = getTamanoLogicoBytes(activo, segmento);
        int offset = alinearA4Bytes
                ? random.nextInt(Math.max(1, tamanoLogico / PCB.TAMANO_INSTRUCCION_BYTES)) * PCB.TAMANO_INSTRUCCION_BYTES
                : random.nextInt(Math.max(1, tamanoLogico));
        return inicio + offset;
    }

    private int getTamanoLogicoBytes(PCB activo, TipoSegmento segmento) {
        return switch (segmento) {
            case TEXT -> activo.getTamTextKb() * 1024;
            case DATA -> activo.getTamDataKb() * 1024;
            case STACK_HEAP -> activo.getTamStackHeapKb() * 1024;
        };
    }

    private EventoIO buscarSiguienteEventoIo(PCB activo) {
        for (EventoIO ev : activo.getEventosIo()) {
            if (!ev.isEjecutado() && ev.getTickDisparo() <= activo.getTicksEjecutados()) {
                return ev;
            }
        }
        return null;
    }

    public int ejecutarTicks(int cantidad) {
        if (cantidad < 0) {
            throw new IllegalArgumentException("cantidad debe ser >= 0");
        }
        for (int i = 0; i < cantidad; i++) {
            tick();
        }
        return cantidad;
    }

    /**
     * Ejecuta ticks mientras haya procesos en NUEVO, LISTO, EJECUTANDO o BLOQUEADO
     * hasta completarlos o alcanzar el límite de seguridad maxTicks.
     */
    public long ejecutarHastaTerminar(long maxTicks) {
        long ejecutados = 0L;
        while (hayTrabajoPendiente() && ejecutados < maxTicks) {
            tick();
            ejecutados++;
        }
        return ejecutados;
    }

    public boolean hayTrabajoPendiente() {
        return !colaNuevos.isEmpty()
                || !cpu.estaLibre()
                || !cpuScheduler.estaVacia()
                || ioManager.hayProcesosBloqueados();
    }

    public MetricasSistema calcularMetricas() {
        int nuevos = 0;
        int listos = 0;
        int ejecutando = 0;
        int bloqueados = 0;
        int terminados = 0;
        int abortados = 0;

        long sumaEspera = 0L;
        int conteoAdmitidos = 0;
        long sumaTurnaround = 0L;
        int conteoTurnaround = 0;
        long totalPageFaults = 0L;
        long totalAccesos = 0L;

        for (PCB pcb : todosLosProcesosUsuario) {
            switch (pcb.getEstado()) {
                case NUEVO -> nuevos++;
                case LISTO -> listos++;
                case EJECUTANDO -> ejecutando++;
                case BLOQUEADO -> bloqueados++;
                case TERMINADO -> {
                    terminados++;
                    if (pcb.isAbortadoPorError()) {
                        abortados++;
                    }
                    Integer ta = pcb.getTurnaroundTime();
                    if (ta != null) {
                        sumaTurnaround += ta;
                        conteoTurnaround++;
                    }
                }
            }
            if (pcb.getEstado() != EstadoProceso.NUEVO) {
                sumaEspera += pcb.getTiempoEspera();
                conteoAdmitidos++;
            }
            totalPageFaults += pcb.getPageFaults();
            totalAccesos += pcb.getAccesosMemoria();
        }

        double esperaMedia = conteoAdmitidos == 0 ? 0.0 : (double) sumaEspera / conteoAdmitidos;
        double retornoMedio = conteoTurnaround == 0 ? 0.0 : (double) sumaTurnaround / conteoTurnaround;
        double tasaFallos = totalAccesos == 0 ? 0.0 : (double) totalPageFaults / totalAccesos;

        return new MetricasSistema(
                tickActual,
                todosLosProcesosUsuario.size(),
                nuevos,
                listos,
                ejecutando,
                bloqueados,
                terminados,
                abortados,
                esperaMedia,
                retornoMedio,
                tasaFallos,
                totalPageFaults,
                totalAccesos,
                cpu.getUtilizacionPorcentaje(),
                dispatcher.getTotalCambiosContexto(),
                memoryManager.getTotalReemplazos(),
                memoryManager.getMarcosOcupadosUsuario(),
                memoryManager.getMarcosLibresUsuario()
        );
    }

    /**
     * Reinicia por completo el sistema operativo manteniendo la configuración de algoritmos actual.
     */
    public void reiniciarTodo() {
        tickActual = 0L;
        bandejaCreados.clear();
        colaNuevos.clear();
        todosLosProcesosUsuario.clear();
        accesosPendientes.clear();
        consolaEventos.clear();

        cpu.reiniciar();
        mmu.limpiarPtbr();
        memoryManager.reiniciar();
        cpuScheduler.reiniciar();
        dispatcher.reiniciar();
        ioManager.reiniciar();
        generadorProcesos.reiniciarContadorPid();

        inicializarKernel();
    }

    private void registrarLog(String mensaje) {
        String linea = String.format("[Tick %d] %s", tickActual, mensaje);
        consolaEventos.addLast(linea);
        while (consolaEventos.size() > MAX_LINEAS_CONSOLA) {
            consolaEventos.removeFirst();
        }
    }

    public List<String> getConsolaEventosSnapshot() {
        return List.copyOf(consolaEventos);
    }

    public List<PCB> getProcesosKernel() {
        return Collections.unmodifiableList(procesosKernel);
    }

    public List<PCB> getBandejaCreadosSnapshot() {
        return List.copyOf(bandejaCreados);
    }

    public List<PCB> getColaNuevosSnapshot() {
        return List.copyOf(colaNuevos);
    }

    public List<PCB> getTodosLosProcesosUsuarioSnapshot() {
        return List.copyOf(todosLosProcesosUsuario);
    }

    public long getTickActual() {
        return tickActual;
    }

    public int getDuracionDiscoSwap() {
        return duracionDiscoSwap;
    }

    public void setDuracionDiscoSwap(int duracionDiscoSwap) {
        if (duracionDiscoSwap < 1) {
            throw new IllegalArgumentException("duracionDiscoSwap debe ser >= 1");
        }
        this.duracionDiscoSwap = duracionDiscoSwap;
    }

    public int getIntervaloLimpiezaNruTicks() {
        return intervaloLimpiezaNruTicks;
    }

    public void setIntervaloLimpiezaNruTicks(int intervaloLimpiezaNruTicks) {
        if (intervaloLimpiezaNruTicks < 1) {
            throw new IllegalArgumentException("intervaloLimpiezaNruTicks debe ser >= 1");
        }
        this.intervaloLimpiezaNruTicks = intervaloLimpiezaNruTicks;
    }

    public double getProbabilidadLocalidadSecuencial() {
        return probabilidadLocalidadSecuencial;
    }

    public void setProbabilidadLocalidadSecuencial(double probabilidad) {
        if (probabilidad < 0.0 || probabilidad > 1.0) {
            throw new IllegalArgumentException("probabilidad debe estar entre 0.0 y 1.0");
        }
        this.probabilidadLocalidadSecuencial = probabilidad;
    }

    public double getProbabilidadAborto() {
        return probabilidadAborto;
    }

    public void setProbabilidadAborto(double probabilidadAborto) {
        if (probabilidadAborto < 0.0 || probabilidadAborto > 1.0) {
            throw new IllegalArgumentException("probabilidadAborto debe estar entre 0.0 y 1.0");
        }
        this.probabilidadAborto = probabilidadAborto;
    }

    public void setAlgoritmoPlanificacion(AlgoritmoPlanificacion algoritmo) {
        cpuScheduler.setAlgoritmo(algoritmo);
        registrarLog("Política de CPU cambiada a: " + algoritmo.getNombreMostrado());
    }

    public void setQuantum(int quantum) {
        cpuScheduler.setQuantum(quantum);
        registrarLog("Quantum actualizado a: " + quantum + " ticks.");
    }

    public void setAlgoritmoReemplazo(AlgoritmoReemplazo algoritmo) {
        memoryManager.setAlgoritmoReemplazo(algoritmo);
        registrarLog("Algoritmo de reemplazo global cambiado a: " + algoritmo.getDescripcion());
    }

    public MemoriaRAM getRam() {
        return ram;
    }

    public MMU getMmu() {
        return mmu;
    }

    public CPU getCpu() {
        return cpu;
    }

    public SwapManager getSwapManager() {
        return swapManager;
    }

    public MemoryManager getMemoryManager() {
        return memoryManager;
    }

    public CPUScheduler getCpuScheduler() {
        return cpuScheduler;
    }

    public Dispatcher getDispatcher() {
        return dispatcher;
    }

    public IOManager getIoManager() {
        return ioManager;
    }

    public GeneradorProcesos getGeneradorProcesos() {
        return generadorProcesos;
    }
}

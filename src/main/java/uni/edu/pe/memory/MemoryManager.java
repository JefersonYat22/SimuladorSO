package uni.edu.pe.memory;

import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.PageTableEntry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Administrador de Memoria Virtual del Kernel.
 * Controla el Bitmap de 256 marcos (0..3 reservados Kernel, 4..255 piscina global de usuario),
 * la admisión por Demanda Pura (Pure Demand Paging), el intercambio con SwapManager y el
 * reemplazo global FIFO, Segunda Oportunidad, NRU y LRU.
 */
public final class MemoryManager {

    private final MemoriaRAM ram;
    private final SwapManager swapManager;
    private final boolean[] bitmapMarcos;
    private final MarcoInfo[] tablaMarcos;
    private final Random random;

    private AlgoritmoReemplazo algoritmoReemplazo;
    private long secuenciaCarga;
    private long totalReemplazos;
    private long totalAsignacionesMarco;

    public MemoryManager(MemoriaRAM ram, SwapManager swapManager) {
        this(ram, swapManager, AlgoritmoReemplazo.LRU, new Random());
    }

    public MemoryManager(
            MemoriaRAM ram,
            SwapManager swapManager,
            AlgoritmoReemplazo algoritmoReemplazo) {
        this(ram, swapManager, algoritmoReemplazo, new Random());
    }

    public MemoryManager(
            MemoriaRAM ram,
            SwapManager swapManager,
            AlgoritmoReemplazo algoritmoReemplazo,
            Random random) {
        this.ram = Objects.requireNonNull(ram, "ram no puede ser null");
        this.swapManager = Objects.requireNonNull(swapManager, "swapManager no puede ser null");
        this.algoritmoReemplazo = Objects.requireNonNull(
                algoritmoReemplazo, "algoritmoReemplazo no puede ser null");
        this.random = Objects.requireNonNull(random, "random no puede ser null");
        this.bitmapMarcos = new boolean[MemoriaRAM.TOTAL_MARCOS];
        this.tablaMarcos = new MarcoInfo[MemoriaRAM.TOTAL_MARCOS];
        inicializarTablaMarcosLibre();
    }

    private void inicializarTablaMarcosLibre() {
        Arrays.fill(bitmapMarcos, false);
        for (int i = 0; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            tablaMarcos[i] = MarcoInfo.libre(i);
        }
    }

    /**
     * Instala permanentemente los procesos del Sistema Operativo (PID 0 y PID 1)
     * en los marcos reservados 0..3 con bit de validez en true.
     */
    public void inicializarKernel(PCB pid0, PCB pid1) {
        Objects.requireNonNull(pid0, "pid0 no puede ser null");
        Objects.requireNonNull(pid1, "pid1 no puede ser null");
        if (!pid0.isProcesoSistema() || !pid1.isProcesoSistema()) {
            throw new IllegalArgumentException("Ambos procesos del Kernel deben tener procesoSistema = true");
        }
        if (pid0.getPid() != 0 || pid1.getPid() != 1) {
            throw new IllegalArgumentException("Los procesos del sistema deben tener PID 0 y PID 1");
        }
        int paginasTotalesKernel = pid0.getTotalPaginas() + pid1.getTotalPaginas();
        if (paginasTotalesKernel != MemoriaRAM.MARCOS_RESERVADOS_KERNEL) {
            throw new IllegalArgumentException(
                    "Los procesos de Kernel deben ocupar exactamente 4 marcos (0..3), total actual: "
                            + paginasTotalesKernel);
        }

        int marcoActual = 0;
        for (PCB procesoKernel : List.of(pid0, pid1)) {
            for (PageTableEntry pte : procesoKernel.getTablaPaginas()) {
                if (bitmapMarcos[marcoActual]) {
                    throw new IllegalStateException("Marco de Kernel ya ocupado: " + marcoActual);
                }
                byte[] contenidoKernel = new byte[MemoriaRAM.TAMANO_MARCO_BYTES];
                contenidoKernel[0] = (byte) procesoKernel.getPid();
                contenidoKernel[1] = (byte) pte.getPaginaId();

                ram.escribirMarco(marcoActual, contenidoKernel);
                pte.cargarEnMarco(marcoActual, 0L);
                bitmapMarcos[marcoActual] = true;
                tablaMarcos[marcoActual] = new MarcoInfo(
                        marcoActual,
                        EstadoMarco.KERNEL,
                        procesoKernel,
                        pte,
                        ++secuenciaCarga
                );
                marcoActual++;
            }
        }
    }

    /**
     * Admisión por Demanda Pura (Pure Demand Paging): reserva todo el espacio virtual del proceso
     * en Disco_Swap y lo pasa de NUEVO a LISTO con 0 marcos ocupados en RAM.
     */
    public void admitirProcesoPorDemanda(PCB proceso, int tickActual) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (proceso.isProcesoSistema()) {
            throw new IllegalArgumentException("Los procesos del sistema se instalan mediante inicializarKernel");
        }
        if (proceso.getEstado() != EstadoProceso.NUEVO) {
            throw new IllegalStateException(
                    "Solo pueden admitirse procesos en estado NUEVO, estado actual: " + proceso.getEstado());
        }
        if (tickActual < 0) {
            throw new IllegalArgumentException("tickActual debe ser >= 0");
        }

        swapManager.reservarProceso(proceso);
        for (PageTableEntry pte : proceso.getTablaPaginas()) {
            pte.desalojarASwap();
        }
        proceso.setTiempoLlegada(tickActual);
        proceso.transicionarA(EstadoProceso.LISTO);
    }

    /**
     * Prepara y reserva un marco físico de usuario (4..255) para atender un Page Fault.
     * Si la RAM de usuario está llena, ejecuta el algoritmo global FIFO o LRU y hace Swap-out
     * si la página víctima tiene el bit modificado (Dirty bit) activo.
     */
    public ResultadoReemplazo prepararMarcoParaPageFault(
            PCB solicitante,
            int paginaVirtual,
            long tickActual) {
        Objects.requireNonNull(solicitante, "solicitante no puede ser null");
        if (solicitante.isProcesoSistema()) {
            throw new IllegalStateException("Un proceso del Kernel nunca debe sufrir Page Faults");
        }
        if (tickActual < 0) {
            throw new IllegalArgumentException("tickActual debe ser >= 0");
        }

        PageTableEntry pteNueva = solicitante.getPageTableEntry(paginaVirtual);
        if (pteNueva.isPresente()) {
            throw new IllegalStateException(
                    String.format("La página %d de PID %d ya está presente en RAM (marco %d)",
                            paginaVirtual, solicitante.getPid(), pteNueva.getMarcoId()));
        }

        Integer yaReservado = buscarMarcoReservado(solicitante.getPid(), paginaVirtual);
        if (yaReservado != null) {
            throw new IllegalStateException(
                    String.format("Ya existe un marco reservado (%d) en tránsito Swap-in para PID %d pág %d",
                            yaReservado, solicitante.getPid(), paginaVirtual));
        }

        int marcoLibre = buscarPrimerMarcoLibreUsuario();
        if (marcoLibre != -1) {
            reservarMarcoParaSwapIn(marcoLibre, solicitante, pteNueva);
            totalAsignacionesMarco++;
            return new ResultadoReemplazo(marcoLibre, false, null, null, null, false);
        }

        MarcoInfo victima = seleccionarVictimaGlobal(tickActual);
        PCB duenoVictima = victima.proceso();
        PageTableEntry pteVictima = victima.pagina();
        int marcoVictima = victima.marcoId();

        boolean swapOut = false;
        if (pteVictima.isModificado()) {
            byte[] datosSucios = ram.leerMarco(marcoVictima);
            swapManager.escribirPagina(duenoVictima.getPid(), pteVictima.getPaginaId(), datosSucios);
            swapOut = true;
        }

        pteVictima.desalojarASwap();
        ram.limpiarMarco(marcoVictima);
        reservarMarcoParaSwapIn(marcoVictima, solicitante, pteNueva);

        totalReemplazos++;
        totalAsignacionesMarco++;

        return new ResultadoReemplazo(
                marcoVictima,
                true,
                duenoVictima.getPid(),
                duenoVictima.getNombre(),
                pteVictima.getPaginaId(),
                swapOut
        );
    }

    private void reservarMarcoParaSwapIn(int marcoId, PCB proceso, PageTableEntry pte) {
        bitmapMarcos[marcoId] = true;
        tablaMarcos[marcoId] = new MarcoInfo(
                marcoId,
                EstadoMarco.RESERVADO_SWAP_IN,
                proceso,
                pte,
                0L
        );
    }

    /**
     * Completa la transferencia desde Disco_Swap (ISR IO_COMPLETE), cargando los bytes en RAM
     * y activando la entrada PTE como presente en el tick indicado.
     */
    public void completarSwapIn(PCB proceso, int paginaVirtual, int marcoId, long tickActual) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        MemoriaRAM.validarMarcoId(marcoId);
        if (marcoId < MemoriaRAM.PRIMER_MARCO_USUARIO) {
            throw new IllegalArgumentException(
                    "Los procesos de usuario no pueden cargar páginas en marcos de Kernel: " + marcoId);
        }
        if (tickActual < 0) {
            throw new IllegalArgumentException("tickActual debe ser >= 0");
        }

        MarcoInfo info = tablaMarcos[marcoId];
        if (info.estado() != EstadoMarco.RESERVADO_SWAP_IN
                || info.proceso() == null
                || info.proceso().getPid() != proceso.getPid()
                || info.pagina() == null
                || info.pagina().getPaginaId() != paginaVirtual) {
            throw new IllegalStateException(
                    String.format("El marco %d no está reservado para PID %d pág %d",
                            marcoId, proceso.getPid(), paginaVirtual));
        }

        byte[] datosPagina = swapManager.leerPagina(proceso.getPid(), paginaVirtual);
        ram.escribirMarco(marcoId, datosPagina);

        PageTableEntry pte = proceso.getPageTableEntry(paginaVirtual);
        pte.cargarEnMarco(marcoId, tickActual);
        bitmapMarcos[marcoId] = true;
        tablaMarcos[marcoId] = new MarcoInfo(
                marcoId,
                EstadoMarco.OCUPADO,
                proceso,
                pte,
                ++secuenciaCarga
        );
    }

    /**
     * Conveniencia síncrona para reservar el marco (con reemplazo si aplica) y completar el Swap-in.
     */
    public ResultadoReemplazo cargarPaginaInmediata(PCB proceso, int paginaVirtual, long tickActual) {
        ResultadoReemplazo resultado = prepararMarcoParaPageFault(proceso, paginaVirtual, tickActual);
        completarSwapIn(proceso, paginaVirtual, resultado.marcoAsignado(), tickActual);
        return resultado;
    }

    /**
     * Selecciona una página víctima global en los marcos de usuario (4..255) según la política activa.
     */
    public MarcoInfo seleccionarVictimaGlobal(long tickActual) {
        return switch (algoritmoReemplazo) {
            case FIFO -> fifoReplacement();
            case SEGUNDA_OPORTUNIDAD -> secondChanceReplacement(tickActual);
            case NRU -> nruReplacement();
            case LRU -> lruReplacement();
        };
    }

    public MarcoInfo seleccionarVictimaGlobal() {
        return seleccionarVictimaGlobal(0L);
    }

    private static Comparator<MarcoInfo> comparadorOrdenFifo() {
        return Comparator
                .comparingLong((MarcoInfo m) -> m.pagina().getTimestampLlegadaRam())
                .thenComparingLong(MarcoInfo::ordenCarga)
                .thenComparingInt(MarcoInfo::marcoId);
    }

    /**
     * Política FIFO: selecciona el marco de usuario cuya página residente tiene el
     * timestampLlegadaRam más antiguo (desempate determinista por orden de carga y marcoId).
     */
    public MarcoInfo fifoReplacement() {
        return Arrays.stream(tablaMarcos, MemoriaRAM.PRIMER_MARCO_USUARIO, MemoriaRAM.TOTAL_MARCOS)
                .filter(MarcoInfo::esElegibleParaReemplazo)
                .min(comparadorOrdenFifo())
                .orElseThrow(() -> new IllegalStateException(
                        "No hay marcos de usuario elegibles para reemplazo FIFO"));
    }

    /**
     * Política Segunda Oportunidad (Second Chance): inspecciona marcos en orden FIFO;
     * si bit_R == 1, apaga bit_R = 0, actualiza timestampLlegadaRam = tickActual y avanza;
     * si bit_R == 0, selecciona como víctima definitiva.
     */
    public MarcoInfo secondChanceReplacement(long tickActual) {
        List<MarcoInfo> candidatos = Arrays.stream(
                        tablaMarcos, MemoriaRAM.PRIMER_MARCO_USUARIO, MemoriaRAM.TOTAL_MARCOS)
                .filter(MarcoInfo::esElegibleParaReemplazo)
                .sorted(comparadorOrdenFifo())
                .toList();
        if (candidatos.isEmpty()) {
            throw new IllegalStateException(
                    "No hay marcos de usuario elegibles para reemplazo Segunda Oportunidad");
        }

        for (MarcoInfo candidato : candidatos) {
            PageTableEntry pte = candidato.pagina();
            if (!pte.isReferenciado()) {
                return candidato;
            }
            pte.setReferenciado(false);
            pte.setTimestampLlegadaRam(tickActual);
            tablaMarcos[candidato.marcoId()] = new MarcoInfo(
                    candidato.marcoId(),
                    candidato.estado(),
                    candidato.proceso(),
                    pte,
                    ++secuenciaCarga
            );
        }
        // Si todos tenían bit_R == 1 en la primera pasada, todos pasaron en orden al final con bit_R == 0
        return tablaMarcos[candidatos.get(0).marcoId()];
    }

    /**
     * Política NRU (Not Recently Used): clasifica marcos residentes en 4 clases según (R, M):
     * Clase 0 (R=0,M=0), Clase 1 (R=0,M=1), Clase 2 (R=1,M=0), Clase 3 (R=1,M=1),
     * y desaloja un marco al azar de la clase no vacía de menor numeración.
     */
    public MarcoInfo nruReplacement() {
        List<MarcoInfo> clase0 = new ArrayList<>();
        List<MarcoInfo> clase1 = new ArrayList<>();
        List<MarcoInfo> clase2 = new ArrayList<>();
        List<MarcoInfo> clase3 = new ArrayList<>();

        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            MarcoInfo info = tablaMarcos[i];
            if (!info.esElegibleParaReemplazo()) {
                continue;
            }
            boolean r = info.pagina().isReferenciado();
            boolean m = info.pagina().isModificado();
            if (!r && !m) {
                clase0.add(info);
            } else if (!r) {
                clase1.add(info);
            } else if (!m) {
                clase2.add(info);
            } else {
                clase3.add(info);
            }
        }

        List<MarcoInfo> elegida = !clase0.isEmpty() ? clase0
                : (!clase1.isEmpty() ? clase1
                : (!clase2.isEmpty() ? clase2 : clase3));
        if (elegida.isEmpty()) {
            throw new IllegalStateException(
                    "No hay marcos de usuario elegibles para reemplazo NRU");
        }
        return elegida.get(random.nextInt(elegida.size()));
    }

    /**
     * Limpia el bit_R = 0 de todas las páginas de usuario residentes (sin tocar los marcos Kernel 0..3).
     * Usado periódicamente por el reloj del sistema para el algoritmo NRU.
     */
    public int limpiarBitsReferenciaUsuario() {
        int limpiados = 0;
        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            MarcoInfo info = tablaMarcos[i];
            if (info.estado() == EstadoMarco.OCUPADO && info.pagina() != null && info.pagina().isReferenciado()) {
                info.pagina().setReferenciado(false);
                limpiados++;
            }
        }
        return limpiados;
    }

    /**
     * Política LRU: selecciona el marco de usuario cuya página residente tiene el
     * timestampUltimoAcceso más antiguo (desempate por llegada a RAM, orden de carga y marcoId).
     */
    public MarcoInfo lruReplacement() {
        return Arrays.stream(tablaMarcos, MemoriaRAM.PRIMER_MARCO_USUARIO, MemoriaRAM.TOTAL_MARCOS)
                .filter(MarcoInfo::esElegibleParaReemplazo)
                .min(Comparator
                        .comparingLong((MarcoInfo m) -> m.pagina().getTimestampUltimoAcceso())
                        .thenComparingLong(m -> m.pagina().getTimestampLlegadaRam())
                        .thenComparingLong(MarcoInfo::ordenCarga)
                        .thenComparingInt(MarcoInfo::marcoId))
                .orElseThrow(() -> new IllegalStateException(
                        "No hay marcos de usuario elegibles para reemplazo LRU"));
    }

    /**
     * Libera todos los marcos en RAM y todas las ranuras en Swap pertenecientes al proceso terminado.
     */
    public int liberarMemoriaProceso(PCB proceso) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (proceso.isProcesoSistema()) {
            throw new IllegalArgumentException("Los marcos reservados del Kernel (0..3) no pueden liberarse");
        }

        int marcosLiberados = 0;
        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            MarcoInfo info = tablaMarcos[i];
            if (info.proceso() != null && info.proceso().getPid() == proceso.getPid()) {
                if (info.pagina() != null) {
                    info.pagina().desalojarASwap();
                }
                bitmapMarcos[i] = false;
                ram.limpiarMarco(i);
                tablaMarcos[i] = MarcoInfo.libre(i);
                marcosLiberados++;
            }
        }

        for (PageTableEntry pte : proceso.getTablaPaginas()) {
            pte.desalojarASwap();
        }
        swapManager.liberarProceso(proceso.getPid());
        return marcosLiberados;
    }

    public Integer buscarMarcoReservado(int pid, int paginaVirtual) {
        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            MarcoInfo info = tablaMarcos[i];
            if (info.estado() == EstadoMarco.RESERVADO_SWAP_IN
                    && info.proceso() != null
                    && info.proceso().getPid() == pid
                    && info.pagina() != null
                    && info.pagina().getPaginaId() == paginaVirtual) {
                return i;
            }
        }
        return null;
    }

    public int buscarPrimerMarcoLibreUsuario() {
        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            if (!bitmapMarcos[i]) {
                return i;
            }
        }
        return -1;
    }

    public boolean hayMarcosLibresUsuario() {
        return buscarPrimerMarcoLibreUsuario() != -1;
    }

    public int getMarcosLibresUsuario() {
        int libres = 0;
        for (int i = MemoriaRAM.PRIMER_MARCO_USUARIO; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            if (!bitmapMarcos[i]) {
                libres++;
            }
        }
        return libres;
    }

    public int getMarcosOcupadosUsuario() {
        return (MemoriaRAM.TOTAL_MARCOS - MemoriaRAM.MARCOS_RESERVADOS_KERNEL) - getMarcosLibresUsuario();
    }

    public int getTotalMarcosOcupados() {
        int ocupados = 0;
        for (boolean bit : bitmapMarcos) {
            if (bit) {
                ocupados++;
            }
        }
        return ocupados;
    }

    /**
     * Retorna una copia del Bitmap de 256 posiciones con valores 0 (libre) y 1 (ocupado).
     */
    public int[] getBitmapBits() {
        int[] bits = new int[MemoriaRAM.TOTAL_MARCOS];
        for (int i = 0; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            bits[i] = bitmapMarcos[i] ? 1 : 0;
        }
        return bits;
    }

    public MarcoInfo getMarcoInfo(int marcoId) {
        MemoriaRAM.validarMarcoId(marcoId);
        return tablaMarcos[marcoId];
    }

    public List<MarcoInfo> getTodosLosMarcos() {
        return List.of(tablaMarcos);
    }

    public AlgoritmoReemplazo getAlgoritmoReemplazo() {
        return algoritmoReemplazo;
    }

    public void setAlgoritmoReemplazo(AlgoritmoReemplazo algoritmoReemplazo) {
        this.algoritmoReemplazo = Objects.requireNonNull(
                algoritmoReemplazo, "algoritmoReemplazo no puede ser null");
    }

    public SwapManager getSwapManager() {
        return swapManager;
    }

    public MemoriaRAM getRam() {
        return ram;
    }

    public long getTotalReemplazos() {
        return totalReemplazos;
    }

    public long getTotalAsignacionesMarco() {
        return totalAsignacionesMarco;
    }

    public void reiniciar() {
        ram.reiniciar();
        swapManager.reiniciar();
        inicializarTablaMarcosLibre();
        secuenciaCarga = 0L;
        totalReemplazos = 0L;
        totalAsignacionesMarco = 0L;
    }
}

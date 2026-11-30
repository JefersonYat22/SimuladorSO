package uni.edu.pe.kernel;

import uni.edu.pe.model.EventoIO;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Generador de procesos del Sistema Operativo (PID 0 y PID 1) y procesos de usuario
 * mediante lotes controlados (20 procesos) o creación manual.
 */
public final class GeneradorProcesos {

    public static final int BURST_MIN = 10;
    public static final int BURST_MAX = 50;
    public static final int TAM_EJEC_MIN_KB = 20;
    public static final int TAM_EJEC_MAX_KB = 160;
    public static final int PCT_DATA_MIN = 10;
    public static final int PCT_DATA_MAX = 30;
    public static final int PCT_STACK_HEAP_MIN = 15;
    public static final int PCT_STACK_HEAP_MAX = 35;
    public static final int PRIORIDAD_MIN = 1;
    public static final int PRIORIDAD_MAX = 5;
    public static final int EVENTOS_IO_MIN = 5;
    public static final int EVENTOS_IO_MAX = 20;
    public static final int DURACION_IO_MIN = 5;
    public static final int DURACION_IO_MAX = 20;

    public static final double PCT_DATA_MANUAL_POR_DEFECTO = 20.0;
    public static final double PCT_STACK_HEAP_MANUAL_POR_DEFECTO = 25.0;

    private static final String[] NOMBRES_BASE = {
            "Shell", "Compilador", "Navegador", "EditorTexto", "BaseDatos",
            "Reproductor", "Indexador", "ServidorWeb", "MonitorRed", "Backup",
            "Renderizador", "Analizador", "Terminal", "Calculador", "GestorRed",
            "Antivirus", "Empaquetador", "Visualizador", "ClienteSQL", "SchedulerAux"
    };

    private final Random random;
    private int siguientePidUsuario = 2;

    public GeneradorProcesos() {
        this(new Random());
    }

    public GeneradorProcesos(Random random) {
        this.random = Objects.requireNonNull(random, "random no puede ser null");
    }

    /**
     * Crea los 2 procesos residentes del Sistema Operativo:
     * PID 0 (Idle / System) y PID 1 (Init / Core), de 8 KB (2 marcos) cada uno.
     */
    public List<PCB> crearProcesosKernel() {
        PCB idle = new PCB(0, "Idle / System", 0, 0, 8, 0.0, 0.0, true);
        PCB init = new PCB(1, "Init / Core", 0, 0, 8, 0.0, 0.0, true);
        return List.of(idle, init);
    }

    /**
     * Genera el lote estándar de 20 procesos de usuario con parámetros controlados.
     */
    public List<PCB> generarLote20() {
        return generarLote(20);
    }

    /**
     * Genera N procesos de usuario aleatorios siguiendo las cotas de las Secciones 3.3 y 6.1.
     */
    public List<PCB> generarLote(int cantidad) {
        if (cantidad < 1) {
            throw new IllegalArgumentException("cantidad debe ser >= 1, recibido: " + cantidad);
        }
        List<PCB> lote = new ArrayList<>(cantidad);
        for (int i = 0; i < cantidad; i++) {
            lote.add(crearProcesoAleatorio());
        }
        return lote;
    }

    private PCB crearProcesoAleatorio() {
        int pid = siguientePidUsuario++;
        String nombreBase = NOMBRES_BASE[(pid - 2) % NOMBRES_BASE.length];
        String nombre = nombreBase + "_" + pid;

        int burst = aleatorioInclusivo(BURST_MIN, BURST_MAX);
        int tamEjecutableKb = aleatorioInclusivo(TAM_EJEC_MIN_KB, TAM_EJEC_MAX_KB);
        int pctData = aleatorioInclusivo(PCT_DATA_MIN, PCT_DATA_MAX);
        int pctStackHeap = aleatorioInclusivo(PCT_STACK_HEAP_MIN, PCT_STACK_HEAP_MAX);
        int prioridad = aleatorioInclusivo(PRIORIDAD_MIN, PRIORIDAD_MAX);

        PCB pcb = new PCB(pid, nombre, burst, prioridad, tamEjecutableKb, pctData, pctStackHeap);
        pcb.establecerEventosIo(generarEventosIo(burst));
        return pcb;
    }

    /**
     * Crea un proceso manual con valores por defecto para DATA (20%) y STACK_HEAP (25%)
     * y genera automáticamente sus 5..20 interrupciones de E/S programadas.
     */
    public PCB crearProcesoManual(
            String nombre,
            int tamanoEjecutableKb,
            int burstTotal,
            int prioridad) {
        return crearProcesoManual(
                nombre,
                tamanoEjecutableKb,
                burstTotal,
                prioridad,
                PCT_DATA_MANUAL_POR_DEFECTO,
                PCT_STACK_HEAP_MANUAL_POR_DEFECTO,
                true
        );
    }

    /**
     * Crea un proceso manual permitiendo definir porcentajes de segmentación y si genera E/S.
     */
    public PCB crearProcesoManual(
            String nombre,
            int tamanoEjecutableKb,
            int burstTotal,
            int prioridad,
            double pctData,
            double pctStackHeap,
            boolean generarEventosIo) {
        if (prioridad < PRIORIDAD_MIN || prioridad > PRIORIDAD_MAX) {
            throw new IllegalArgumentException("La prioridad debe estar entre 1 y 5, recibido: " + prioridad);
        }
        int pid = siguientePidUsuario++;
        String nombreLimpio = (nombre == null || nombre.isBlank()) ? "Proc_" + pid : nombre.trim();
        PCB pcb = new PCB(pid, nombreLimpio, burstTotal, prioridad, tamanoEjecutableKb, pctData, pctStackHeap);
        if (generarEventosIo) {
            pcb.establecerEventosIo(generarEventosIo(burstTotal));
        }
        return pcb;
    }

    /**
     * Genera entre 5 y 20 eventos de E/S distribuidos a lo largo de la ráfaga útil del proceso.
     */
    public List<EventoIO> generarEventosIo(int burstTotal) {
        int cantidadEventos = aleatorioInclusivo(EVENTOS_IO_MIN, EVENTOS_IO_MAX);
        int maxTickUtil = Math.max(1, burstTotal - 1);
        List<TipoDispositivo> perifericos = TipoDispositivo.dispositivosUsuario();
        List<EventoIO> eventos = new ArrayList<>(cantidadEventos);

        for (int i = 0; i < cantidadEventos; i++) {
            // Distribución estratificada a lo largo de [1 .. maxTickUtil]
            int inicioTramo = 1 + ((i * maxTickUtil) / cantidadEventos);
            int finTramo = 1 + (((i + 1) * maxTickUtil) / cantidadEventos);
            int limiteSuperior = Math.min(maxTickUtil, Math.max(inicioTramo, finTramo));
            int tickDisparo = aleatorioInclusivo(
                    Math.min(inicioTramo, maxTickUtil),
                    limiteSuperior
            );

            TipoDispositivo dispositivo = perifericos.get(random.nextInt(perifericos.size()));
            int duracion = aleatorioInclusivo(DURACION_IO_MIN, DURACION_IO_MAX);
            eventos.add(new EventoIO(tickDisparo, dispositivo, duracion));
        }
        return eventos;
    }

    private int aleatorioInclusivo(int min, int max) {
        if (min >= max) {
            return min;
        }
        return min + random.nextInt((max - min) + 1);
    }

    public int getSiguientePidUsuario() {
        return siguientePidUsuario;
    }

    public void reiniciarContadorPid() {
        this.siguientePidUsuario = 2;
    }
}

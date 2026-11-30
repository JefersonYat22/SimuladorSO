package uni.edu.pe.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Bloque de Control de Proceso (PCB).
 * Mantiene estado, métricas de planificación, PC virtual, segmentación virtual y Tabla de Páginas.
 */
public final class PCB {

    public static final int TAMANO_PAGINA_KB = 4;
    public static final int TAMANO_PAGINA_BYTES = TAMANO_PAGINA_KB * 1024;
    public static final int TAMANO_INSTRUCCION_BYTES = 4;

    private final int pid;
    private final String nombre;
    private final boolean procesoSistema;
    private EstadoProceso estado;

    // Métricas de CPU y registro PC virtual
    private final int burstTotal;
    private int burstRestante;
    private int ticksEjecutados;
    private final int prioridad;
    private int pcVirtual;

    // Segmentación y Memoria Virtual
    private final int tamTextKb;
    private final int tamDataKb;
    private final int tamStackHeapKb;
    private final int tamTotalVirtualKb;

    // Páginas virtuales por segmento (4 KB c/u)
    private final int numPaginasText;
    private final int numPaginasData;
    private final int numPaginasStackHeap;
    private final int totalPaginas;

    // Tabla de páginas e interrupciones programadas
    private final List<PageTableEntry> tablaPaginas;
    private final List<EventoIO> eventosIo;

    // Métricas estadísticas
    private int tiempoLlegada;
    private Integer tiempoInicio;
    private Integer tiempoFinal;
    private int tiempoEspera;
    private int pageFaults;
    private int accesosMemoria;
    private boolean abortadoPorError;
    private String motivoTerminacion;

    public PCB(
            int pid,
            String nombre,
            int burstTotal,
            int prioridad,
            int tamanoEjecutableKb,
            double pctData,
            double pctStackHeap) {
        this(pid, nombre, burstTotal, prioridad, tamanoEjecutableKb, pctData, pctStackHeap, false);
    }

    public PCB(
            int pid,
            String nombre,
            int burstTotal,
            int prioridad,
            int tamanoEjecutableKb,
            double pctData,
            double pctStackHeap,
            boolean procesoSistema) {
        if (pid < 0) {
            throw new IllegalArgumentException("pid debe ser >= 0, recibido: " + pid);
        }
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("nombre no puede ser vacío");
        }
        if (burstTotal < 0 || (!procesoSistema && burstTotal == 0)) {
            throw new IllegalArgumentException("burstTotal inválido para proceso: " + burstTotal);
        }
        if (prioridad < 0) {
            throw new IllegalArgumentException("prioridad debe ser >= 0, recibido: " + prioridad);
        }
        if (tamanoEjecutableKb <= 0) {
            throw new IllegalArgumentException("tamanoEjecutableKb debe ser > 0, recibido: " + tamanoEjecutableKb);
        }
        if (pctData < 0 || pctStackHeap < 0) {
            throw new IllegalArgumentException("Los porcentajes de segmento no pueden ser negativos");
        }

        this.pid = pid;
        this.nombre = nombre;
        this.procesoSistema = procesoSistema;
        this.estado = EstadoProceso.NUEVO;

        this.burstTotal = burstTotal;
        this.burstRestante = burstTotal;
        this.ticksEjecutados = 0;
        this.prioridad = prioridad;
        this.pcVirtual = 0x0000;

        this.tamTextKb = tamanoEjecutableKb;
        this.tamDataKb = (int) Math.ceil(tamanoEjecutableKb * (pctData / 100.0));
        this.tamStackHeapKb = (int) Math.ceil(tamanoEjecutableKb * (pctStackHeap / 100.0));
        this.tamTotalVirtualKb = this.tamTextKb + this.tamDataKb + this.tamStackHeapKb;

        this.numPaginasText = (int) Math.ceil(this.tamTextKb / (double) TAMANO_PAGINA_KB);
        this.numPaginasData = (int) Math.ceil(this.tamDataKb / (double) TAMANO_PAGINA_KB);
        this.numPaginasStackHeap = (int) Math.ceil(this.tamStackHeapKb / (double) TAMANO_PAGINA_KB);
        this.totalPaginas = this.numPaginasText + this.numPaginasData + this.numPaginasStackHeap;

        this.tablaPaginas = inicializarTablaPaginas();
        this.eventosIo = new ArrayList<>();

        this.tiempoLlegada = 0;
        this.tiempoInicio = null;
        this.tiempoFinal = null;
        this.tiempoEspera = 0;
        this.pageFaults = 0;
        this.accesosMemoria = 0;
        this.abortadoPorError = false;
        this.motivoTerminacion = null;
    }

    private List<PageTableEntry> inicializarTablaPaginas() {
        List<PageTableEntry> tabla = new ArrayList<>(totalPaginas);
        int paginaId = 0;
        paginaId = agregarPaginasSegmento(tabla, paginaId, numPaginasText, TipoSegmento.TEXT);
        paginaId = agregarPaginasSegmento(tabla, paginaId, numPaginasData, TipoSegmento.DATA);
        agregarPaginasSegmento(tabla, paginaId, numPaginasStackHeap, TipoSegmento.STACK_HEAP);
        return Collections.unmodifiableList(tabla);
    }

    private int agregarPaginasSegmento(
            List<PageTableEntry> tabla,
            int paginaInicial,
            int cantidad,
            TipoSegmento segmento) {
        int paginaActual = paginaInicial;
        for (int i = 0; i < cantidad; i++) {
            tabla.add(new PageTableEntry(paginaActual, segmento));
            paginaActual++;
        }
        return paginaActual;
    }

    /**
     * Cambia el estado del proceso validando estrictamente la máquina de 5 estados.
     */
    public void transicionarA(EstadoProceso nuevoEstado) {
        Objects.requireNonNull(nuevoEstado, "nuevoEstado no puede ser null");
        if (!this.estado.puedeTransicionarA(nuevoEstado)) {
            throw new IllegalStateException(
                    String.format("Transición inválida para PID %d (%s): %s -> %s",
                            pid, nombre, this.estado, nuevoEstado));
        }
        this.estado = nuevoEstado;
    }

    /**
     * Consume 1 tick útil de CPU para este proceso.
     */
    public void consumirTickCpu() {
        if (burstRestante <= 0) {
            throw new IllegalStateException("PID " + pid + " no tiene ráfaga restante por consumir");
        }
        this.ticksEjecutados++;
        this.burstRestante--;
    }

    public void registrarAccesoMemoria() {
        this.accesosMemoria++;
    }

    public void incrementarPageFaults() {
        this.pageFaults++;
    }

    public void incrementarTiempoEspera() {
        this.tiempoEspera++;
    }

    public void agregarEventoIo(EventoIO evento) {
        Objects.requireNonNull(evento, "evento no puede ser null");
        this.eventosIo.add(evento);
        Collections.sort(this.eventosIo);
    }

    public void establecerEventosIo(List<EventoIO> eventos) {
        Objects.requireNonNull(eventos, "eventos no puede ser null");
        this.eventosIo.clear();
        this.eventosIo.addAll(eventos);
        Collections.sort(this.eventosIo);
    }

    public PageTableEntry getPageTableEntry(int paginaId) {
        if (paginaId < 0 || paginaId >= tablaPaginas.size()) {
            throw new IndexOutOfBoundsException(
                    "Página virtual " + paginaId + " fuera de rango [0.." + (tablaPaginas.size() - 1) + "]");
        }
        return tablaPaginas.get(paginaId);
    }

    /**
     * Retorna la dirección virtual base (en bytes) donde inicia el segmento solicitado.
     */
    public int getInicioSegmentoBytes(TipoSegmento segmento) {
        Objects.requireNonNull(segmento, "segmento no puede ser null");
        return switch (segmento) {
            case TEXT -> 0;
            case DATA -> numPaginasText * TAMANO_PAGINA_BYTES;
            case STACK_HEAP -> (numPaginasText + numPaginasData) * TAMANO_PAGINA_BYTES;
        };
    }

    /**
     * Retorna el tamaño asignado en bytes (múltiplo de 4 KB) del segmento indicado.
     */
    public int getTamanoSegmentoAsignadoBytes(TipoSegmento segmento) {
        Objects.requireNonNull(segmento, "segmento no puede ser null");
        return switch (segmento) {
            case TEXT -> numPaginasText * TAMANO_PAGINA_BYTES;
            case DATA -> numPaginasData * TAMANO_PAGINA_BYTES;
            case STACK_HEAP -> numPaginasStackHeap * TAMANO_PAGINA_BYTES;
        };
    }

    public int getCantidadMarcosEnRam() {
        int count = 0;
        for (PageTableEntry pte : tablaPaginas) {
            if (pte.isPresente()) {
                count++;
            }
        }
        return count;
    }

    public Integer getTurnaroundTime() {
        if (tiempoFinal == null) {
            return null;
        }
        return tiempoFinal - tiempoLlegada;
    }

    public double getTasaFallosPagina() {
        if (accesosMemoria == 0) {
            return 0.0;
        }
        return (double) pageFaults / accesosMemoria;
    }

    public double getPorcentajeAvanceCpu() {
        if (burstTotal == 0) {
            return 100.0;
        }
        return (ticksEjecutados * 100.0) / burstTotal;
    }

    public int getPid() {
        return pid;
    }

    public String getNombre() {
        return nombre;
    }

    public boolean isProcesoSistema() {
        return procesoSistema;
    }

    public EstadoProceso getEstado() {
        return estado;
    }

    public int getBurstTotal() {
        return burstTotal;
    }

    public int getBurstRestante() {
        return burstRestante;
    }

    public int getTicksEjecutados() {
        return ticksEjecutados;
    }

    public int getPrioridad() {
        return prioridad;
    }

    public int getPcVirtual() {
        return pcVirtual;
    }

    public void setPcVirtual(int pcVirtual) {
        int limiteVirtualBytes = totalPaginas * TAMANO_PAGINA_BYTES;
        if (pcVirtual < 0 || pcVirtual >= limiteVirtualBytes) {
            throw new IllegalArgumentException(
                    String.format("pcVirtual 0x%X fuera del espacio virtual [0..0x%X)", pcVirtual, limiteVirtualBytes));
        }
        this.pcVirtual = pcVirtual;
    }

    public int getTamTextKb() {
        return tamTextKb;
    }

    public int getTamDataKb() {
        return tamDataKb;
    }

    public int getTamStackHeapKb() {
        return tamStackHeapKb;
    }

    public int getTamTotalVirtualKb() {
        return tamTotalVirtualKb;
    }

    public int getNumPaginasText() {
        return numPaginasText;
    }

    public int getNumPaginasData() {
        return numPaginasData;
    }

    public int getNumPaginasStackHeap() {
        return numPaginasStackHeap;
    }

    public int getTotalPaginas() {
        return totalPaginas;
    }

    public List<PageTableEntry> getTablaPaginas() {
        return tablaPaginas;
    }

    public List<EventoIO> getEventosIo() {
        return Collections.unmodifiableList(eventosIo);
    }

    public int getTiempoLlegada() {
        return tiempoLlegada;
    }

    public void setTiempoLlegada(int tiempoLlegada) {
        this.tiempoLlegada = tiempoLlegada;
    }

    public Integer getTiempoInicio() {
        return tiempoInicio;
    }

    public void setTiempoInicio(Integer tiempoInicio) {
        this.tiempoInicio = tiempoInicio;
    }

    public Integer getTiempoFinal() {
        return tiempoFinal;
    }

    public void setTiempoFinal(Integer tiempoFinal) {
        this.tiempoFinal = tiempoFinal;
    }

    public int getTiempoEspera() {
        return tiempoEspera;
    }

    public int getPageFaults() {
        return pageFaults;
    }

    public int getAccesosMemoria() {
        return accesosMemoria;
    }

    public boolean isAbortadoPorError() {
        return abortadoPorError;
    }

    public void marcarAbortado(String motivo, int tickFinal) {
        this.abortadoPorError = true;
        this.motivoTerminacion = motivo;
        this.tiempoFinal = tickFinal;
        transicionarA(EstadoProceso.TERMINADO);
    }

    public void marcarCompletado(int tickFinal) {
        marcarCompletado(tickFinal, "Completado");
    }

    public void marcarCompletado(int tickFinal, String motivo) {
        this.abortadoPorError = false;
        this.motivoTerminacion = (motivo == null || motivo.isBlank()) ? "Completado" : motivo;
        this.tiempoFinal = tickFinal;
        transicionarA(EstadoProceso.TERMINADO);
    }

    public String getMotivoTerminacion() {
        return motivoTerminacion;
    }

    @Override
    public String toString() {
        return String.format(
                "PCB[PID=%d (%s), estado=%s, burst=%d/%d, págs=%d (T:%d/D:%d/SH:%d), PC=0x%04X]",
                pid, nombre, estado, ticksEjecutados, burstTotal,
                totalPaginas, numPaginasText, numPaginasData, numPaginasStackHeap, pcVirtual
        );
    }
}

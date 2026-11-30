package uni.edu.pe.hardware;

import uni.edu.pe.model.PCB;

import java.util.Objects;

/**
 * Simula la CPU física de un núcleo orientada a ticks discretos.
 * Mantiene el proceso activo, el registro PC virtual, el quantum_timer de hardware
 * y la última traducción realizada por la MMU para trazabilidad en el sistema.
 */
public final class CPU {

    private PCB procesoActivo;
    private int pcVirtual;
    private int quantumRestante;
    private long ticksTotales;
    private long ticksOcupados;
    private ResultadoTraduccionMMU ultimaTraduccion;
    private PageFaultException ultimoPageFault;

    /**
     * Restaura los registros de CPU para iniciar o reanudar la ejecución de un proceso.
     */
    public void cargarEstado(PCB proceso, int quantumAsignado) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (quantumAsignado < 0) {
            throw new IllegalArgumentException("quantumAsignado debe ser >= 0");
        }
        this.procesoActivo = proceso;
        this.pcVirtual = proceso.getPcVirtual();
        this.quantumRestante = quantumAsignado;
    }

    /**
     * Guarda el PC virtual de vuelta en el PCB activo y libera los registros de CPU.
     */
    public PCB descargarEstado() {
        PCB saliente = this.procesoActivo;
        if (saliente != null) {
            saliente.setPcVirtual(this.pcVirtual);
        }
        this.procesoActivo = null;
        this.pcVirtual = 0;
        this.quantumRestante = 0;
        return saliente;
    }

    /**
     * Actualiza el Program Counter virtual tanto en la CPU como en el PCB activo.
     */
    public void actualizarPcVirtual(int nuevoPcVirtual) {
        if (procesoActivo == null) {
            throw new IllegalStateException("No hay proceso activo en CPU para actualizar PC");
        }
        procesoActivo.setPcVirtual(nuevoPcVirtual);
        this.pcVirtual = nuevoPcVirtual;
    }

    /**
     * Descuenta 1 tick del contador quantum_timer y devuelve true si el quantum expiró.
     */
    public boolean decrementarQuantum() {
        if (quantumRestante > 0) {
            quantumRestante--;
        }
        return quantumRestante == 0;
    }

    public void registrarTick(boolean cpuOcupada) {
        ticksTotales++;
        if (cpuOcupada) {
            ticksOcupados++;
        }
    }

    public void registrarExitoMmu(ResultadoTraduccionMMU resultado) {
        this.ultimaTraduccion = resultado;
        this.ultimoPageFault = null;
    }

    public void registrarFalloMmu(PageFaultException fallo) {
        this.ultimoPageFault = fallo;
        this.ultimaTraduccion = null;
    }

    public boolean estaLibre() {
        return procesoActivo == null;
    }

    public PCB getProcesoActivo() {
        return procesoActivo;
    }

    public int getPcVirtual() {
        return pcVirtual;
    }

    public int getQuantumRestante() {
        return quantumRestante;
    }

    public long getTicksTotales() {
        return ticksTotales;
    }

    public long getTicksOcupados() {
        return ticksOcupados;
    }

    public ResultadoTraduccionMMU getUltimaTraduccion() {
        return ultimaTraduccion;
    }

    public PageFaultException getUltimoPageFault() {
        return ultimoPageFault;
    }

    public double getUtilizacionPorcentaje() {
        if (ticksTotales == 0) {
            return 0.0;
        }
        return (ticksOcupados * 100.0) / ticksTotales;
    }

    public void reiniciar() {
        this.procesoActivo = null;
        this.pcVirtual = 0;
        this.quantumRestante = 0;
        this.ticksTotales = 0L;
        this.ticksOcupados = 0L;
        this.ultimaTraduccion = null;
        this.ultimoPageFault = null;
    }
}

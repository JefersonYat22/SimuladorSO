package uni.edu.pe.scheduler;

import uni.edu.pe.hardware.CPU;
import uni.edu.pe.hardware.MMU;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;

import java.util.Objects;

/**
 * Dispatcher (Despachador) encargado del cambio de contexto (Context Switch):
 * guarda y restaura el PC virtual entre PCB y CPU, actualiza el PTBR de la MMU
 * y ejecuta las transiciones hacia y desde EJECUTANDO.
 */
public final class Dispatcher {

    private final CPU cpu;
    private final MMU mmu;
    private long totalCambiosContexto;

    public Dispatcher(CPU cpu, MMU mmu) {
        this.cpu = Objects.requireNonNull(cpu, "cpu no puede ser null");
        this.mmu = Objects.requireNonNull(mmu, "mmu no puede ser null");
    }

    /**
     * Realiza el cambio de contexto hacia el proceso seleccionado para ejecutar en CPU.
     */
    public void despachar(PCB proceso, int quantumAsignado, int tickActual) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (!cpu.estaLibre()) {
            throw new IllegalStateException(
                    "La CPU ya está ocupada por PID " + cpu.getProcesoActivo().getPid());
        }
        if (proceso.getEstado() != EstadoProceso.LISTO) {
            throw new IllegalStateException(
                    "Solo se puede despachar un proceso en estado LISTO, actual: " + proceso.getEstado());
        }
        if (tickActual < 0) {
            throw new IllegalArgumentException("tickActual debe ser >= 0");
        }

        proceso.transicionarA(EstadoProceso.EJECUTANDO);
        if (proceso.getTiempoInicio() == null) {
            proceso.setTiempoInicio(tickActual);
        }
        cpu.cargarEstado(proceso, quantumAsignado);
        mmu.cargarContexto(proceso);
        totalCambiosContexto++;
    }

    /**
     * Si la CPU está libre, selecciona y despacha el siguiente proceso de la Cola de Listos.
     */
    public PCB despacharSiguienteSiCpuLibre(CPUScheduler scheduler, int tickActual) {
        Objects.requireNonNull(scheduler, "scheduler no puede ser null");
        if (!cpu.estaLibre()) {
            return null;
        }
        PCB siguiente = scheduler.seleccionarSiguiente();
        if (siguiente == null) {
            return null;
        }
        int quantum = scheduler.getAlgoritmo().isUsaQuantum() ? scheduler.getQuantum() : 0;
        despachar(siguiente, quantum, tickActual);
        return siguiente;
    }

    /**
     * Evalúa expropiación inmediata si la política actual es apropiativa por llegada (SRTF/Prioridades).
     * Retorna el nuevo proceso despachado si hubo reemplazo o si la CPU estaba libre, o null si no cambió.
     */
    public PCB evaluarApropiacion(CPUScheduler scheduler, int tickActual) {
        Objects.requireNonNull(scheduler, "scheduler no puede ser null");
        if (cpu.estaLibre()) {
            return despacharSiguienteSiCpuLibre(scheduler, tickActual);
        }
        if (scheduler.debeDesalojar(cpu.getProcesoActivo())) {
            desalojarAColaListos(scheduler);
            return despacharSiguienteSiCpuLibre(scheduler, tickActual);
        }
        return null;
    }

    /**
     * Desaloja al proceso actual de la CPU por fin de quantum o apropiación y lo devuelve a LISTO.
     */
    public PCB desalojarAColaListos(CPUScheduler scheduler) {
        Objects.requireNonNull(scheduler, "scheduler no puede ser null");
        if (cpu.estaLibre()) {
            throw new IllegalStateException("No hay proceso en CPU para desalojar");
        }
        PCB saliente = cpu.descargarEstado();
        mmu.limpiarPtbr();
        saliente.transicionarA(EstadoProceso.LISTO);
        scheduler.encolarListo(saliente);
        return saliente;
    }

    /**
     * Suspende al proceso en CPU hacia BLOQUEADO (por Page Fault o Syscall de E/S)
     * y libera CPU y PTBR de inmediato.
     */
    public PCB bloquearProcesoActivo() {
        if (cpu.estaLibre()) {
            throw new IllegalStateException("No hay proceso en CPU para bloquear");
        }
        PCB saliente = cpu.descargarEstado();
        mmu.limpiarPtbr();
        saliente.transicionarA(EstadoProceso.BLOQUEADO);
        return saliente;
    }

    /**
     * Finaliza el proceso activo en CPU (normalmente o por aborto 0.5%) pasando a TERMINADO.
     */
    public PCB finalizarProcesoActivo(int tickActual, boolean abortado, String motivo) {
        if (cpu.estaLibre()) {
            throw new IllegalStateException("No hay proceso en CPU para finalizar");
        }
        PCB saliente = cpu.descargarEstado();
        mmu.limpiarPtbr();
        if (abortado) {
            saliente.marcarAbortado(motivo, tickActual);
        } else {
            saliente.marcarCompletado(tickActual, motivo);
        }
        return saliente;
    }

    public long getTotalCambiosContexto() {
        return totalCambiosContexto;
    }

    public void reiniciar() {
        totalCambiosContexto = 0L;
    }
}

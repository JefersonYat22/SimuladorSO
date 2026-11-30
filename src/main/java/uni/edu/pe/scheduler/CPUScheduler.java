package uni.edu.pe.scheduler;

import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;

import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * Planificador de CPU (Corto Plazo).
 * Administra la Cola de Listos y selecciona el siguiente proceso según FCFS, SJF, SRTF,
 * Round Robin o Prioridades (Apropiativo / No apropiativo).
 */
public final class CPUScheduler {

    private final LinkedList<PCB> colaListos = new LinkedList<>();
    private AlgoritmoPlanificacion algoritmo;
    private int quantum;

    public CPUScheduler() {
        this(AlgoritmoPlanificacion.ROUND_ROBIN, 4);
    }

    public CPUScheduler(AlgoritmoPlanificacion algoritmo, int quantum) {
        this.algoritmo = Objects.requireNonNull(algoritmo, "algoritmo no puede ser null");
        setQuantum(quantum);
    }

    /**
     * Agrega un proceso en estado LISTO al final de la Cola de Listos (sin duplicados).
     */
    public void encolarListo(PCB proceso) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        if (proceso.getEstado() != EstadoProceso.LISTO) {
            throw new IllegalStateException(
                    "Solo pueden entrar a la Cola de Listos procesos en estado LISTO, actual: "
                            + proceso.getEstado());
        }
        if (!colaListos.contains(proceso)) {
            colaListos.addLast(proceso);
        }
    }

    /**
     * Selecciona y remueve de la Cola de Listos el siguiente proceso según el algoritmo activo.
     * Los empates de ráfaga o prioridad respetan el orden de llegada FIFO en la cola.
     */
    public PCB seleccionarSiguiente() {
        if (colaListos.isEmpty()) {
            return null;
        }
        return switch (algoritmo) {
            case FCFS, ROUND_ROBIN -> colaListos.removeFirst();
            case SJF, SRTF -> removerMejor(Comparator.comparingInt(PCB::getBurstRestante));
            case PRIORIDAD_NO_APROPIATIVA, PRIORIDAD_APROPIATIVA ->
                    removerMejor(Comparator.comparingInt(PCB::getPrioridad));
        };
    }

    private PCB removerMejor(Comparator<PCB> criterio) {
        int indiceMejor = 0;
        PCB mejor = colaListos.get(0);
        for (int i = 1; i < colaListos.size(); i++) {
            PCB candidato = colaListos.get(i);
            if (criterio.compare(candidato, mejor) < 0) {
                mejor = candidato;
                indiceMejor = i;
            }
        }
        colaListos.remove(indiceMejor);
        return mejor;
    }

    /**
     * Evalúa si algún proceso en la Cola de Listos debe desalojar al proceso actual en CPU
     * bajo una política apropiativa por llegada (SRTF o Prioridades Apropiativo).
     */
    public boolean debeDesalojar(PCB procesoEnCpu) {
        if (procesoEnCpu == null || colaListos.isEmpty() || !algoritmo.isApropiativoPorLlegada()) {
            return false;
        }
        return switch (algoritmo) {
            case SRTF -> colaListos.stream()
                    .anyMatch(p -> p.getBurstRestante() < procesoEnCpu.getBurstRestante());
            case PRIORIDAD_APROPIATIVA -> colaListos.stream()
                    .anyMatch(p -> p.getPrioridad() < procesoEnCpu.getPrioridad());
            default -> false;
        };
    }

    /**
     * Incrementa en 1 tick el tiempo de espera de todos los procesos que aguardan en Cola de Listos.
     */
    public void registrarTickEspera() {
        for (PCB proceso : colaListos) {
            proceso.incrementarTiempoEspera();
        }
    }

    public boolean estaVacia() {
        return colaListos.isEmpty();
    }

    public int cantidadListos() {
        return colaListos.size();
    }

    public List<PCB> getColaListosSnapshot() {
        return List.copyOf(colaListos);
    }

    public AlgoritmoPlanificacion getAlgoritmo() {
        return algoritmo;
    }

    public void setAlgoritmo(AlgoritmoPlanificacion algoritmo) {
        this.algoritmo = Objects.requireNonNull(algoritmo, "algoritmo no puede ser null");
    }

    public int getQuantum() {
        return quantum;
    }

    public void setQuantum(int quantum) {
        if (quantum < 1) {
            throw new IllegalArgumentException("El quantum debe ser >= 1, recibido: " + quantum);
        }
        this.quantum = quantum;
    }

    public void reiniciar() {
        colaListos.clear();
    }
}

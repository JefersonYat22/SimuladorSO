package uni.edu.pe.scheduler;

/**
 * Políticas de planificación de corto plazo de la CPU soportadas por el simulador (Sección 5.2).
 */
public enum AlgoritmoPlanificacion {
    FCFS("FCFS (No apropiativo)", false, false),
    SJF("SJF (No apropiativo)", false, false),
    SRTF("SRTF (Apropiativo)", true, false),
    ROUND_ROBIN("Round Robin", false, true),
    PRIORIDAD_NO_APROPIATIVA("Prioridades (No apropiativo)", false, false),
    PRIORIDAD_APROPIATIVA("Prioridades (Apropiativo)", true, false);

    private final String nombreMostrado;
    private final boolean apropiativoPorLlegada;
    private final boolean usaQuantum;

    AlgoritmoPlanificacion(
            String nombreMostrado,
            boolean apropiativoPorLlegada,
            boolean usaQuantum) {
        this.nombreMostrado = nombreMostrado;
        this.apropiativoPorLlegada = apropiativoPorLlegada;
        this.usaQuantum = usaQuantum;
    }

    public String getNombreMostrado() {
        return nombreMostrado;
    }

    /**
     * Indica si la entrada o despertar de un proceso en la Cola de Listos puede desalojar
     * inmediatamente al proceso actualmente en CPU (SRTF y Prioridades Apropiativa).
     */
    public boolean isApropiativoPorLlegada() {
        return apropiativoPorLlegada;
    }

    /**
     * Indica si la política usa el contador de hardware quantum_timer (Round Robin).
     */
    public boolean isUsaQuantum() {
        return usaQuantum;
    }

    @Override
    public String toString() {
        return nombreMostrado;
    }
}

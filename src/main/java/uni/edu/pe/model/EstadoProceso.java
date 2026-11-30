package uni.edu.pe.model;

/**
 * Representa los 5 estados clásicos de un proceso y valida sus transiciones estrictas.
 */
public enum EstadoProceso {
    NUEVO,
    LISTO,
    EJECUTANDO,
    BLOQUEADO,
    TERMINADO;

    /**
     * Verifica si es válida la transición directa desde este estado hacia el estado destino,
     * según la máquina de estados del simulador (Sección 5.1).
     */
    public boolean puedeTransicionarA(EstadoProceso destino) {
        if (destino == null) {
            return false;
        }
        return switch (this) {
            case NUEVO -> destino == LISTO;
            case LISTO -> destino == EJECUTANDO;
            case EJECUTANDO -> destino == LISTO || destino == BLOQUEADO || destino == TERMINADO;
            case BLOQUEADO -> destino == LISTO;
            case TERMINADO -> false;
        };
    }
}

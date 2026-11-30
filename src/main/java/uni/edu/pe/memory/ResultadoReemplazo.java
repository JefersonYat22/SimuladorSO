package uni.edu.pe.memory;

/**
 * Resultado detallado de la asignación o reemplazo de un marco físico al atender un Page Fault.
 */
public record ResultadoReemplazo(
        int marcoAsignado,
        boolean huboReemplazo,
        Integer pidVictima,
        String nombreVictima,
        Integer paginaVictima,
        boolean swapOutRealizado) {
}

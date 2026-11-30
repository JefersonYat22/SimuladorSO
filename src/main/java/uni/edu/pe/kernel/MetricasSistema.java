package uni.edu.pe.kernel;

/**
 * Snapshot inmutable de las métricas globales de rendimiento en tiempo real del simulador.
 */
public record MetricasSistema(
        long tickActual,
        int totalProcesosUsuario,
        int procesosNuevos,
        int procesosListos,
        int procesosEjecutando,
        int procesosBloqueados,
        int procesosTerminados,
        int procesosAbortados,
        double tiempoEsperaMedio,
        double tiempoRetornoMedio,
        double tasaFallosPaginaGlobal,
        long totalPageFaults,
        long totalAccesosMemoria,
        double utilizacionCpuPorcentaje,
        long cambiosContexto,
        long totalReemplazos,
        int marcosOcupadosUsuario,
        int marcosLibresUsuario) {

    public double getTasaFallosPaginaPorcentaje() {
        return tasaFallosPaginaGlobal * 100.0;
    }
}

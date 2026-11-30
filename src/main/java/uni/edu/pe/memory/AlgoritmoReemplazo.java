package uni.edu.pe.memory;

/**
 * Algoritmos de reemplazo global de páginas sobre los marcos de usuario (4..255)
 * según la Sesión 8 del curso: FIFO, Segunda Oportunidad, NRU y LRU.
 */
public enum AlgoritmoReemplazo {
    FIFO("FIFO", "FIFO (First-In, First-Out)"),
    SEGUNDA_OPORTUNIDAD("Segunda Oportunidad", "Segunda Oportunidad (Second Chance / bit R)"),
    NRU("NRU", "NRU (Not Recently Used / Clases R y M)"),
    LRU("LRU", "LRU (Least Recently Used)");

    private final String nombreCorto;
    private final String descripcion;

    AlgoritmoReemplazo(String nombreCorto, String descripcion) {
        this.nombreCorto = nombreCorto;
        this.descripcion = descripcion;
    }

    public String getNombreCorto() {
        return nombreCorto;
    }

    public String getDescripcion() {
        return descripcion;
    }

    @Override
    public String toString() {
        return nombreCorto;
    }
}

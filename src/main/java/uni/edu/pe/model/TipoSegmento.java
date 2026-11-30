package uni.edu.pe.model;

/**
 * Segmentos lógicos separados de un proceso en memoria virtual.
 * Cada segmento ocupa páginas virtuales independientes sin mezclarse entre sí.
 */
public enum TipoSegmento {
    TEXT("TEXT", "Código ejecutable"),
    DATA("DATA", "Datos globales"),
    STACK_HEAP("STACK_HEAP", "Pila y memoria dinámica");

    private final String etiqueta;
    private final String descripcion;

    TipoSegmento(String etiqueta, String descripcion) {
        this.etiqueta = etiqueta;
        this.descripcion = descripcion;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public String getDescripcion() {
        return descripcion;
    }
}

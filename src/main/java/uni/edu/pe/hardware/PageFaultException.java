package uni.edu.pe.hardware;

import uni.edu.pe.model.TipoSegmento;

/**
 * Excepción de hardware disparada por la MMU cuando la página virtual solicitada
 * tiene su bit de validez en false (ausente en RAM / residente en Swap).
 */
public final class PageFaultException extends Exception {

    private final int paginaVirtual;
    private final int direccionVirtual;
    private final TipoSegmento tipoSegmento;

    public PageFaultException(int paginaVirtual, int direccionVirtual, TipoSegmento tipoSegmento) {
        super(String.format(
                "Page Fault en página virtual %d (dirección 0x%04X, segmento %s)",
                paginaVirtual,
                direccionVirtual,
                tipoSegmento != null ? tipoSegmento.getEtiqueta() : "DESCONOCIDO"));
        this.paginaVirtual = paginaVirtual;
        this.direccionVirtual = direccionVirtual;
        this.tipoSegmento = tipoSegmento;
    }

    public int getPaginaVirtual() {
        return paginaVirtual;
    }

    public int getDireccionVirtual() {
        return direccionVirtual;
    }

    public TipoSegmento getTipoSegmento() {
        return tipoSegmento;
    }
}

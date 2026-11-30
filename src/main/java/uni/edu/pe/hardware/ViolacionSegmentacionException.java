package uni.edu.pe.hardware;

/**
 * Excepción disparada por la MMU ante un acceso fuera de los límites del espacio virtual del proceso.
 */
public final class ViolacionSegmentacionException extends RuntimeException {

    private final int direccionVirtual;
    private final int paginaVirtual;

    public ViolacionSegmentacionException(int direccionVirtual, int paginaVirtual, String mensaje) {
        super(mensaje);
        this.direccionVirtual = direccionVirtual;
        this.paginaVirtual = paginaVirtual;
    }

    public int getDireccionVirtual() {
        return direccionVirtual;
    }

    public int getPaginaVirtual() {
        return paginaVirtual;
    }
}

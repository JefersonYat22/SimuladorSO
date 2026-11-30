package uni.edu.pe.memory;

/**
 * Estado físico de cada marco de la RAM dentro del mapa de bits del Kernel.
 */
public enum EstadoMarco {
    LIBRE,
    KERNEL,
    RESERVADO_SWAP_IN,
    OCUPADO
}

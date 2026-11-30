package uni.edu.pe.memory;

import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.PageTableEntry;

/**
 * Snapshot descriptivo de un marco físico (0..255) en la tabla global de marcos del MemoryManager.
 */
public record MarcoInfo(
        int marcoId,
        EstadoMarco estado,
        PCB proceso,
        PageTableEntry pagina,
        long ordenCarga) {

    public static MarcoInfo libre(int marcoId) {
        return new MarcoInfo(marcoId, EstadoMarco.LIBRE, null, null, 0L);
    }

    public boolean estaOcupadoEnBitmap() {
        return estado != EstadoMarco.LIBRE;
    }

    /**
     * Indica si el marco pertenece a un proceso de usuario con carga completa y puede
     * ser seleccionado como víctima por FIFO o LRU (nunca marcos de Kernel ni en tránsito Swap-in).
     */
    public boolean esElegibleParaReemplazo() {
        return estado == EstadoMarco.OCUPADO
                && marcoId >= MemoriaRAM.PRIMER_MARCO_USUARIO
                && proceso != null
                && !proceso.isProcesoSistema()
                && pagina != null
                && pagina.isPresente();
    }
}

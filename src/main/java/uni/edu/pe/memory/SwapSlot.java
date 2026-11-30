package uni.edu.pe.memory;

import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.model.TipoSegmento;

import java.util.Arrays;
import java.util.Objects;

/**
 * Ranura de 4 KB dentro del Disco_Swap asociada a una página virtual específica de un proceso.
 */
public final class SwapSlot {

    private final int pid;
    private final int paginaId;
    private final TipoSegmento tipoSegmento;
    private byte[] datos;

    public SwapSlot(int pid, int paginaId, TipoSegmento tipoSegmento, byte[] datosIniciales) {
        if (pid < 0) {
            throw new IllegalArgumentException("pid debe ser >= 0");
        }
        if (paginaId < 0) {
            throw new IllegalArgumentException("paginaId debe ser >= 0");
        }
        this.pid = pid;
        this.paginaId = paginaId;
        this.tipoSegmento = Objects.requireNonNull(tipoSegmento, "tipoSegmento no puede ser null");
        setDatos(datosIniciales);
    }

    public int getPid() {
        return pid;
    }

    public int getPaginaId() {
        return paginaId;
    }

    public TipoSegmento getTipoSegmento() {
        return tipoSegmento;
    }

    public byte[] getDatos() {
        return Arrays.copyOf(datos, MemoriaRAM.TAMANO_MARCO_BYTES);
    }

    public void setDatos(byte[] nuevosDatos) {
        Objects.requireNonNull(nuevosDatos, "datos no puede ser null");
        if (nuevosDatos.length > MemoriaRAM.TAMANO_MARCO_BYTES) {
            throw new IllegalArgumentException(
                    "El tamaño de página en Swap excede 4096 bytes: " + nuevosDatos.length);
        }
        this.datos = new byte[MemoriaRAM.TAMANO_MARCO_BYTES];
        System.arraycopy(nuevosDatos, 0, this.datos, 0, nuevosDatos.length);
    }
}

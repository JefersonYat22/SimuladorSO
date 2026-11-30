package uni.edu.pe.hardware;

import java.util.Arrays;
import java.util.Objects;

/**
 * Simula la Memoria RAM Física de 1 MB (1,048,576 bytes),
 * organizada en 256 marcos de 4 KB (4096 bytes) direccionables de 0x00000 a 0xFFFFF.
 */
public final class MemoriaRAM {

    public static final int TAMANO_TOTAL_BYTES = 1024 * 1024;
    public static final int TAMANO_MARCO_BYTES = 4096;
    public static final int TOTAL_MARCOS = TAMANO_TOTAL_BYTES / TAMANO_MARCO_BYTES;
    public static final int MARCOS_RESERVADOS_KERNEL = 4;
    public static final int PRIMER_MARCO_USUARIO = MARCOS_RESERVADOS_KERNEL;
    public static final int DIRECCION_FISICA_MAXIMA = TAMANO_TOTAL_BYTES - 1;

    private final byte[][] marcos;

    public MemoriaRAM() {
        this.marcos = new byte[TOTAL_MARCOS][TAMANO_MARCO_BYTES];
    }

    /**
     * Retorna una copia del contenido de 4 KB almacenado en el marco físico indicado.
     */
    public byte[] leerMarco(int marcoId) {
        validarMarcoId(marcoId);
        return Arrays.copyOf(marcos[marcoId], TAMANO_MARCO_BYTES);
    }

    /**
     * Escribe el contenido de una página (hasta 4096 bytes) en el marco físico indicado.
     */
    public void escribirMarco(int marcoId, byte[] contenido) {
        validarMarcoId(marcoId);
        Objects.requireNonNull(contenido, "contenido no puede ser null");
        if (contenido.length > TAMANO_MARCO_BYTES) {
            throw new IllegalArgumentException(
                    "El contenido excede el tamaño de marco (4096 bytes): " + contenido.length);
        }
        Arrays.fill(marcos[marcoId], (byte) 0);
        System.arraycopy(contenido, 0, marcos[marcoId], 0, contenido.length);
    }

    /**
     * Limpia a ceros el contenido del marco físico especificado.
     */
    public void limpiarMarco(int marcoId) {
        validarMarcoId(marcoId);
        Arrays.fill(marcos[marcoId], (byte) 0);
    }

    /**
     * Lee un byte desde una dirección física válida [0x00000 .. 0xFFFFF].
     */
    public byte leerByte(int direccionFisica) {
        validarDireccionFisica(direccionFisica);
        int marco = calcularMarco(direccionFisica);
        int offset = calcularDesplazamiento(direccionFisica);
        return marcos[marco][offset];
    }

    /**
     * Escribe un byte en una dirección física válida [0x00000 .. 0xFFFFF].
     */
    public void escribirByte(int direccionFisica, byte valor) {
        validarDireccionFisica(direccionFisica);
        int marco = calcularMarco(direccionFisica);
        int offset = calcularDesplazamiento(direccionFisica);
        marcos[marco][offset] = valor;
    }

    /**
     * Reinicia por completo todos los marcos físicos de la RAM.
     */
    public void reiniciar() {
        for (int i = 0; i < TOTAL_MARCOS; i++) {
            Arrays.fill(marcos[i], (byte) 0);
        }
    }

    public static void validarMarcoId(int marcoId) {
        if (marcoId < 0 || marcoId >= TOTAL_MARCOS) {
            throw new IllegalArgumentException(
                    "marcoId fuera de rango [0.." + (TOTAL_MARCOS - 1) + "]: " + marcoId);
        }
    }

    public static void validarDireccionFisica(int direccionFisica) {
        if (direccionFisica < 0 || direccionFisica > DIRECCION_FISICA_MAXIMA) {
            throw new IllegalArgumentException(
                    String.format("Dirección física fuera de rango [0x00000..0xFFFFF]: 0x%X", direccionFisica));
        }
    }

    public static int direccionInicioMarco(int marcoId) {
        validarMarcoId(marcoId);
        return marcoId * TAMANO_MARCO_BYTES;
    }

    public static int direccionFinMarco(int marcoId) {
        validarMarcoId(marcoId);
        return ((marcoId + 1) * TAMANO_MARCO_BYTES) - 1;
    }

    public static int calcularMarco(int direccionFisica) {
        validarDireccionFisica(direccionFisica);
        return direccionFisica / TAMANO_MARCO_BYTES;
    }

    public static int calcularDesplazamiento(int direccionFisica) {
        validarDireccionFisica(direccionFisica);
        return direccionFisica % TAMANO_MARCO_BYTES;
    }

    public static String formatearDireccionHex(int direccionFisica) {
        validarDireccionFisica(direccionFisica);
        return String.format("0x%05X", direccionFisica);
    }
}

package uni.edu.pe.hardware;

import uni.edu.pe.model.TipoSegmento;

/**
 * Resultado detallado de una traducción exitosa realizada por la MMU.
 */
public record ResultadoTraduccionMMU(
        int direccionVirtual,
        int paginaVirtual,
        int desplazamiento,
        TipoSegmento tipoSegmento,
        int marcoFisico,
        int direccionFisica,
        boolean escritura,
        boolean hit) {

    public String direccionVirtualHex() {
        return direccionVirtual > 0xFFFF
                ? String.format("0x%05X", direccionVirtual)
                : String.format("0x%04X", direccionVirtual);
    }

    public String direccionFisicaHex() {
        return String.format("0x%05X", direccionFisica);
    }
}

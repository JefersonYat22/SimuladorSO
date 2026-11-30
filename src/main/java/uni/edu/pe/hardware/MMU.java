package uni.edu.pe.hardware;

import uni.edu.pe.model.PCB;
import uni.edu.pe.model.PageTableEntry;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Unidad de Manejo de Memoria (MMU) simulada.
 * Mantiene el registro PTBR del proceso activo, descompone direcciones virtuales en (p, d),
 * protege los límites de la tabla de páginas y traduce a dirección física o dispara PageFaultException.
 */
public final class MMU {

    private List<PageTableEntry> ptbr;

    /**
     * Carga el registro PTBR apuntando a la Tabla de Páginas del proceso en ejecución.
     */
    public void cargarContexto(PCB proceso) {
        if (proceso == null) {
            this.ptbr = null;
        } else {
            this.ptbr = proceso.getTablaPaginas();
        }
    }

    /**
     * Carga directamente la Tabla de Páginas en el registro PTBR.
     */
    public void setPtbr(List<PageTableEntry> tablaPaginas) {
        this.ptbr = Objects.requireNonNull(tablaPaginas, "tablaPaginas no puede ser null");
    }

    public void limpiarPtbr() {
        this.ptbr = null;
    }

    public List<PageTableEntry> getPtbr() {
        return ptbr == null ? null : Collections.unmodifiableList(ptbr);
    }

    public static int extraerPaginaVirtual(int direccionVirtual) {
        if (direccionVirtual < 0) {
            throw new ViolacionSegmentacionException(
                    direccionVirtual, -1, "Dirección virtual negativa inválida: " + direccionVirtual);
        }
        return direccionVirtual / MemoriaRAM.TAMANO_MARCO_BYTES;
    }

    public static int extraerDesplazamiento(int direccionVirtual) {
        if (direccionVirtual < 0) {
            throw new ViolacionSegmentacionException(
                    direccionVirtual, -1, "Dirección virtual negativa inválida: " + direccionVirtual);
        }
        return direccionVirtual % MemoriaRAM.TAMANO_MARCO_BYTES;
    }

    public static int calcularDireccionFisica(int marcoId, int desplazamiento) {
        MemoriaRAM.validarMarcoId(marcoId);
        if (desplazamiento < 0 || desplazamiento >= MemoriaRAM.TAMANO_MARCO_BYTES) {
            throw new IllegalArgumentException(
                    "Desplazamiento fuera de rango [0..4095]: " + desplazamiento);
        }
        int direccionFisica = (marcoId * MemoriaRAM.TAMANO_MARCO_BYTES) + desplazamiento;
        MemoriaRAM.validarDireccionFisica(direccionFisica);
        return direccionFisica;
    }

    /**
     * Traduce una dirección virtual de lectura en el tick actual.
     */
    public ResultadoTraduccionMMU traducir(int direccionVirtual, long tickActual) throws PageFaultException {
        return traducir(direccionVirtual, tickActual, false);
    }

    /**
     * Traduce una dirección virtual usando aritmética de páginas de 4 KB y el PTBR activo.
     * Si la página está ausente (presente == false), aborta lanzando PageFaultException.
     */
    public ResultadoTraduccionMMU traducir(int direccionVirtual, long tickActual, boolean esEscritura)
            throws PageFaultException {
        if (ptbr == null) {
            throw new IllegalStateException("MMU sin PTBR cargado para traducir dirección");
        }
        if (tickActual < 0) {
            throw new IllegalArgumentException("tickActual debe ser >= 0, recibido: " + tickActual);
        }

        int paginaVirtual = extraerPaginaVirtual(direccionVirtual);
        int desplazamiento = extraerDesplazamiento(direccionVirtual);

        if (paginaVirtual >= ptbr.size()) {
            throw new ViolacionSegmentacionException(
                    direccionVirtual,
                    paginaVirtual,
                    String.format(
                            "Violación de segmentación: página %d fuera de rango [0..%d) para dir 0x%X",
                            paginaVirtual, ptbr.size(), direccionVirtual));
        }

        PageTableEntry pte = ptbr.get(paginaVirtual);
        if (!pte.isPresente()) {
            throw new PageFaultException(paginaVirtual, direccionVirtual, pte.getTipoSegmento());
        }

        Integer marcoId = pte.getMarcoId();
        if (marcoId == null) {
            throw new IllegalStateException(
                    "Inconsistencia en PTE: página " + paginaVirtual + " marcada presente con marcoId = null");
        }

        pte.registrarAcceso(tickActual, esEscritura);
        int direccionFisica = calcularDireccionFisica(marcoId, desplazamiento);

        return new ResultadoTraduccionMMU(
                direccionVirtual,
                paginaVirtual,
                desplazamiento,
                pte.getTipoSegmento(),
                marcoId,
                direccionFisica,
                esEscritura,
                true
        );
    }
}

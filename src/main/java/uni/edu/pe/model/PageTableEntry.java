package uni.edu.pe.model;

import java.util.Objects;

/**
 * Entrada de la Tabla de Páginas (PTE) asociada a una página virtual de un proceso.
 * Registra residencia en RAM (bit V/i), marco físico asignado, bits M/R y marcas de tiempo FIFO/LRU.
 */
public final class PageTableEntry {

    private final int paginaId;
    private final TipoSegmento tipoSegmento;
    private boolean presente;
    private Integer marcoId;
    private boolean modificado;
    private boolean referenciado;
    private long timestampLlegadaRam;
    private long timestampUltimoAcceso;

    public PageTableEntry(int paginaId, TipoSegmento tipoSegmento) {
        if (paginaId < 0) {
            throw new IllegalArgumentException("paginaId debe ser >= 0, recibido: " + paginaId);
        }
        this.paginaId = paginaId;
        this.tipoSegmento = Objects.requireNonNull(tipoSegmento, "tipoSegmento no puede ser null");
        this.presente = false;
        this.marcoId = null;
        this.modificado = false;
        this.referenciado = false;
        this.timestampLlegadaRam = 0L;
        this.timestampUltimoAcceso = 0L;
    }

    /**
     * Marca la página como residente en el marco físico indicado dentro de la RAM.
     */
    public void cargarEnMarco(int marcoFisico, long tickActual) {
        if (marcoFisico < 0 || marcoFisico >= 256) {
            throw new IllegalArgumentException("marcoFisico fuera de rango [0..255]: " + marcoFisico);
        }
        this.presente = true;
        this.marcoId = marcoFisico;
        this.modificado = false;
        this.referenciado = true;
        this.timestampLlegadaRam = tickActual;
        this.timestampUltimoAcceso = tickActual;
    }

    /**
     * Marca la página como ausente en RAM tras ser desalojada hacia Swap o liberada.
     */
    public void desalojarASwap() {
        this.presente = false;
        this.marcoId = null;
        this.modificado = false;
        this.referenciado = false;
    }

    /**
     * Actualiza los bits de uso y marcas temporales cuando la MMU produce un Page Hit.
     */
    public void registrarAcceso(long tickActual, boolean escritura) {
        this.referenciado = true;
        this.timestampUltimoAcceso = tickActual;
        if (escritura) {
            this.modificado = true;
        }
    }

    public int getPaginaId() {
        return paginaId;
    }

    public TipoSegmento getTipoSegmento() {
        return tipoSegmento;
    }

    public boolean isPresente() {
        return presente;
    }

    public void setPresente(boolean presente) {
        this.presente = presente;
    }

    public Integer getMarcoId() {
        return marcoId;
    }

    public void setMarcoId(Integer marcoId) {
        if (marcoId != null && (marcoId < 0 || marcoId >= 256)) {
            throw new IllegalArgumentException("marcoId fuera de rango [0..255]: " + marcoId);
        }
        this.marcoId = marcoId;
    }

    public boolean isModificado() {
        return modificado;
    }

    public void setModificado(boolean modificado) {
        this.modificado = modificado;
    }

    public boolean isReferenciado() {
        return referenciado;
    }

    public void setReferenciado(boolean referenciado) {
        this.referenciado = referenciado;
    }

    public long getTimestampLlegadaRam() {
        return timestampLlegadaRam;
    }

    public void setTimestampLlegadaRam(long timestampLlegadaRam) {
        this.timestampLlegadaRam = timestampLlegadaRam;
    }

    public long getTimestampUltimoAcceso() {
        return timestampUltimoAcceso;
    }

    public void setTimestampUltimoAcceso(long timestampUltimoAcceso) {
        this.timestampUltimoAcceso = timestampUltimoAcceso;
    }

    @Override
    public String toString() {
        return String.format(
                "PTE[pag=%d, seg=%s, V=%b, marco=%s, M=%b, R=%b]",
                paginaId,
                tipoSegmento.getEtiqueta(),
                presente,
                marcoId,
                modificado,
                referenciado
        );
    }
}

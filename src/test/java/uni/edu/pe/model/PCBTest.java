package uni.edu.pe.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PCBTest {

    @Test
    void debeCalcularSegmentosYPaginasSeparadasCorrectamente() {
        PCB pcb = new PCB(2, "Compilador", 30, 2, 100, 20.0, 30.0);

        assertEquals(100, pcb.getTamTextKb());
        assertEquals(20, pcb.getTamDataKb());
        assertEquals(30, pcb.getTamStackHeapKb());
        assertEquals(150, pcb.getTamTotalVirtualKb());

        assertEquals(25, pcb.getNumPaginasText());
        assertEquals(5, pcb.getNumPaginasData());
        assertEquals(8, pcb.getNumPaginasStackHeap());
        assertEquals(38, pcb.getTotalPaginas());
        assertEquals(38, pcb.getTablaPaginas().size());

        // Verificar separación estricta por segmento e inicialización por demanda
        for (int i = 0; i < 25; i++) {
            assertEquals(TipoSegmento.TEXT, pcb.getPageTableEntry(i).getTipoSegmento());
            assertFalse(pcb.getPageTableEntry(i).isPresente());
            assertNull(pcb.getPageTableEntry(i).getMarcoId());
        }
        for (int i = 25; i < 30; i++) {
            assertEquals(TipoSegmento.DATA, pcb.getPageTableEntry(i).getTipoSegmento());
            assertFalse(pcb.getPageTableEntry(i).isPresente());
        }
        for (int i = 30; i < 38; i++) {
            assertEquals(TipoSegmento.STACK_HEAP, pcb.getPageTableEntry(i).getTipoSegmento());
            assertFalse(pcb.getPageTableEntry(i).isPresente());
        }

        assertEquals(0, pcb.getInicioSegmentoBytes(TipoSegmento.TEXT));
        assertEquals(25 * 4096, pcb.getInicioSegmentoBytes(TipoSegmento.DATA));
        assertEquals(30 * 4096, pcb.getInicioSegmentoBytes(TipoSegmento.STACK_HEAP));
        assertEquals(0, pcb.getCantidadMarcosEnRam());
    }

    @Test
    void debeRedondearHaciaArribaTamanosYMarcosNoMultiplos() {
        PCB pcb = new PCB(3, "Editor", 15, 3, 35, 15.0, 25.0);

        // 35 KB -> 9 págs TEXT; ceil(5.25)=6 KB -> 2 págs DATA; ceil(8.75)=9 KB -> 3 págs STACK_HEAP
        assertEquals(35, pcb.getTamTextKb());
        assertEquals(6, pcb.getTamDataKb());
        assertEquals(9, pcb.getTamStackHeapKb());
        assertEquals(9, pcb.getNumPaginasText());
        assertEquals(2, pcb.getNumPaginasData());
        assertEquals(3, pcb.getNumPaginasStackHeap());
        assertEquals(14, pcb.getTotalPaginas());
    }

    @Test
    void debeHacerCumplirMaquinaEstrictaDeCincoEstados() {
        PCB pcb = new PCB(4, "Browser", 20, 1, 40, 10.0, 20.0);
        assertEquals(EstadoProceso.NUEVO, pcb.getEstado());

        // Transición prohibida directa NUEVO -> EJECUTANDO
        assertThrows(IllegalStateException.class, () -> pcb.transicionarA(EstadoProceso.EJECUTANDO));

        pcb.transicionarA(EstadoProceso.LISTO);
        pcb.transicionarA(EstadoProceso.EJECUTANDO);
        pcb.transicionarA(EstadoProceso.BLOQUEADO);

        // BLOQUEADO no puede pasar directo a EJECUTANDO ni TERMINADO
        assertThrows(IllegalStateException.class, () -> pcb.transicionarA(EstadoProceso.EJECUTANDO));
        assertThrows(IllegalStateException.class, () -> pcb.transicionarA(EstadoProceso.TERMINADO));

        pcb.transicionarA(EstadoProceso.LISTO);
        pcb.transicionarA(EstadoProceso.EJECUTANDO);
        pcb.marcarCompletado(45);

        assertEquals(EstadoProceso.TERMINADO, pcb.getEstado());
        assertEquals(45, pcb.getTurnaroundTime());
        assertThrows(IllegalStateException.class, () -> pcb.transicionarA(EstadoProceso.LISTO));
    }

    @Test
    void debeOrdenarEventosIoYCalcularMetricas() {
        PCB pcb = new PCB(5, "Player", 10, 4, 20, 10.0, 15.0);
        pcb.agregarEventoIo(new EventoIO(7, TipoDispositivo.IMPRESORA, 12));
        pcb.agregarEventoIo(new EventoIO(2, TipoDispositivo.TECLADO, 6));

        assertEquals(TipoDispositivo.TECLADO, pcb.getEventosIo().get(0).getDispositivo());
        assertEquals(TipoDispositivo.IMPRESORA, pcb.getEventosIo().get(1).getDispositivo());

        pcb.registrarAccesoMemoria();
        pcb.incrementarPageFaults();
        pcb.registrarAccesoMemoria();
        pcb.consumirTickCpu();

        assertEquals(0.5, pcb.getTasaFallosPagina(), 1e-6);
        assertEquals(10.0, pcb.getPorcentajeAvanceCpu(), 1e-6);
        assertEquals(9, pcb.getBurstRestante());
    }
}

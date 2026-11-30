package uni.edu.pe.hardware;

import org.junit.jupiter.api.Test;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoSegmento;

import static org.junit.jupiter.api.Assertions.*;

class MemoriaRamYMmuTest {

    @Test
    void debeCumplirEspecificacionesDeRamDeUnMegabyte() {
        assertEquals(1_048_576, MemoriaRAM.TAMANO_TOTAL_BYTES);
        assertEquals(4096, MemoriaRAM.TAMANO_MARCO_BYTES);
        assertEquals(256, MemoriaRAM.TOTAL_MARCOS);
        assertEquals(4, MemoriaRAM.MARCOS_RESERVADOS_KERNEL);
        assertEquals(4, MemoriaRAM.PRIMER_MARCO_USUARIO);
        assertEquals(0xFFFFF, MemoriaRAM.DIRECCION_FISICA_MAXIMA);

        MemoriaRAM ram = new MemoriaRAM();
        ram.escribirByte(0x00000, (byte) 0x5A);
        ram.escribirByte(0xFFFFF, (byte) 0x7F);

        assertEquals((byte) 0x5A, ram.leerByte(0x00000));
        assertEquals((byte) 0x7F, ram.leerByte(0xFFFFF));
        assertEquals(0, MemoriaRAM.calcularMarco(0x00000));
        assertEquals(255, MemoriaRAM.calcularMarco(0xFFFFF));
        assertEquals(4095, MemoriaRAM.calcularDesplazamiento(0xFFFFF));
        assertEquals("0x2A048", MemoriaRAM.formatearDireccionHex(0x2A048));

        assertThrows(IllegalArgumentException.class, () -> MemoriaRAM.validarDireccionFisica(0x100000));
    }

    @Test
    void debeLanzarPageFaultCuandoLaPaginaEstaAusenteYTraducirEnHit() throws Exception {
        PCB proceso = new PCB(3, "Servicio", 25, 2, 40, 20.0, 20.0);
        MMU mmu = new MMU();
        mmu.cargarContexto(proceso);

        // 5032 = página 1, desplazamiento 936
        PageFaultException fault = assertThrows(
                PageFaultException.class,
                () -> mmu.traducir(5032, 10)
        );
        assertEquals(1, fault.getPaginaVirtual());
        assertEquals(5032, fault.getDireccionVirtual());
        assertEquals(TipoSegmento.TEXT, fault.getTipoSegmento());

        // El Memory Manager simula la carga de la página 1 en el marco físico 42 en el tick 15
        proceso.getPageTableEntry(1).cargarEnMarco(42, 15);

        ResultadoTraduccionMMU resultado = mmu.traducir(5032, 18);
        assertTrue(resultado.hit());
        assertEquals(1, resultado.paginaVirtual());
        assertEquals(936, resultado.desplazamiento());
        assertEquals(42, resultado.marcoFisico());
        assertEquals((42 * 4096) + 936, resultado.direccionFisica());
        assertEquals(18L, proceso.getPageTableEntry(1).getTimestampUltimoAcceso());
        assertEquals(15L, proceso.getPageTableEntry(1).getTimestampLlegadaRam());
        assertTrue(proceso.getPageTableEntry(1).isReferenciado());
        assertFalse(proceso.getPageTableEntry(1).isModificado());
    }

    @Test
    void debeMarcarDirtyBitEnEscrituraYProtegerLimitesVirtuales() throws Exception {
        PCB proceso = new PCB(6, "App", 12, 3, 8, 50.0, 50.0);
        // 8 KB TEXT (2 págs), 4 KB DATA (1 pág -> id 2), 4 KB STACK_HEAP (1 pág -> id 3)
        int dirData = proceso.getInicioSegmentoBytes(TipoSegmento.DATA) + 128;
        proceso.getPageTableEntry(2).cargarEnMarco(10, 5);

        MMU mmu = new MMU();
        mmu.cargarContexto(proceso);

        ResultadoTraduccionMMU hitEscritura = mmu.traducir(dirData, 9, true);
        assertEquals(TipoSegmento.DATA, hitEscritura.tipoSegmento());
        assertEquals(10, hitEscritura.marcoFisico());
        assertEquals((10 * 4096) + 128, hitEscritura.direccionFisica());
        assertTrue(proceso.getPageTableEntry(2).isModificado());

        int fueraDeLimite = proceso.getTotalPaginas() * MemoriaRAM.TAMANO_MARCO_BYTES;
        assertThrows(ViolacionSegmentacionException.class, () -> mmu.traducir(fueraDeLimite, 9));

        mmu.limpiarPtbr();
        assertThrows(IllegalStateException.class, () -> mmu.traducir(0, 10));
    }
}

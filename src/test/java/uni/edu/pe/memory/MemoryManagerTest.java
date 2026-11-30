package uni.edu.pe.memory;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uni.edu.pe.hardware.MMU;
import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.hardware.ResultadoTraduccionMMU;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;

import static org.junit.jupiter.api.Assertions.*;

class MemoryManagerTest {

    private MemoriaRAM ram;
    private SwapManager swapManager;
    private MemoryManager memoryManager;

    @BeforeEach
    void setUp() {
        ram = new MemoriaRAM();
        swapManager = new SwapManager();
        memoryManager = new MemoryManager(ram, swapManager, AlgoritmoReemplazo.LRU);
    }

    private void instalarKernelPorDefecto() {
        PCB idle = new PCB(0, "Idle/System", 0, 0, 8, 0.0, 0.0, true);
        PCB init = new PCB(1, "Init/Core", 0, 0, 8, 0.0, 0.0, true);
        memoryManager.inicializarKernel(idle, init);
    }

    @Test
    void debeInstalarKernelEnMarcosCeroATresYNoPermitirDesalojo() {
        PCB idle = new PCB(0, "Idle/System", 0, 0, 8, 0.0, 0.0, true);
        PCB init = new PCB(1, "Init/Core", 0, 0, 8, 0.0, 0.0, true);

        memoryManager.inicializarKernel(idle, init);

        int[] bits = memoryManager.getBitmapBits();
        for (int i = 0; i < 4; i++) {
            assertEquals(1, bits[i]);
            assertEquals(EstadoMarco.KERNEL, memoryManager.getMarcoInfo(i).estado());
        }
        for (int i = 4; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            assertEquals(0, bits[i]);
            assertEquals(EstadoMarco.LIBRE, memoryManager.getMarcoInfo(i).estado());
        }

        assertEquals(2, idle.getCantidadMarcosEnRam());
        assertEquals(2, init.getCantidadMarcosEnRam());
        assertEquals(0, idle.getPageTableEntry(0).getMarcoId());
        assertEquals(1, idle.getPageTableEntry(1).getMarcoId());
        assertEquals(2, init.getPageTableEntry(0).getMarcoId());
        assertEquals(3, init.getPageTableEntry(1).getMarcoId());
        assertEquals(252, memoryManager.getMarcosLibresUsuario());

        assertThrows(IllegalArgumentException.class, () -> memoryManager.liberarMemoriaProceso(idle));
    }

    @Test
    void debeAdmitirProcesoPorDemandaConCeroMarcosEnRam() {
        instalarKernelPorDefecto();
        PCB proc = new PCB(2, "Compilador", 30, 2, 100, 20.0, 30.0); // 38 páginas

        memoryManager.admitirProcesoPorDemanda(proc, 5);

        assertEquals(EstadoProceso.LISTO, proc.getEstado());
        assertEquals(5, proc.getTiempoLlegada());
        assertEquals(0, proc.getCantidadMarcosEnRam());
        assertEquals(0, memoryManager.getMarcosOcupadosUsuario());
        assertEquals(252, memoryManager.getMarcosLibresUsuario());
        assertEquals(38, swapManager.getTotalPaginasEnSwap());
        assertEquals(38 * 4, swapManager.getEspacioUsadoKb());

        for (int p = 0; p < proc.getTotalPaginas(); p++) {
            assertTrue(swapManager.contienePagina(2, p));
            assertFalse(proc.getPageTableEntry(p).isPresente());
            assertNull(proc.getPageTableEntry(p).getMarcoId());
        }
    }

    @Test
    void debeAplicarReemplazoGlobalLruYFifoSobrePoolDeUsuario() throws Exception {
        instalarKernelPorDefecto();

        // P2: 1000 KB TEXT -> 250 páginas; P3: 40 KB TEXT -> 10 páginas (total 260 > 252)
        PCB p2 = new PCB(2, "Grande", 50, 2, 1000, 0.0, 0.0);
        PCB p3 = new PCB(3, "Nuevo", 30, 1, 40, 0.0, 0.0);
        memoryManager.admitirProcesoPorDemanda(p2, 0);
        memoryManager.admitirProcesoPorDemanda(p3, 0);

        // Llenar exactamente los 252 marcos de usuario (4..255)
        for (int pag = 0; pag < 250; pag++) {
            memoryManager.cargarPaginaInmediata(p2, pag, pag + 1L);
        }
        memoryManager.cargarPaginaInmediata(p3, 0, 251L);
        memoryManager.cargarPaginaInmediata(p3, 1, 252L);

        assertEquals(0, memoryManager.getMarcosLibresUsuario());
        assertEquals(252, memoryManager.getMarcosOcupadosUsuario());
        assertEquals(256, memoryManager.getTotalMarcosOcupados());
        assertEquals(4, p2.getPageTableEntry(0).getMarcoId());
        assertEquals(5, p2.getPageTableEntry(1).getMarcoId());

        // Simular Page Hit mediante MMU en página 0 de P2 (marco 4) en el tick 300
        MMU mmu = new MMU();
        mmu.cargarContexto(p2);
        ResultadoTraduccionMMU hit = mmu.traducir(0, 300L);
        assertEquals(4, hit.marcoFisico());

        // Con LRU, la página más antigua sin usar es P2[1] (tick 2), no P2[0] (tick 300)
        memoryManager.setAlgoritmoReemplazo(AlgoritmoReemplazo.LRU);
        ResultadoReemplazo resLru = memoryManager.cargarPaginaInmediata(p3, 2, 301L);

        assertTrue(resLru.huboReemplazo());
        assertEquals(2, resLru.pidVictima());
        assertEquals(1, resLru.paginaVictima());
        assertEquals(5, resLru.marcoAsignado());
        assertFalse(resLru.swapOutRealizado());
        assertFalse(p2.getPageTableEntry(1).isPresente());
        assertTrue(p2.getPageTableEntry(0).isPresente());
        assertEquals(5, p3.getPageTableEntry(2).getMarcoId());

        // Cambiamos a FIFO: la página que llegó primero a RAM fue P2[0] (llegada=1 en marco 4)
        memoryManager.setAlgoritmoReemplazo(AlgoritmoReemplazo.FIFO);
        ResultadoReemplazo resFifo = memoryManager.cargarPaginaInmediata(p3, 3, 302L);

        assertTrue(resFifo.huboReemplazo());
        assertEquals(2, resFifo.pidVictima());
        assertEquals(0, resFifo.paginaVictima());
        assertEquals(4, resFifo.marcoAsignado());
        assertFalse(p2.getPageTableEntry(0).isPresente());
        assertEquals(4, p3.getPageTableEntry(3).getMarcoId());

        // Los marcos 0..3 del Kernel nunca son alterados
        for (int k = 0; k < 4; k++) {
            assertEquals(EstadoMarco.KERNEL, memoryManager.getMarcoInfo(k).estado());
        }
    }

    @Test
    void debeHacerSwapOutCuandoVictimaTieneDirtyBitYLiberarRecursosAlTerminar() throws Exception {
        instalarKernelPorDefecto();
        memoryManager.setAlgoritmoReemplazo(AlgoritmoReemplazo.FIFO);

        // 252 páginas exactas en P2 para saturar RAM usuario
        PCB p2 = new PCB(2, "Editor", 40, 2, 1008, 0.0, 0.0);
        PCB p3 = new PCB(3, "Lector", 20, 2, 16, 0.0, 0.0);
        memoryManager.admitirProcesoPorDemanda(p2, 0);
        memoryManager.admitirProcesoPorDemanda(p3, 0);

        for (int pag = 0; pag < 252; pag++) {
            memoryManager.cargarPaginaInmediata(p2, pag, pag + 1L);
        }

        // Escribir a través de MMU en P2[0] (marco 4) para activar bit modificado y modificar byte físico
        MMU mmu = new MMU();
        mmu.cargarContexto(p2);
        ResultadoTraduccionMMU escritura = mmu.traducir(120, 400L, true);
        ram.escribirByte(escritura.direccionFisica(), (byte) 0xAB);
        assertTrue(p2.getPageTableEntry(0).isModificado());

        // Cargar P3[0] provoca reemplazo FIFO de P2[0] con Swap-out obligatorio
        ResultadoReemplazo reemplazo = memoryManager.cargarPaginaInmediata(p3, 0, 401L);
        assertTrue(reemplazo.huboReemplazo());
        assertTrue(reemplazo.swapOutRealizado());
        assertEquals(0, reemplazo.paginaVictima());
        assertEquals(4, reemplazo.marcoAsignado());
        assertEquals(1L, swapManager.getTotalSwapOuts());

        // Si P2 vuelve a solicitar página 0 en tick 402, recupera su byte 0xAB desde Swap
        ResultadoReemplazo recarga = memoryManager.cargarPaginaInmediata(p2, 0, 402L);
        assertTrue(p2.getPageTableEntry(0).isPresente());
        int dirFisicaRecargada = MemoriaRAM.direccionInicioMarco(recarga.marcoAsignado()) + 120;
        assertEquals((byte) 0xAB, ram.leerByte(dirFisicaRecargada));

        // Al finalizar P3, se liberan sus marcos en RAM y sus ranuras en Swap
        memoryManager.liberarMemoriaProceso(p3);
        assertFalse(swapManager.contienePagina(3, 0));
        assertTrue(memoryManager.getMarcosLibresUsuario() >= 1);
    }

    @Test
    void debeRespetarReservaEnDosFasesDuranteTransferenciaSwapIn() {
        instalarKernelPorDefecto();
        PCB p2 = new PCB(2, "P2", 15, 1, 8, 0.0, 0.0);
        PCB p3 = new PCB(3, "P3", 15, 1, 8, 0.0, 0.0);
        memoryManager.admitirProcesoPorDemanda(p2, 1);
        memoryManager.admitirProcesoPorDemanda(p3, 1);

        ResultadoReemplazo prep1 = memoryManager.prepararMarcoParaPageFault(p2, 0, 2L);
        assertEquals(4, prep1.marcoAsignado());
        assertEquals(EstadoMarco.RESERVADO_SWAP_IN, memoryManager.getMarcoInfo(4).estado());
        assertFalse(p2.getPageTableEntry(0).isPresente());
        assertEquals(1, memoryManager.getBitmapBits()[4]);

        ResultadoReemplazo prep2 = memoryManager.prepararMarcoParaPageFault(p3, 0, 3L);
        assertEquals(5, prep2.marcoAsignado());

        // Al disparar IO_COMPLETE en tick 7, se completa el Swap-in de P2[0] en marco 4
        memoryManager.completarSwapIn(p2, 0, prep1.marcoAsignado(), 7L);
        assertEquals(EstadoMarco.OCUPADO, memoryManager.getMarcoInfo(4).estado());
        assertTrue(p2.getPageTableEntry(0).isPresente());
        assertEquals(4, p2.getPageTableEntry(0).getMarcoId());
        assertEquals(7L, p2.getPageTableEntry(0).getTimestampLlegadaRam());
    }

    @Test
    void debeAplicarSegundaOportunidadUsandoBitRYOrdenFifo() throws Exception {
        instalarKernelPorDefecto();
        memoryManager.setAlgoritmoReemplazo(AlgoritmoReemplazo.SEGUNDA_OPORTUNIDAD);

        PCB p2 = new PCB(2, "P2", 50, 1, 1008, 0.0, 0.0); // 252 páginas
        PCB p3 = new PCB(3, "P3", 20, 1, 16, 0.0, 0.0);
        memoryManager.admitirProcesoPorDemanda(p2, 0);
        memoryManager.admitirProcesoPorDemanda(p3, 0);

        for (int pag = 0; pag < 252; pag++) {
            memoryManager.cargarPaginaInmediata(p2, pag, pag + 1L);
        }

        // Apagar todos los bit_R y luego referenciar mediante MMU solo P2[0] (marco 4, la más antigua)
        memoryManager.limpiarBitsReferenciaUsuario();
        MMU mmu = new MMU();
        mmu.cargarContexto(p2);
        mmu.traducir(0, 290L);
        assertTrue(p2.getPageTableEntry(0).isReferenciado());
        assertFalse(p2.getPageTableEntry(1).isReferenciado());

        // Fallo 1: P2[0] recibe segunda oportunidad (bit_R=0, llegada=300) y sale P2[1] (marco 5)
        ResultadoReemplazo res1 = memoryManager.cargarPaginaInmediata(p3, 0, 300L);
        assertTrue(res1.huboReemplazo());
        assertEquals(1, res1.paginaVictima());
        assertEquals(5, res1.marcoAsignado());
        assertTrue(p2.getPageTableEntry(0).isPresente());
        assertFalse(p2.getPageTableEntry(0).isReferenciado());
        assertEquals(300L, p2.getPageTableEntry(0).getTimestampLlegadaRam());

        // Si todas las páginas residentes tienen bit_R == 1, da la vuelta completa y expulsa la más antigua (P2[2] en marco 6)
        for (int i = 4; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            memoryManager.getMarcoInfo(i).pagina().setReferenciado(true);
        }
        ResultadoReemplazo res2 = memoryManager.cargarPaginaInmediata(p3, 1, 301L);
        assertTrue(res2.huboReemplazo());
        assertEquals(2, res2.paginaVictima());
        assertEquals(6, res2.marcoAsignado());
    }

    @Test
    void debeClasificarEnCuatroClasesNruDesalojarMenorClaseYLimpiarBitR() {
        instalarKernelPorDefecto();
        memoryManager.setAlgoritmoReemplazo(AlgoritmoReemplazo.NRU);

        PCB p2 = new PCB(2, "P2", 50, 1, 1008, 0.0, 0.0); // 252 páginas
        PCB p3 = new PCB(3, "P3", 20, 1, 16, 0.0, 0.0);
        memoryManager.admitirProcesoPorDemanda(p2, 0);
        memoryManager.admitirProcesoPorDemanda(p3, 0);

        // Todas nacen con R=1, M=0 (Clase 2)
        for (int pag = 0; pag < 252; pag++) {
            memoryManager.cargarPaginaInmediata(p2, pag, pag + 1L);
        }

        // Configurar explícitamente 1 candidato en Clase 0, 1 en Clase 1 y 1 en Clase 3
        p2.getPageTableEntry(10).setReferenciado(false); // Clase 0: R=0, M=0
        p2.getPageTableEntry(20).setReferenciado(false);
        p2.getPageTableEntry(20).setModificado(true);    // Clase 1: R=0, M=1
        p2.getPageTableEntry(30).setModificado(true);    // Clase 3: R=1, M=1

        // 1er reemplazo NRU: debe elegir Clase 0 (pág 10)
        ResultadoReemplazo r0 = memoryManager.cargarPaginaInmediata(p3, 0, 300L);
        assertEquals(10, r0.paginaVictima());
        assertFalse(r0.swapOutRealizado());

        // 2do reemplazo NRU: ya no queda Clase 0, debe elegir Clase 1 (pág 20) y hacer Swap-out
        ResultadoReemplazo r1 = memoryManager.cargarPaginaInmediata(p3, 1, 301L);
        assertEquals(20, r1.paginaVictima());
        assertTrue(r1.swapOutRealizado());

        // 3er reemplazo NRU: elige alguien de Clase 2 (R=1, M=0), nunca pág 30 (Clase 3)
        ResultadoReemplazo r2 = memoryManager.cargarPaginaInmediata(p3, 2, 302L);
        assertNotEquals(30, r2.paginaVictima());
        assertTrue(p2.getPageTableEntry(30).isPresente());

        // Limpieza periódica de bit_R pone R=0 en usuario pero deja intactos los marcos Kernel 0..3
        assertTrue(memoryManager.limpiarBitsReferenciaUsuario() > 0);
        for (int k = 0; k < 4; k++) {
            assertTrue(memoryManager.getMarcoInfo(k).pagina().isReferenciado());
        }
    }
}

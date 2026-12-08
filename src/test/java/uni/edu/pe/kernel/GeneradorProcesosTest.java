package uni.edu.pe.kernel;

import org.junit.jupiter.api.Test;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.EventoIO;
import uni.edu.pe.model.PCB;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GeneradorProcesosTest {

    @Test
    void debeCrearProcesosKernelConCuatroMarcosTotales() {
        GeneradorProcesos generador = new GeneradorProcesos(new Random(42L));
        List<PCB> kernel = generador.crearProcesosKernel();

        assertEquals(2, kernel.size());
        assertEquals(0, kernel.get(0).getPid());
        assertEquals(1, kernel.get(1).getPid());
        assertTrue(kernel.get(0).isProcesoSistema());
        assertTrue(kernel.get(1).isProcesoSistema());
        assertEquals(4, kernel.get(0).getTotalPaginas() + kernel.get(1).getTotalPaginas());
    }

    @Test
    void debeGenerarLoteDe20ProcesosDentroDeTodosLosRangosEspecificados() {
        GeneradorProcesos generador = new GeneradorProcesos(new Random(12345L));
        List<PCB> lote = generador.generarLote20();

        assertEquals(20, lote.size());
        assertEquals(2, lote.get(0).getPid());
        assertEquals(21, lote.get(19).getPid());
        assertEquals(22, generador.getSiguientePidUsuario());

        for (PCB pcb : lote) {
            assertEquals(EstadoProceso.NUEVO, pcb.getEstado());
            assertFalse(pcb.isProcesoSistema());
            assertTrue(pcb.getBurstTotal() >= GeneradorProcesos.BURST_MIN
                    && pcb.getBurstTotal() <= GeneradorProcesos.BURST_MAX);
            assertTrue(pcb.getTamTextKb() >= GeneradorProcesos.TAM_EJEC_MIN_KB
                    && pcb.getTamTextKb() <= GeneradorProcesos.TAM_EJEC_MAX_KB);
            assertTrue(pcb.getPrioridad() >= GeneradorProcesos.PRIORIDAD_MIN
                    && pcb.getPrioridad() <= GeneradorProcesos.PRIORIDAD_MAX);

            List<EventoIO> eventos = pcb.getEventosIo();
            assertTrue(eventos.size() >= GeneradorProcesos.EVENTOS_IO_MIN
                    && eventos.size() <= GeneradorProcesos.EVENTOS_IO_MAX);

            int maxTick = Math.max(1, pcb.getBurstTotal() - 1);
            for (EventoIO ev : eventos) {
                assertTrue(ev.getDispositivo().esPerifericoUsuario());
                assertTrue(ev.getDuracionIo() >= GeneradorProcesos.DURACION_IO_MIN
                        && ev.getDuracionIo() <= GeneradorProcesos.DURACION_IO_MAX);
                assertTrue(ev.getTickDisparo() >= 1 && ev.getTickDisparo() <= maxTick);
            }
        }
    }

    @Test
    void debeCrearProcesoManualYReiniciarContadorPid() {
        GeneradorProcesos generador = new GeneradorProcesos(new Random(99L));
        PCB manual = generador.crearProcesoManual("MiApp", 80, 25, 1);

        assertEquals(2, manual.getPid());
        assertEquals("MiApp", manual.getNombre());
        assertEquals(80, manual.getTamTextKb());
        assertEquals(25, manual.getBurstTotal());
        assertEquals(1, manual.getPrioridad());
        assertEquals(5, GeneradorProcesos.EVENTOS_IO_MIN);
        assertEquals(10, GeneradorProcesos.EVENTOS_IO_MAX);
        assertTrue(manual.getEventosIo().size() >= GeneradorProcesos.EVENTOS_IO_MIN
                && manual.getEventosIo().size() <= GeneradorProcesos.EVENTOS_IO_MAX);

        generador.reiniciarContadorPid();
        assertEquals(2, generador.getSiguientePidUsuario());
    }
}

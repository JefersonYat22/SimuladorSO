package uni.edu.pe.scheduler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import uni.edu.pe.hardware.CPU;
import uni.edu.pe.hardware.MMU;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;

import static org.junit.jupiter.api.Assertions.*;

class CPUSchedulerYDispatcherTest {

    private CPU cpu;
    private MMU mmu;
    private CPUScheduler scheduler;
    private Dispatcher dispatcher;

    @BeforeEach
    void setUp() {
        cpu = new CPU();
        mmu = new MMU();
        scheduler = new CPUScheduler();
        dispatcher = new Dispatcher(cpu, mmu);
    }

    private PCB crearProcesoListo(int pid, int burst, int prioridad) {
        PCB pcb = new PCB(pid, "P" + pid, burst, prioridad, 20, 20.0, 20.0);
        pcb.transicionarA(EstadoProceso.LISTO);
        return pcb;
    }

    @Test
    void debePlanificarPorFcfsYRoundRobinConQuantumTimer() {
        PCB p2 = crearProcesoListo(2, 12, 3);
        PCB p3 = crearProcesoListo(3, 8, 1);

        scheduler.setAlgoritmo(AlgoritmoPlanificacion.ROUND_ROBIN);
        scheduler.setQuantum(3);
        scheduler.encolarListo(p2);
        scheduler.encolarListo(p3);

        PCB primero = dispatcher.despacharSiguienteSiCpuLibre(scheduler, 10);
        assertEquals(p2, primero);
        assertEquals(EstadoProceso.EJECUTANDO, p2.getEstado());
        assertEquals(10, p2.getTiempoInicio());
        assertEquals(p2.getTablaPaginas(), mmu.getPtbr());
        assertEquals(3, cpu.getQuantumRestante());

        // Avanzar PC en CPU y agotar los 3 ticks de quantum
        cpu.actualizarPcVirtual(0x000C);
        assertFalse(cpu.decrementarQuantum()); // queda 2
        assertFalse(cpu.decrementarQuantum()); // queda 1
        assertTrue(cpu.decrementarQuantum());  // llega a 0

        dispatcher.desalojarAColaListos(scheduler);
        assertEquals(EstadoProceso.LISTO, p2.getEstado());
        assertEquals(0x000C, p2.getPcVirtual());
        assertNull(mmu.getPtbr());

        // Ahora debe entrar P3 al frente de la cola
        PCB segundo = dispatcher.despacharSiguienteSiCpuLibre(scheduler, 13);
        assertEquals(p3, segundo);
        assertEquals(EstadoProceso.EJECUTANDO, p3.getEstado());
        assertEquals(2L, dispatcher.getTotalCambiosContexto());
    }

    @Test
    void debeDistinguirSjfNoApropiativoDeSrtfApropiativo() {
        PCB largo = crearProcesoListo(2, 20, 3);
        PCB corto = crearProcesoListo(3, 5, 3);

        scheduler.setAlgoritmo(AlgoritmoPlanificacion.SJF);
        scheduler.encolarListo(largo);
        dispatcher.despacharSiguienteSiCpuLibre(scheduler, 0);

        scheduler.encolarListo(corto);
        assertFalse(scheduler.debeDesalojar(cpu.getProcesoActivo()));
        assertNull(dispatcher.evaluarApropiacion(scheduler, 2));
        assertEquals(largo, cpu.getProcesoActivo());

        // Al cambiar a SRTF, el proceso corto en LISTO desaloja al largo en CPU
        scheduler.setAlgoritmo(AlgoritmoPlanificacion.SRTF);
        assertTrue(scheduler.debeDesalojar(cpu.getProcesoActivo()));
        PCB nuevoEnCpu = dispatcher.evaluarApropiacion(scheduler, 2);

        assertEquals(corto, nuevoEnCpu);
        assertEquals(EstadoProceso.EJECUTANDO, corto.getEstado());
        assertEquals(EstadoProceso.LISTO, largo.getEstado());
        assertEquals(corto.getTablaPaginas(), mmu.getPtbr());
    }

    @Test
    void debeDistinguirPrioridadesNoApropiativaYApropiativa() {
        PCB baja = crearProcesoListo(2, 15, 5);
        PCB media = crearProcesoListo(3, 15, 3);
        PCB alta = crearProcesoListo(4, 15, 1);

        scheduler.setAlgoritmo(AlgoritmoPlanificacion.PRIORIDAD_NO_APROPIATIVA);
        scheduler.encolarListo(baja);
        dispatcher.despacharSiguienteSiCpuLibre(scheduler, 0);

        scheduler.encolarListo(media);
        scheduler.encolarListo(alta);
        assertNull(dispatcher.evaluarApropiacion(scheduler, 1));
        assertEquals(baja, cpu.getProcesoActivo());

        scheduler.setAlgoritmo(AlgoritmoPlanificacion.PRIORIDAD_APROPIATIVA);
        PCB desalojador = dispatcher.evaluarApropiacion(scheduler, 1);
        assertEquals(alta, desalojador);
        assertEquals(EstadoProceso.LISTO, baja.getEstado());

        // Finalizar el proceso en CPU con aborto y luego despachar el siguiente (media antes que baja)
        dispatcher.finalizarProcesoActivo(6, true, "Abort (0.5%): Fallo de segmentación simulado");
        assertEquals(EstadoProceso.TERMINADO, alta.getEstado());
        assertTrue(alta.isAbortadoPorError());
        assertEquals(6, alta.getTiempoFinal());

        PCB siguiente = dispatcher.despacharSiguienteSiCpuLibre(scheduler, 6);
        assertEquals(media, siguiente);
    }

    @Test
    void debeSincronizarBloqueoYRegistrarTiemposDeEspera() {
        PCB p2 = crearProcesoListo(2, 10, 2);
        PCB p3 = crearProcesoListo(3, 10, 2);

        scheduler.setAlgoritmo(AlgoritmoPlanificacion.FCFS);
        scheduler.encolarListo(p2);
        scheduler.encolarListo(p3);

        dispatcher.despacharSiguienteSiCpuLibre(scheduler, 0);
        scheduler.registrarTickEspera();
        scheduler.registrarTickEspera();

        assertEquals(0, p2.getTiempoEspera());
        assertEquals(2, p3.getTiempoEspera());

        dispatcher.bloquearProcesoActivo();
        assertEquals(EstadoProceso.BLOQUEADO, p2.getEstado());
        assertTrue(cpu.estaLibre());
        assertNull(mmu.getPtbr());
    }
}

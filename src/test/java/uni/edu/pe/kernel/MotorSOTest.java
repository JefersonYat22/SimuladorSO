package uni.edu.pe.kernel;

import org.junit.jupiter.api.Test;
import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.memory.AlgoritmoReemplazo;
import uni.edu.pe.memory.EstadoMarco;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.EventoIO;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;
import uni.edu.pe.model.TipoSegmento;
import uni.edu.pe.scheduler.AlgoritmoPlanificacion;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MotorSOTest {

    @Test
    void debeCumplirChecklistKernelPureDemandPageFaultEnPaginaCeroYNoconfiscarCpu() {
        MotorSO motor = new MotorSO(new Random(42L));
        motor.setProbabilidadAborto(0.0);
        motor.setDuracionDiscoSwap(5);
        motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.FCFS);

        // Checklist 1: Marcos 0..3 reservados Kernel desde el inicio
        for (int i = 0; i < 4; i++) {
            assertEquals(EstadoMarco.KERNEL, motor.getMemoryManager().getMarcoInfo(i).estado());
        }
        assertEquals(252, motor.getMemoryManager().getMarcosLibresUsuario());

        PCB p2 = new PCB(2, "Primero", 3, 2, 16, 20.0, 20.0);
        PCB p3 = new PCB(3, "Segundo", 3, 2, 16, 20.0, 20.0);
        motor.agregarProcesosANuevo(List.of(p2, p3));

        // Checklist 2: Admisión NUEVO -> LISTO con 0 marcos en RAM
        motor.admitirProcesosNuevos();
        assertEquals(EstadoProceso.LISTO, p2.getEstado());
        assertEquals(EstadoProceso.LISTO, p3.getEstado());
        assertEquals(0, p2.getCantidadMarcosEnRam());
        assertEquals(0, p3.getCantidadMarcosEnRam());
        assertEquals(0, motor.getMemoryManager().getMarcosOcupadosUsuario());

        // Checklist 3: Primer tick en CPU genera Page Fault inmediato en pág 0 -> Disco_Swap
        motor.tick();
        assertEquals(EstadoProceso.BLOQUEADO, p2.getEstado());
        assertEquals(1, p2.getPageFaults());
        assertEquals(1, motor.getIoManager().getColaSnapshot(TipoDispositivo.DISCO_SWAP).size());
        assertEquals(0, motor.getIoManager().getColaSnapshot(TipoDispositivo.DISCO_SWAP).get(0).getPaginaSolicitada());

        // Checklist 4: En el tick siguiente la CPU no se congela y despacha a P3
        motor.tick();
        assertEquals(EstadoProceso.BLOQUEADO, p3.getEstado());
        assertEquals(1, p3.getPageFaults());
        assertEquals(2, motor.getIoManager().getColaSnapshot(TipoDispositivo.DISCO_SWAP).size());

        // Ejecutar hasta terminar ambos
        long ticks = motor.ejecutarHastaTerminar(200);
        assertTrue(ticks > 0 && ticks < 200);
        assertEquals(EstadoProceso.TERMINADO, p2.getEstado());
        assertEquals(EstadoProceso.TERMINADO, p3.getEstado());
        assertEquals(0, motor.getMemoryManager().getMarcosOcupadosUsuario());
        assertEquals(0, motor.getSwapManager().getTotalPaginasEnSwap());
    }

    @Test
    void debeEjecutarReemplazoGlobalCuandoLaRamAlcanzaLos256Marcos() {
        MotorSO motor = new MotorSO(new Random(77L));
        motor.setProbabilidadAborto(0.0);
        motor.setProbabilidadLocalidadSecuencial(0.0); // Fuerza saltos para tocar muchas páginas rápido
        motor.setDuracionDiscoSwap(2);
        motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.ROUND_ROBIN);
        motor.setQuantum(4);
        motor.setAlgoritmoReemplazo(AlgoritmoReemplazo.LRU);

        // 4 procesos de ~320 KB c/u (~128 págs c/u = ~512 páginas > 252 marcos libres de usuario)
        PCB a = new PCB(2, "BigA", 140, 2, 320, 20.0, 20.0);
        PCB b = new PCB(3, "BigB", 140, 2, 320, 20.0, 20.0);
        PCB c = new PCB(4, "BigC", 140, 2, 320, 20.0, 20.0);
        PCB d = new PCB(5, "BigD", 140, 2, 320, 20.0, 20.0);
        motor.agregarProcesosANuevo(List.of(a, b, c, d));

        motor.ejecutarHastaTerminar(10000);

        assertFalse(motor.hayTrabajoPendiente());
        assertTrue(motor.getMemoryManager().getTotalReemplazos() > 0,
                "Debió superar los 252 marcos de usuario y activar reemplazo global");
        for (int i = 0; i < 4; i++) {
            assertEquals(EstadoMarco.KERNEL, motor.getMemoryManager().getMarcoInfo(i).estado());
        }
        assertEquals(0, motor.getMemoryManager().getMarcosOcupadosUsuario());
    }

    @Test
    void debeAtenderInterrupcionesDeLosCincoPerifericosYApropiarEnSrtf() {
        assertEquals(5, TipoDispositivo.dispositivosUsuario().size());
        assertEquals(6, TipoDispositivo.values().length);

        MotorSO motor = new MotorSO(new Random(11L));
        motor.setProbabilidadAborto(0.0);
        motor.setDuracionDiscoSwap(1);
        motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.SRTF);

        PCB procIo = new PCB(2, "ConPerifericos", 6, 3, 12, 20.0, 20.0);
        procIo.agregarEventoIo(new EventoIO(1, TipoDispositivo.TECLADO, 5));
        procIo.agregarEventoIo(new EventoIO(2, TipoDispositivo.PANTALLA, 5));
        procIo.agregarEventoIo(new EventoIO(3, TipoDispositivo.DISCO_ARCHIVOS, 5));
        procIo.agregarEventoIo(new EventoIO(4, TipoDispositivo.IMPRESORA, 5));
        procIo.agregarEventoIo(new EventoIO(5, TipoDispositivo.PUERTO_RED, 5));

        PCB largo = new PCB(3, "Fondo", 30, 3, 12, 20.0, 20.0);

        motor.agregarProcesosANuevo(List.of(procIo, largo));
        motor.ejecutarHastaTerminar(500);

        assertEquals(EstadoProceso.TERMINADO, procIo.getEstado());
        assertEquals(EstadoProceso.TERMINADO, largo.getEstado());
        assertTrue(procIo.getEventosIo().stream().allMatch(EventoIO::isEjecutado));
    }

    @Test
    void debeSimularLoteCompletoDe20ProcesosConAbortsYCalcularMetricas() {
        MotorSO motor = new MotorSO(new Random(2026L));
        motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.ROUND_ROBIN);
        motor.setQuantum(5);
        motor.setAlgoritmoReemplazo(AlgoritmoReemplazo.FIFO);
        motor.setDuracionDiscoSwap(5);

        List<PCB> bandeja = motor.generarLote20EnBandeja();
        assertEquals(20, bandeja.size());
        assertEquals(20, motor.iniciarEjecucionBandeja());

        motor.ejecutarHastaTerminar(50000);

        assertFalse(motor.hayTrabajoPendiente());
        MetricasSistema metricas = motor.calcularMetricas();
        assertEquals(20, metricas.totalProcesosUsuario());
        assertEquals(20, metricas.procesosTerminados());
        assertEquals(0, metricas.marcosOcupadosUsuario());
        assertEquals(252, metricas.marcosLibresUsuario());
        assertTrue(metricas.tiempoEsperaMedio() >= 0.0);
        assertTrue(metricas.tiempoRetornoMedio() > 0.0);
        assertTrue(metricas.totalPageFaults() >= 20);
        assertTrue(metricas.tasaFallosPaginaGlobal() > 0.0 && metricas.tasaFallosPaginaGlobal() <= 1.0);
        assertFalse(motor.getConsolaEventosSnapshot().isEmpty());

        // Probar reinicio limpio completo del simulador
        motor.reiniciarTodo();
        assertEquals(0L, motor.getTickActual());
        assertTrue(motor.getTodosLosProcesosUsuarioSnapshot().isEmpty());
        assertEquals(MemoriaRAM.MARCOS_RESERVADOS_KERNEL, motor.getMemoryManager().getTotalMarcosOcupados());
        assertEquals(252, motor.getMemoryManager().getMarcosLibresUsuario());
    }

    @Test
    void debeCrearProcesoManualParametrizadoYEjecutarlo() {
        MotorSO motor = new MotorSO(new Random(99L));
        motor.setProbabilidadAborto(0.0);

        PCB manual = motor.crearProcesoManualEnBandeja("ManualGUI", 40, 10, 1, 25.0, 25.0, false);
        assertEquals(1, motor.getBandejaCreadosSnapshot().size());
        assertEquals(10, manual.getNumPaginasText());
        assertEquals(3, manual.getNumPaginasData());
        assertEquals(3, manual.getNumPaginasStackHeap());
        assertTrue(manual.getEventosIo().isEmpty());

        assertEquals(1, motor.iniciarEjecucionBandeja());
        motor.ejecutarHastaTerminar(200);
        assertEquals(EstadoProceso.TERMINADO, manual.getEstado());
        assertEquals(10, manual.getTicksEjecutados());
    }

    @Test
    void debeAvanzarPcInstruccionPorInstruccionYReintentarAccesoDataTrasPageFault() {
        // Random controlado para que tras 80/20 dispare acceso a DATA cuando se desactive localidad secuencial
        Random randomControlado = new Random(1L) {
            @Override
            public double nextDouble() {
                return 0.60; // En subRol (0.50 <= 0.60 < 0.75) selecciona DATA cuando probLocalidad == 0.0
            }

            @Override
            public boolean nextBoolean() {
                return true; // Fuerza operación de escritura al acceder a DATA
            }
        };
        MotorSO motor = new MotorSO(randomControlado);
        motor.setProbabilidadAborto(0.0);
        motor.setDuracionDiscoSwap(2);
        motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.FCFS);

        // 8 KB TEXT (págs 0..1), 4 KB DATA (pág 2)
        PCB p = new PCB(2, "SecuencialYData", 5, 1, 8, 50.0, 0.0);
        motor.agregarProcesoANuevo(p);
        motor.setProbabilidadLocalidadSecuencial(1.0);

        // Tick 1: admite + Page Fault pág 0 (0x0000)
        motor.tick();
        assertEquals(EstadoProceso.BLOQUEADO, p.getEstado());
        assertEquals(0x0000, p.getPcVirtual());

        // Ticks 2-3: Disco_Swap completa en tick 3 -> Hit en 0x0000 -> PC avanza a 0x0004, burst=4
        motor.tick();
        motor.tick();
        assertEquals(EstadoProceso.EJECUTANDO, p.getEstado());
        assertEquals(0x0000, motor.getCpu().getUltimaTraduccion().direccionVirtual());
        assertEquals(0x0004, p.getPcVirtual());
        assertEquals(4, p.getBurstRestante());

        // Tick 4: Secuencial lee exactamente 0x0004 (sin saltarse esa instrucción) -> PC avanza a 0x0008, burst=3
        motor.tick();
        assertEquals(0x0004, motor.getCpu().getUltimaTraduccion().direccionVirtual());
        assertEquals(0x0008, p.getPcVirtual());
        assertEquals(3, p.getBurstRestante());

        // Tick 5: Forzamos rama 20% -> subRol=0.60 -> accede DATA (pág 2, ausente) -> Page Fault en DATA!
        motor.setProbabilidadLocalidadSecuencial(0.0);
        motor.tick();
        assertEquals(EstadoProceso.BLOQUEADO, p.getEstado());
        assertEquals(TipoSegmento.DATA, motor.getCpu().getUltimoPageFault().getTipoSegmento());
        assertEquals(2, motor.getCpu().getUltimoPageFault().getPaginaVirtual());
        assertEquals(3, p.getBurstRestante()); // No descontó burst durante el Page Fault

        // Ticks 6-7: Disco_Swap carga pág 2 (DATA); en tick 7 vuelve a CPU, reintenta DATA -> Hit!, PC sigue a 0x000C
        motor.setProbabilidadLocalidadSecuencial(1.0);
        motor.tick();
        motor.tick();
        assertEquals(EstadoProceso.EJECUTANDO, p.getEstado());
        assertEquals(TipoSegmento.DATA, motor.getCpu().getUltimaTraduccion().tipoSegmento());
        assertEquals(2, motor.getCpu().getUltimaTraduccion().paginaVirtual());
        assertEquals(0x000C, p.getPcVirtual());
        assertEquals(2, p.getBurstRestante());

        // Terminar los 2 ticks restantes en TEXT (0x000C y 0x0010)
        motor.ejecutarHastaTerminar(20);
        assertEquals(EstadoProceso.TERMINADO, p.getEstado());
        assertEquals(0, p.getBurstRestante());
        assertTrue(motor.getConsolaEventosSnapshot().stream()
                .anyMatch(l -> l.contains("Page Hit PID 2 [LECTURA]") && l.contains("TEXT)")));
        assertTrue(motor.getConsolaEventosSnapshot().stream()
                .anyMatch(l -> l.contains("PAGE FAULT PID 2 [ESCRITURA] pág 2 (DATA)")));
        assertTrue(motor.getConsolaEventosSnapshot().stream()
                .anyMatch(l -> l.contains("Page Hit PID 2 [ESCRITURA -> M=1]") && l.contains("DATA)")));
    }

    @Test
    void debePermitirTerminarAlAlcanzarLaUltimaInstruccionDeText() {
        MotorSO motor = new MotorSO(new Random(5L));
        motor.setProbabilidadAborto(0.0);
        motor.setProbabilidadLocalidadSecuencial(1.0);
        motor.setDuracionDiscoSwap(1);

        // 1 KB TEXT = 1024 bytes = 256 instrucciones de 4 bytes (0x0000 .. 0x03FC), burst mayor (500)
        PCB p = new PCB(2, "TextCorto", 500, 1, 1, 0.0, 0.0);
        motor.agregarProcesoANuevo(p);
        motor.ejecutarHastaTerminar(500);

        assertEquals(EstadoProceso.TERMINADO, p.getEstado());
        assertEquals(256, p.getTicksEjecutados());
        assertEquals(244, p.getBurstRestante());
        assertTrue(p.getMotivoTerminacion().contains("TEXT"));
        assertFalse(p.isAbortadoPorError());
    }

    @Test
    void debeEjecutarSimulacionCompletaConSegundaOportunidadYNruPeriodico() {
        assertEquals(4, AlgoritmoReemplazo.values().length);
        assertEquals(6, AlgoritmoPlanificacion.values().length);

        for (AlgoritmoReemplazo politica : List.of(
                AlgoritmoReemplazo.SEGUNDA_OPORTUNIDAD,
                AlgoritmoReemplazo.NRU)) {
            MotorSO motor = new MotorSO(new Random(314L));
            motor.setProbabilidadAborto(0.0);
            motor.setProbabilidadLocalidadSecuencial(0.0);
            motor.setDuracionDiscoSwap(2);
            motor.setIntervaloLimpiezaNruTicks(5);
            motor.setAlgoritmoPlanificacion(AlgoritmoPlanificacion.ROUND_ROBIN);
            motor.setQuantum(4);
            motor.setAlgoritmoReemplazo(politica);

            PCB a = new PCB(2, "A", 140, 1, 320, 20.0, 20.0);
            PCB b = new PCB(3, "B", 140, 2, 320, 20.0, 20.0);
            PCB c = new PCB(4, "C", 140, 3, 320, 20.0, 20.0);
            PCB d = new PCB(5, "D", 140, 4, 320, 20.0, 20.0);
            motor.agregarProcesosANuevo(List.of(a, b, c, d));

            motor.ejecutarHastaTerminar(10000);

            assertFalse(motor.hayTrabajoPendiente(), "Falló terminar con política " + politica);
            assertTrue(motor.getMemoryManager().getTotalReemplazos() > 0,
                    "Debió ejecutar reemplazos globales en " + politica);
            assertEquals(0, motor.getMemoryManager().getMarcosOcupadosUsuario());
            if (politica == AlgoritmoReemplazo.NRU) {
                assertTrue(motor.getConsolaEventosSnapshot().stream()
                        .anyMatch(l -> l.contains("Reloj NRU")));
            }
        }
    }
}

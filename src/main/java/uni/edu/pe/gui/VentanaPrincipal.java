package uni.edu.pe.gui;

import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.memory.AlgoritmoReemplazo;
import uni.edu.pe.scheduler.AlgoritmoPlanificacion;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.Objects;

/**
 * Ventana principal del Simulador de Sistema Operativo con Memoria Virtual, MMU e Interrupciones.
 * Integra los 5 paneles especificados en la Sección 7 y ejecuta el bucle por ticks en el EDT.
 */
public final class VentanaPrincipal extends JFrame {

    private final MotorSO motor;
    private final PanelControlEstados panelControl;
    private final PanelMatrizRAM panelMatrizRam;
    private final PanelCpuYMmu panelCpuYMmu;
    private final PanelDispositivosIO panelDispositivos;
    private final PanelTablaProcesos panelTablaProcesos;
    private final Timer timerSimulacion;

    public VentanaPrincipal(MotorSO motor) {
        super("Simulador SO - Memoria Virtual, MMU y Gestión de Interrupciones");
        this.motor = Objects.requireNonNull(motor, "motor no puede ser null");

        this.panelControl = new PanelControlEstados();
        this.panelMatrizRam = new PanelMatrizRAM();
        this.panelCpuYMmu = new PanelCpuYMmu();
        this.panelDispositivos = new PanelDispositivosIO();
        this.panelTablaProcesos = new PanelTablaProcesos();

        int delayInicial = ((PanelControlEstados.OpcionVelocidad) panelControl.getCmbVelocidad()
                .getSelectedItem()).getDelayMs();
        this.timerSimulacion = new Timer(delayInicial, e -> ejecutarPasoSimulacion(true));

        construirLayout();
        registrarEventos();
        refrescarVistas();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1220, 780));
        setSize(1420, 880);
        setLocationRelativeTo(null);
    }

    private void construirLayout() {
        JPanel columnaIzquierda = new JPanel(new BorderLayout(8, 8));
        columnaIzquierda.add(panelControl, BorderLayout.NORTH);
        columnaIzquierda.add(panelCpuYMmu, BorderLayout.CENTER);
        columnaIzquierda.setPreferredSize(new Dimension(450, 820));

        JSplitPane splitInferiorDerecho = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                panelDispositivos,
                panelTablaProcesos
        );
        splitInferiorDerecho.setResizeWeight(0.36);

        JSplitPane splitDerecho = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT,
                panelMatrizRam,
                splitInferiorDerecho
        );
        splitDerecho.setResizeWeight(0.50);

        JSplitPane splitPrincipal = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                columnaIzquierda,
                splitDerecho
        );
        splitPrincipal.setResizeWeight(0.32);

        setLayout(new BorderLayout());
        add(splitPrincipal, BorderLayout.CENTER);
    }

    private void registrarEventos() {
        panelControl.getBtnGenerar20().addActionListener(e -> {
            motor.generarLote20EnBandeja();
            refrescarVistas();
        });

        panelControl.getBtnCrearManual().addActionListener(e -> abrirDialogoCrearProceso());

        panelControl.getBtnEncolarNuevo().addActionListener(e -> {
            motor.iniciarEjecucionBandeja();
            refrescarVistas();
        });

        panelControl.getBtnIniciarPausar().addActionListener(e -> alternarEjecucion());

        panelControl.getBtnPasoAPaso().addActionListener(e -> {
            if (timerSimulacion.isRunning()) {
                pausarSimulacion();
            }
            if (!motor.hayTrabajoPendiente() && !motor.getBandejaCreadosSnapshot().isEmpty()) {
                motor.iniciarEjecucionBandeja();
            }
            ejecutarPasoSimulacion(false);
        });

        panelControl.getBtnReiniciar().addActionListener(e -> {
            pausarSimulacion();
            motor.reiniciarTodo();
            refrescarVistas();
        });

        panelControl.getCmbAlgoritmoCpu().addActionListener(e -> {
            AlgoritmoPlanificacion seleccionado =
                    (AlgoritmoPlanificacion) panelControl.getCmbAlgoritmoCpu().getSelectedItem();
            if (seleccionado != null) {
                motor.setAlgoritmoPlanificacion(seleccionado);
                refrescarVistas();
            }
        });

        panelControl.getCmbReemplazo().addActionListener(e -> {
            AlgoritmoReemplazo seleccionado =
                    (AlgoritmoReemplazo) panelControl.getCmbReemplazo().getSelectedItem();
            if (seleccionado != null) {
                motor.setAlgoritmoReemplazo(seleccionado);
                refrescarVistas();
            }
        });

        panelControl.getSpnQuantum().addChangeListener(e -> {
            int quantum = ((Number) panelControl.getSpnQuantum().getValue()).intValue();
            motor.setQuantum(quantum);
            refrescarVistas();
        });

        panelControl.getSpnDuracionSwap().addChangeListener(e -> {
            int duracion = ((Number) panelControl.getSpnDuracionSwap().getValue()).intValue();
            motor.setDuracionDiscoSwap(duracion);
            refrescarVistas();
        });

        panelControl.getCmbVelocidad().addActionListener(e -> {
            PanelControlEstados.OpcionVelocidad vel =
                    (PanelControlEstados.OpcionVelocidad) panelControl.getCmbVelocidad().getSelectedItem();
            if (vel != null) {
                timerSimulacion.setDelay(vel.getDelayMs());
            }
        });
    }

    private void abrirDialogoCrearProceso() {
        DialogoCrearProceso dialogo = new DialogoCrearProceso(
                this,
                motor.getGeneradorProcesos().getSiguientePidUsuario()
        );
        DialogoCrearProceso.DatosProcesoManual datos = dialogo.mostrarYLeer();
        if (datos != null) {
            motor.crearProcesoManualEnBandeja(
                    datos.nombre(),
                    datos.tamanoEjecutableKb(),
                    datos.burstTotal(),
                    datos.prioridad(),
                    datos.pctData(),
                    datos.pctStackHeap(),
                    datos.generarEventosIo()
            );
            refrescarVistas();
        }
    }

    private void alternarEjecucion() {
        if (timerSimulacion.isRunning()) {
            pausarSimulacion();
            return;
        }
        if (!motor.getBandejaCreadosSnapshot().isEmpty()) {
            motor.iniciarEjecucionBandeja();
        }
        if (!motor.hayTrabajoPendiente()) {
            JOptionPane.showMessageDialog(
                    this,
                    "No hay procesos pendientes por ejecutar. Usa «Generar 20» o «Crear Manual».",
                    "Sin procesos en cola",
                    JOptionPane.INFORMATION_MESSAGE
            );
            refrescarVistas();
            return;
        }
        timerSimulacion.start();
        refrescarVistas();
    }

    private void pausarSimulacion() {
        if (timerSimulacion.isRunning()) {
            timerSimulacion.stop();
        }
        refrescarVistas();
    }

    private void ejecutarPasoSimulacion(boolean desdeTimer) {
        if (!motor.getBandejaCreadosSnapshot().isEmpty()) {
            motor.iniciarEjecucionBandeja();
        }
        if (!motor.hayTrabajoPendiente()) {
            if (desdeTimer) {
                pausarSimulacion();
            } else {
                refrescarVistas();
            }
            return;
        }

        motor.tick();
        if (desdeTimer && !motor.hayTrabajoPendiente()) {
            timerSimulacion.stop();
        }
        refrescarVistas();
    }

    public void refrescarVistas() {
        panelControl.actualizar(motor, timerSimulacion.isRunning());
        panelMatrizRam.actualizar(motor.getMemoryManager());
        panelCpuYMmu.actualizar(motor);
        panelDispositivos.actualizar(motor);
        panelTablaProcesos.actualizar(motor);
    }
}

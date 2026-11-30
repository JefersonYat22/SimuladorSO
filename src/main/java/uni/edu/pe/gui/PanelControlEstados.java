package uni.edu.pe.gui;

import uni.edu.pe.kernel.MetricasSistema;
import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.memory.AlgoritmoReemplazo;
import uni.edu.pe.scheduler.AlgoritmoPlanificacion;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;

/**
 * Panel 1: Control de creación de procesos, ejecución de simulación, selección de algoritmos
 * (CPU / Reemplazo Global / Quantum / Velocidad / Swap) y contador de los 5 estados.
 */
public final class PanelControlEstados extends JPanel {

    public enum OpcionVelocidad {
        X0_5("x0.5 (600 ms)", 600),
        X1("x1 (300 ms)", 300),
        X2("x2 (150 ms)", 150),
        X5("x5 (60 ms)", 60),
        X10("x10 (25 ms)", 25),
        MAX("Máx (5 ms)", 5);

        private final String etiqueta;
        private final int delayMs;

        OpcionVelocidad(String etiqueta, int delayMs) {
            this.etiqueta = etiqueta;
            this.delayMs = delayMs;
        }

        public int getDelayMs() {
            return delayMs;
        }

        @Override
        public String toString() {
            return etiqueta;
        }
    }

    private final JButton btnGenerar20;
    private final JButton btnCrearManual;
    private final JButton btnEncolarNuevo;
    private final JButton btnIniciarPausar;
    private final JButton btnPasoAPaso;
    private final JButton btnReiniciar;

    private final JComboBox<AlgoritmoPlanificacion> cmbAlgoritmoCpu;
    private final JComboBox<AlgoritmoReemplazo> cmbReemplazo;
    private final JSpinner spnQuantum;
    private final JSpinner spnDuracionSwap;
    private final JComboBox<OpcionVelocidad> cmbVelocidad;

    private final JLabel lblInfoTick;
    private final JLabel lblEstados;

    public PanelControlEstados() {
        setLayout(new BorderLayout(6, 6));
        setBorder(BorderFactory.createTitledBorder("PANEL 1: CONTROL Y ESTADOS"));

        JPanel panelBotones = new JPanel(new GridLayout(2, 3, 6, 6));
        btnGenerar20 = new JButton("Generar 20");
        btnCrearManual = new JButton("Crear Manual");
        btnEncolarNuevo = new JButton("Encolar a NUEVO");
        btnIniciarPausar = new JButton("Iniciar");
        btnPasoAPaso = new JButton("Paso a Paso");
        btnReiniciar = new JButton("Reiniciar");

        btnGenerar20.setToolTipText("Genera lote controlado de 20 procesos en bandeja (NUEVO)");
        btnCrearManual.setToolTipText("Abre el formulario para crear un proceso manual");
        btnEncolarNuevo.setToolTipText("Pasa los procesos creados a la cola de admisión NUEVO");

        panelBotones.add(btnGenerar20);
        panelBotones.add(btnCrearManual);
        panelBotones.add(btnEncolarNuevo);
        panelBotones.add(btnIniciarPausar);
        panelBotones.add(btnPasoAPaso);
        panelBotones.add(btnReiniciar);

        JPanel panelConfig = new JPanel(new GridBagLayout());
        panelConfig.setBorder(BorderFactory.createEmptyBorder(4, 2, 2, 2));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 4, 3, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        cmbAlgoritmoCpu = new JComboBox<>(AlgoritmoPlanificacion.values());
        cmbAlgoritmoCpu.setSelectedItem(AlgoritmoPlanificacion.ROUND_ROBIN);

        cmbReemplazo = new JComboBox<>(AlgoritmoReemplazo.values());
        cmbReemplazo.setSelectedItem(AlgoritmoReemplazo.LRU);
        cmbReemplazo.setToolTipText(
                "Reemplazo global (marcos 4..255): FIFO, Segunda Oportunidad (bit R), NRU (clases R/M) o LRU");

        spnQuantum = new JSpinner(new SpinnerNumberModel(4, 1, 25, 1));
        spnDuracionSwap = new JSpinner(new SpinnerNumberModel(5, 1, 20, 1));

        cmbVelocidad = new JComboBox<>(OpcionVelocidad.values());
        cmbVelocidad.setSelectedItem(OpcionVelocidad.X1);

        agregarControl(panelConfig, gbc, 0, "Algoritmo CPU:", cmbAlgoritmoCpu);
        agregarControl(panelConfig, gbc, 1, "Reemplazo Global:", cmbReemplazo);

        gbc.gridy = 2;
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        panelConfig.add(new JLabel("Quantum (RR):"), gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        JPanel filaQuantumSwap = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filaQuantumSwap.add(spnQuantum);
        filaQuantumSwap.add(new JLabel("Swap (ticks):"));
        filaQuantumSwap.add(spnDuracionSwap);
        panelConfig.add(filaQuantumSwap, gbc);

        agregarControl(panelConfig, gbc, 3, "Velocidad:", cmbVelocidad);

        JPanel panelResumen = new JPanel(new GridLayout(2, 1, 2, 2));
        panelResumen.setBorder(BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL));
        panelResumen.setBackground(PaletaColoresSO.FONDO_TARJETA);
        lblInfoTick = new JLabel(" Tick: 0 | Context Switches: 0 | En bandeja: 0");
        lblInfoTick.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        lblEstados = new JLabel(" NUEVO:0  LISTO:0  EJEC:0  BLOQ:0  TERM:0");
        lblEstados.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        panelResumen.add(lblInfoTick);
        panelResumen.add(lblEstados);

        add(panelBotones, BorderLayout.NORTH);
        add(panelConfig, BorderLayout.CENTER);
        add(panelResumen, BorderLayout.SOUTH);
    }

    private void agregarControl(
            JPanel panel,
            GridBagConstraints gbc,
            int fila,
            String etiqueta,
            java.awt.Component componente) {
        gbc.gridy = fila;
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        panel.add(new JLabel(etiqueta), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(componente, gbc);
    }

    public void actualizar(MotorSO motor, boolean enEjecucion) {
        MetricasSistema m = motor.calcularMetricas();
        int enBandeja = motor.getBandejaCreadosSnapshot().size();
        lblInfoTick.setText(String.format(
                " Tick: %d | Context Switches: %d | Bandeja: %d",
                m.tickActual(),
                m.cambiosContexto(),
                enBandeja
        ));
        lblEstados.setText(String.format(
                " NUEVO:%d  LISTO:%d  EJEC:%d  BLOQ:%d  TERM:%d",
                m.procesosNuevos() + enBandeja,
                m.procesosListos(),
                m.procesosEjecutando(),
                m.procesosBloqueados(),
                m.procesosTerminados()
        ));

        btnIniciarPausar.setText(enEjecucion ? "Pausar" : "Iniciar");
        btnEncolarNuevo.setEnabled(enBandeja > 0);
        spnQuantum.setEnabled(motor.getCpuScheduler().getAlgoritmo().isUsaQuantum());
    }

    public JButton getBtnGenerar20() {
        return btnGenerar20;
    }

    public JButton getBtnCrearManual() {
        return btnCrearManual;
    }

    public JButton getBtnEncolarNuevo() {
        return btnEncolarNuevo;
    }

    public JButton getBtnIniciarPausar() {
        return btnIniciarPausar;
    }

    public JButton getBtnPasoAPaso() {
        return btnPasoAPaso;
    }

    public JButton getBtnReiniciar() {
        return btnReiniciar;
    }

    public JComboBox<AlgoritmoPlanificacion> getCmbAlgoritmoCpu() {
        return cmbAlgoritmoCpu;
    }

    public JComboBox<AlgoritmoReemplazo> getCmbReemplazo() {
        return cmbReemplazo;
    }

    public JSpinner getSpnQuantum() {
        return spnQuantum;
    }

    public JSpinner getSpnDuracionSwap() {
        return spnDuracionSwap;
    }

    public JComboBox<OpcionVelocidad> getCmbVelocidad() {
        return cmbVelocidad;
    }
}

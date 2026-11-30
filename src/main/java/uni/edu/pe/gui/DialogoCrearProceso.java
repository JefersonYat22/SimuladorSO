package uni.edu.pe.gui;

import uni.edu.pe.kernel.GeneradorProcesos;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;

/**
 * Diálogo modal para el Botón 2 («Crear Proceso Manual»):
 * permite definir nombre, tamaño ejecutable en KB, burst time, prioridad y porcentajes de segmento.
 */
public final class DialogoCrearProceso extends JDialog {

    public record DatosProcesoManual(
            String nombre,
            int tamanoEjecutableKb,
            int burstTotal,
            int prioridad,
            double pctData,
            double pctStackHeap,
            boolean generarEventosIo) {
    }

    private final JTextField txtNombre;
    private final JSpinner spnTamanoKb;
    private final JSpinner spnBurst;
    private final JSpinner spnPrioridad;
    private final JSpinner spnPctData;
    private final JSpinner spnPctStackHeap;
    private final JCheckBox chkGenerarIo;

    private DatosProcesoManual resultado;

    public DialogoCrearProceso(JFrame owner, int siguientePid) {
        super(owner, "Crear Proceso Manual", true);
        setLayout(new BorderLayout(8, 8));
        setResizable(false);

        JPanel formulario = new JPanel(new GridLayout(7, 2, 8, 6));
        formulario.setBorder(BorderFactory.createEmptyBorder(12, 14, 6, 14));

        txtNombre = new JTextField("Manual_" + siguientePid);
        spnTamanoKb = new JSpinner(new SpinnerNumberModel(64, 4, 1024, 4));
        spnBurst = new JSpinner(new SpinnerNumberModel(25, 1, 200, 1));
        spnPrioridad = new JSpinner(new SpinnerNumberModel(2, 1, 5, 1));
        spnPctData = new JSpinner(new SpinnerNumberModel(
                (int) GeneradorProcesos.PCT_DATA_MANUAL_POR_DEFECTO, 0, 100, 5));
        spnPctStackHeap = new JSpinner(new SpinnerNumberModel(
                (int) GeneradorProcesos.PCT_STACK_HEAP_MANUAL_POR_DEFECTO, 0, 100, 5));
        chkGenerarIo = new JCheckBox("Generar 5..20 eventos E/S", true);

        formulario.add(new JLabel("Nombre del proceso:"));
        formulario.add(txtNombre);
        formulario.add(new JLabel("Tamaño Ejecutable TEXT (KB):"));
        formulario.add(spnTamanoKb);
        formulario.add(new JLabel("Burst Time (ticks):"));
        formulario.add(spnBurst);
        formulario.add(new JLabel("Prioridad (1=Alta .. 5=Baja):"));
        formulario.add(spnPrioridad);
        formulario.add(new JLabel("% Segmento DATA:"));
        formulario.add(spnPctData);
        formulario.add(new JLabel("% Segmento STACK/HEAP:"));
        formulario.add(spnPctStackHeap);
        formulario.add(new JLabel("Interrupciones de E/S:"));
        formulario.add(chkGenerarIo);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        JButton btnCrear = new JButton("Crear Proceso");
        JButton btnCancelar = new JButton("Cancelar");

        btnCrear.addActionListener(e -> {
            resultado = new DatosProcesoManual(
                    txtNombre.getText(),
                    ((Number) spnTamanoKb.getValue()).intValue(),
                    ((Number) spnBurst.getValue()).intValue(),
                    ((Number) spnPrioridad.getValue()).intValue(),
                    ((Number) spnPctData.getValue()).doubleValue(),
                    ((Number) spnPctStackHeap.getValue()).doubleValue(),
                    chkGenerarIo.isSelected()
            );
            dispose();
        });
        btnCancelar.addActionListener(e -> {
            resultado = null;
            dispose();
        });

        botones.add(btnCancelar);
        botones.add(btnCrear);

        add(formulario, BorderLayout.CENTER);
        add(botones, BorderLayout.SOUTH);
        getRootPane().setDefaultButton(btnCrear);
        pack();
        setLocationRelativeTo(owner);
    }

    public DatosProcesoManual mostrarYLeer() {
        setVisible(true);
        return resultado;
    }
}

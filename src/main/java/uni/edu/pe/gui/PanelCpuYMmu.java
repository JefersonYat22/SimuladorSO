package uni.edu.pe.gui;

import uni.edu.pe.hardware.CPU;
import uni.edu.pe.hardware.PageFaultException;
import uni.edu.pe.hardware.ResultadoTraduccionMMU;
import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.model.PCB;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;

/**
 * Panel 3: Estado de la CPU activa, traductor MMU en vivo (p, d, Bit V/i, Marco, Dir. Física)
 * y consola de trazabilidad de eventos del Kernel.
 */
public final class PanelCpuYMmu extends JPanel {

    private final JLabel lblCpuActiva;
    private final JLabel lblDirVirtual;
    private final JLabel lblPaginaYOffset;
    private final JLabel lblBitValidez;
    private final JLabel lblMarcoFisico;
    private final JLabel lblDirFisica;
    private final JTextArea txtConsola;
    private String ultimoLogTexto = "";

    public PanelCpuYMmu() {
        setLayout(new BorderLayout(6, 6));
        setBorder(BorderFactory.createTitledBorder("PANEL 3: CPU, TRADUCTOR MMU Y CONSOLA DEL KERNEL"));

        JPanel panelSuperior = new JPanel(new BorderLayout(4, 6));

        lblCpuActiva = new JLabel("CPU Activa: IDLE | PC: 0x0000 | Uso CPU: 0.0%");
        lblCpuActiva.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
        lblCpuActiva.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        panelSuperior.add(lblCpuActiva, BorderLayout.NORTH);

        JPanel panelMmu = new JPanel(new GridLayout(5, 1, 2, 2));
        panelMmu.setBorder(BorderFactory.createTitledBorder("TRADUCCIÓN MMU (Hardware)"));
        panelMmu.setBackground(PaletaColoresSO.FONDO_TARJETA);

        Font mono = new Font(Font.MONOSPACED, Font.PLAIN, 12);
        Font monoBold = new Font(Font.MONOSPACED, Font.BOLD, 12);

        lblDirVirtual = crearLabel("Dirección Virtual: -", mono);
        lblPaginaYOffset = crearLabel("Página Virtual = -  |  Offset = -  |  Segmento = -", mono);
        lblBitValidez = crearLabel("Bit Validez: EN ESPERA", monoBold);
        lblMarcoFisico = crearLabel("Marco Físico = -", mono);
        lblDirFisica = crearLabel("Dirección Física = -", monoBold);

        panelMmu.add(lblDirVirtual);
        panelMmu.add(lblPaginaYOffset);
        panelMmu.add(lblBitValidez);
        panelMmu.add(lblMarcoFisico);
        panelMmu.add(lblDirFisica);
        panelSuperior.add(panelMmu, BorderLayout.CENTER);

        txtConsola = new JTextArea();
        txtConsola.setEditable(false);
        txtConsola.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        txtConsola.setLineWrap(true);
        txtConsola.setWrapStyleWord(true);
        JScrollPane scrollConsola = new JScrollPane(txtConsola);
        scrollConsola.setBorder(BorderFactory.createTitledBorder("Consola de Interrupciones y Eventos"));
        scrollConsola.setPreferredSize(new Dimension(420, 175));

        add(panelSuperior, BorderLayout.NORTH);
        add(scrollConsola, BorderLayout.CENTER);
    }

    private JLabel crearLabel(String texto, Font font) {
        JLabel label = new JLabel(texto);
        label.setFont(font);
        label.setBorder(BorderFactory.createEmptyBorder(1, 6, 1, 6));
        return label;
    }

    public void actualizar(MotorSO motor) {
        Objects.requireNonNull(motor, "motor no puede ser null");
        CPU cpu = motor.getCpu();
        PCB activo = cpu.getProcesoActivo();

        if (activo != null) {
            String textoQuantum = motor.getCpuScheduler().getAlgoritmo().isUsaQuantum()
                    ? " | Quantum rest: " + cpu.getQuantumRestante()
                    : "";
            lblCpuActiva.setText(String.format(
                    "CPU Activa: PID %d (%s) | PC: 0x%04X%s | Uso CPU: %.1f%%",
                    activo.getPid(),
                    activo.getNombre(),
                    cpu.getPcVirtual(),
                    textoQuantum,
                    cpu.getUtilizacionPorcentaje()
            ));
            lblCpuActiva.setForeground(PaletaColoresSO.EXITO_VERDE);
        } else {
            lblCpuActiva.setText(String.format(
                    "CPU Activa: IDLE (PID 0) | Tick: %d | Uso CPU: %.1f%%",
                    motor.getTickActual(),
                    cpu.getUtilizacionPorcentaje()
            ));
            lblCpuActiva.setForeground(PaletaColoresSO.TEXTO_SECUNDARIO);
        }

        ResultadoTraduccionMMU hit = cpu.getUltimaTraduccion();
        PageFaultException fault = cpu.getUltimoPageFault();

        if (hit != null) {
            lblDirVirtual.setText(String.format(
                    "Dirección Virtual: %s (%d bytes) [%s]",
                    hit.direccionVirtualHex(),
                    hit.direccionVirtual(),
                    hit.escritura() ? "ESCRITURA -> Dirty=1" : "LECTURA"
            ));
            lblPaginaYOffset.setText(String.format(
                    "Página Virtual = %d  |  Offset = %d  |  Segmento = %s",
                    hit.paginaVirtual(),
                    hit.desplazamiento(),
                    hit.tipoSegmento().getEtiqueta()
            ));
            lblBitValidez.setText("Bit Validez: VÁLIDO (V=1 — Page Hit!)");
            lblBitValidez.setForeground(PaletaColoresSO.EXITO_VERDE);
            lblMarcoFisico.setText("Marco Físico = " + hit.marcoFisico());
            lblDirFisica.setText("Dirección Física = " + hit.direccionFisicaHex());
            lblDirFisica.setForeground(PaletaColoresSO.INFO_AZUL);
        } else if (fault != null) {
            int p = fault.getPaginaVirtual();
            int d = fault.getDireccionVirtual() % 4096;
            lblDirVirtual.setText(String.format(
                    "Dirección Virtual: 0x%04X (%d bytes)",
                    fault.getDireccionVirtual(),
                    fault.getDireccionVirtual()
            ));
            lblPaginaYOffset.setText(String.format(
                    "Página Virtual = %d  |  Offset = %d  |  Segmento = %s",
                    p,
                    d,
                    fault.getTipoSegmento() != null ? fault.getTipoSegmento().getEtiqueta() : "-"
            ));
            lblBitValidez.setText("Bit Validez: AUSENTE (i=0 — PAGE FAULT!)");
            lblBitValidez.setForeground(PaletaColoresSO.ERROR_ROJO);
            lblMarcoFisico.setText("Marco Físico = En espera de Disco_Swap");
            lblDirFisica.setText("Dirección Física = Interrupción de fallo de página");
            lblDirFisica.setForeground(PaletaColoresSO.ALERTA_NARANJA);
        } else {
            lblDirVirtual.setText("Dirección Virtual: -");
            lblPaginaYOffset.setText("Página Virtual = -  |  Offset = -  |  Segmento = -");
            lblBitValidez.setText("Bit Validez: EN ESPERA");
            lblBitValidez.setForeground(PaletaColoresSO.TEXTO_SECUNDARIO);
            lblMarcoFisico.setText("Marco Físico = -");
            lblDirFisica.setText("Dirección Física = -");
            lblDirFisica.setForeground(PaletaColoresSO.TEXTO_CLARO);
        }

        List<String> logs = motor.getConsolaEventosSnapshot();
        String textoActual = String.join("\n", logs);
        if (!textoActual.equals(ultimoLogTexto)) {
            ultimoLogTexto = textoActual;
            txtConsola.setText(textoActual);
            txtConsola.setCaretPosition(txtConsola.getDocument().getLength());
        }
    }
}

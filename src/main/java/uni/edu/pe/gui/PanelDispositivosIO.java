package uni.edu.pe.gui;

import uni.edu.pe.kernel.IOManager;
import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.kernel.SolicitudIO;
import uni.edu.pe.memory.SwapManager;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Panel 4: Colas en tiempo real de los 5 dispositivos de E/S y paginación
 * (Disco_Swap, Teclado, Pantalla, Disco_Archivos, Impresora) + Cola de Listos.
 */
public final class PanelDispositivosIO extends JPanel {

    private final Map<TipoDispositivo, JTextField> camposDispositivos = new EnumMap<>(TipoDispositivo.class);
    private final JTextField txtColaListos;
    private final JLabel lblEstadisticasSwap;

    public PanelDispositivosIO() {
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createTitledBorder("PANEL 4: DISPOSITIVOS DE E/S, DISCO_SWAP Y COLA DE LISTOS"));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(3, 6, 3, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridy = 0;

        txtColaListos = agregarFila(gbc, "Cola de Listos (CPU):");
        agregarFilaDispositivo(gbc, TipoDispositivo.DISCO_SWAP, "[Disco_Swap]:");
        agregarFilaDispositivo(gbc, TipoDispositivo.TECLADO, "[Teclado]:");
        agregarFilaDispositivo(gbc, TipoDispositivo.PANTALLA, "[Pantalla]:");
        agregarFilaDispositivo(gbc, TipoDispositivo.DISCO_ARCHIVOS, "[Disco_Archivos]:");
        agregarFilaDispositivo(gbc, TipoDispositivo.IMPRESORA, "[Impresora]:");

        gbc.gridx = 0;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        lblEstadisticasSwap = new JLabel("Transferencias Swap: Swap-in = 0 | Swap-out = 0 | Páginas en Swap = 0");
        lblEstadisticasSwap.setFont(lblEstadisticasSwap.getFont().deriveFont(Font.BOLD, 11f));
        lblEstadisticasSwap.setForeground(PaletaColoresSO.TEXTO_SECUNDARIO);
        add(lblEstadisticasSwap, gbc);
    }

    private void agregarFilaDispositivo(GridBagConstraints gbc, TipoDispositivo tipo, String etiqueta) {
        JTextField campo = agregarFila(gbc, etiqueta);
        if (tipo == TipoDispositivo.DISCO_SWAP) {
            campo.setFont(campo.getFont().deriveFont(Font.BOLD, 11.5f));
        }
        camposDispositivos.put(tipo, campo);
    }

    private JTextField agregarFila(GridBagConstraints gbc, String etiqueta) {
        gbc.gridx = 0;
        gbc.gridwidth = 1;
        gbc.weightx = 0.0;
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        JTextField campo = new JTextField("Vacío");
        campo.setEditable(false);
        campo.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        add(campo, gbc);

        gbc.gridy++;
        return campo;
    }

    public void actualizar(MotorSO motor) {
        Objects.requireNonNull(motor, "motor no puede ser null");
        List<PCB> listos = motor.getCpuScheduler().getColaListosSnapshot();
        if (listos.isEmpty()) {
            txtColaListos.setText("Vacío");
        } else {
            txtColaListos.setText(listos.stream()
                    .map(p -> "P" + p.getPid() + "(" + p.getBurstRestante() + "t)")
                    .collect(Collectors.joining(", ")));
        }

        IOManager io = motor.getIoManager();
        for (TipoDispositivo tipo : TipoDispositivo.values()) {
            List<SolicitudIO> cola = io.getColaSnapshot(tipo);
            JTextField campo = camposDispositivos.get(tipo);
            if (cola.isEmpty()) {
                campo.setText("Vacío");
            } else {
                campo.setText(cola.stream()
                        .map(SolicitudIO::toString)
                        .collect(Collectors.joining(", ")));
            }
        }

        SwapManager swap = motor.getSwapManager();
        lblEstadisticasSwap.setText(String.format(
                "Transferencias Swap: Swap-in = %d | Swap-out (Dirty) = %d | Páginas en Swap = %d (%d KB)",
                swap.getTotalSwapIns(),
                swap.getTotalSwapOuts(),
                swap.getTotalPaginasEnSwap(),
                swap.getEspacioUsadoKb()
        ));
    }
}

package uni.edu.pe.gui;

import uni.edu.pe.kernel.IOManager;
import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.kernel.SolicitudIO;
import uni.edu.pe.memory.ResultadoReemplazo;
import uni.edu.pe.memory.SwapManager;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;
import uni.edu.pe.model.TipoSegmento;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Panel 4: Cola de Listos, vista prioritaria tabular de Disco_Swap (ordenada FIFO desde el frente)
 * y colas en tiempo real de los 5 periféricos de usuario (Teclado, Pantalla, Disco_Archivos,
 * Impresora y Puerto_Red).
 */
public final class PanelDispositivosIO extends JPanel {

    private final JLabel lblColaListos;
    private final JTextField txtColaListos;

    private final JLabel lblResumenSwap;
    private final ModeloTablaSwap modeloTablaSwap = new ModeloTablaSwap();
    private final JTable tablaSwap;

    private final Map<TipoDispositivo, JLabel> etiquetasPerifericos = new EnumMap<>(TipoDispositivo.class);
    private final Map<TipoDispositivo, JTextField> camposPerifericos = new EnumMap<>(TipoDispositivo.class);

    public PanelDispositivosIO() {
        setLayout(new BorderLayout(4, 5));
        setBorder(BorderFactory.createTitledBorder("PANEL 4: DISCO_SWAP, DISPOSITIVOS DE E/S Y COLA DE LISTOS"));

        // 1. Parte superior: Cola de Listos (CPU)
        JPanel panelListos = new JPanel(new BorderLayout(6, 0));
        lblColaListos = new JLabel("Cola de Listos (0):");
        lblColaListos.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        txtColaListos = crearCampoCola();
        panelListos.add(lblColaListos, BorderLayout.WEST);
        panelListos.add(txtColaListos, BorderLayout.CENTER);

        // 2. Parte central (prioritaria y expansible): Cola FIFO de Disco_Swap
        JPanel panelSwap = new JPanel(new BorderLayout(4, 3));
        panelSwap.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(PaletaColoresSO.MARCO_RESERVADO_BORDE, 1),
                BorderFactory.createEmptyBorder(3, 5, 4, 5)
        ));

        lblResumenSwap = new JLabel("COLA FIFO DISCO_SWAP (0 en cola) | Swap-in: 0 | Swap-out: 0 | Swap: 0 págs");
        lblResumenSwap.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        lblResumenSwap.setForeground(PaletaColoresSO.MARCO_RESERVADO_BORDE);

        tablaSwap = new JTable(modeloTablaSwap);
        tablaSwap.setFillsViewportHeight(true);
        tablaSwap.setRowHeight(20);
        tablaSwap.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        tablaSwap.getTableHeader().setReorderingAllowed(false);
        configurarTablaSwap();

        JScrollPane scrollSwap = new JScrollPane(tablaSwap);
        scrollSwap.setPreferredSize(new Dimension(620, 110));
        scrollSwap.setMinimumSize(new Dimension(240, 70));

        panelSwap.add(lblResumenSwap, BorderLayout.NORTH);
        panelSwap.add(scrollSwap, BorderLayout.CENTER);

        // 3. Parte inferior: Los 5 periféricos de usuario
        JPanel panelPerifericos = new JPanel(new GridBagLayout());
        panelPerifericos.setBorder(BorderFactory.createTitledBorder("Periféricos de E/S (Colas FIFO)"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(2, 4, 2, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.gridy = 0;

        for (TipoDispositivo tipo : TipoDispositivo.dispositivosUsuario()) {
            agregarFilaPeriferico(panelPerifericos, gbc, tipo);
        }

        add(panelListos, BorderLayout.NORTH);
        add(panelSwap, BorderLayout.CENTER);
        add(panelPerifericos, BorderLayout.SOUTH);
    }

    private void configurarTablaSwap() {
        int[] anchos = {84, 46, 118, 98, 72, 72, 165};
        for (int i = 0; i < anchos.length; i++) {
            tablaSwap.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }

        DefaultTableCellRenderer renderGeneral = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(column == 2 || column == 6 ? SwingConstants.LEFT : SwingConstants.CENTER);
                if (!isSelected) {
                    if (row == 0) {
                        setBackground(new Color(52, 60, 44));
                        setForeground(PaletaColoresSO.TEXTO_CLARO);
                        setFont(getFont().deriveFont(Font.BOLD));
                    } else {
                        setBackground(PaletaColoresSO.FONDO_OSCURO);
                        setForeground(PaletaColoresSO.TEXTO_CLARO);
                        setFont(getFont().deriveFont(Font.PLAIN));
                    }
                }
                return this;
            }
        };

        for (int col = 0; col < tablaSwap.getColumnCount(); col++) {
            tablaSwap.getColumnModel().getColumn(col).setCellRenderer(renderGeneral);
        }

        // Columna PID coloreada con el mismo color del proceso en la Matriz RAM
        tablaSwap.getColumnModel().getColumn(1).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                SolicitudIO sol = modeloTablaSwap.getSolicitudEnFila(row);
                if (!isSelected && sol != null) {
                    Color fondo = PaletaColoresSO.colorParaPid(sol.getProceso().getPid(), false);
                    setBackground(fondo);
                    setForeground(PaletaColoresSO.colorTextoSobreFondo(fondo));
                    setFont(getFont().deriveFont(Font.BOLD));
                }
                return this;
            }
        });
    }

    private void agregarFilaPeriferico(JPanel contenedor, GridBagConstraints gbc, TipoDispositivo tipo) {
        gbc.gridx = 0;
        gbc.weightx = 0.0;
        JLabel lbl = new JLabel("[" + tipo.getNombreMostrado() + " (0)]:");
        lbl.setFont(new Font(Font.MONOSPACED, Font.BOLD, 11));
        etiquetasPerifericos.put(tipo, lbl);
        contenedor.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        JTextField campo = crearCampoCola();
        camposPerifericos.put(tipo, campo);
        contenedor.add(campo, gbc);

        gbc.gridy++;
    }

    private JTextField crearCampoCola() {
        JTextField campo = new JTextField("Vacío");
        campo.setEditable(false);
        campo.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        return campo;
    }

    public void actualizar(MotorSO motor) {
        Objects.requireNonNull(motor, "motor no puede ser null");

        List<PCB> listos = motor.getCpuScheduler().getColaListosSnapshot();
        lblColaListos.setText("Cola de Listos (" + listos.size() + "):");
        String textoListos = listos.isEmpty()
                ? "Vacío"
                : listos.stream()
                        .map(p -> "P" + p.getPid() + "(" + p.getBurstRestante() + "t)")
                        .collect(Collectors.joining(", "));
        actualizarCampoCola(txtColaListos, textoListos);

        IOManager io = motor.getIoManager();
        List<SolicitudIO> colaSwap = io.getColaSnapshot(TipoDispositivo.DISCO_SWAP);
        modeloTablaSwap.actualizar(colaSwap);

        SwapManager swap = motor.getSwapManager();
        lblResumenSwap.setText(String.format(
                "COLA FIFO DISCO_SWAP (%d en cola) | Swap-in: %d | Swap-out (Dirty): %d | En Swap: %d págs (%d KB)",
                colaSwap.size(),
                swap.getTotalSwapIns(),
                swap.getTotalSwapOuts(),
                swap.getTotalPaginasEnSwap(),
                swap.getEspacioUsadoKb()
        ));

        for (TipoDispositivo tipo : TipoDispositivo.dispositivosUsuario()) {
            List<SolicitudIO> cola = io.getColaSnapshot(tipo);
            etiquetasPerifericos.get(tipo).setText(
                    String.format("[%s (%d)]:", tipo.getNombreMostrado(), cola.size()));
            String textoCola = cola.isEmpty()
                    ? "Vacío"
                    : cola.stream()
                            .map(SolicitudIO::toString)
                            .collect(Collectors.joining(", "));
            actualizarCampoCola(camposPerifericos.get(tipo), textoCola);
        }
    }

    private void actualizarCampoCola(JTextField campo, String texto) {
        campo.setText(texto);
        campo.setCaretPosition(0);
        campo.setToolTipText("Vacío".equals(texto) ? null : texto);
    }

    private static final class ModeloTablaSwap extends AbstractTableModel {

        private static final String[] COLUMNAS = {
                "Posición", "PID", "Proceso", "Página (Seg.)", "Marco Res.", "Ticks Rest.", "Asignación / Reemplazo"
        };

        private final List<SolicitudIO> filas = new ArrayList<>();

        public void actualizar(List<SolicitudIO> solicitudes) {
            filas.clear();
            filas.addAll(solicitudes);
            fireTableDataChanged();
        }

        public SolicitudIO getSolicitudEnFila(int row) {
            if (row < 0 || row >= filas.size()) {
                return null;
            }
            return filas.get(row);
        }

        @Override
        public int getRowCount() {
            return filas.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNAS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNAS[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            SolicitudIO sol = filas.get(rowIndex);
            PCB p = sol.getProceso();
            Integer pag = sol.getPaginaSolicitada();
            Integer marco = sol.getMarcoReservado();
            ResultadoReemplazo rep = sol.getResultadoReemplazo();

            return switch (columnIndex) {
                case 0 -> rowIndex == 0 ? "#1 ACTIVO" : "#" + (rowIndex + 1);
                case 1 -> "P" + p.getPid();
                case 2 -> p.getNombre();
                case 3 -> {
                    if (pag == null) {
                        yield "-";
                    }
                    TipoSegmento seg = p.getPageTableEntry(pag).getTipoSegmento();
                    yield "Pág " + pag + " (" + seg.getEtiqueta() + ")";
                }
                case 4 -> marco != null ? "#" + marco : "-";
                case 5 -> sol.getTicksRestantes() + " / " + sol.getDuracionTotal();
                case 6 -> {
                    if (rep == null || !rep.huboReemplazo()) {
                        yield "Marco libre";
                    }
                    yield String.format(
                            "Reemplaza P%d[pág %d]%s",
                            rep.pidVictima(),
                            rep.paginaVictima(),
                            rep.swapOutRealizado() ? " [Dirty]" : ""
                    );
                }
                default -> "";
            };
        }
    }
}

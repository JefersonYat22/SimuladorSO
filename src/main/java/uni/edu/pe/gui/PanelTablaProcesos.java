package uni.edu.pe.gui;

import uni.edu.pe.kernel.MetricasSistema;
import uni.edu.pe.kernel.MotorSO;
import uni.edu.pe.model.EstadoProceso;
import uni.edu.pe.model.PCB;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Panel 5: Tabla de Procesos (PCB Metrics) y resumen en tiempo real de métricas de rendimiento
 * (tiempo de espera medio, Turnaround medio y tasa de fallos de página).
 */
public final class PanelTablaProcesos extends JPanel {

    private final ModeloTablaProcesos modeloTabla = new ModeloTablaProcesos();
    private final JTable tabla;
    private final JLabel lblEsperaMedia;
    private final JLabel lblTurnaroundMedio;
    private final JLabel lblTasaFallos;
    private final JLabel lblResumenTerminados;

    public PanelTablaProcesos() {
        setLayout(new BorderLayout(6, 6));
        setBorder(BorderFactory.createTitledBorder("PANEL 5: TABLA DE PROCESOS (PCB METRICS) Y RENDIMIENTO"));

        JPanel panelMetricas = new JPanel(new GridLayout(1, 4, 8, 4));
        panelMetricas.setBorder(BorderFactory.createEmptyBorder(2, 4, 4, 4));
        lblEsperaMedia = crearTarjetaMetrica("Espera Media: 0.00 t");
        lblTurnaroundMedio = crearTarjetaMetrica("Turnaround Medio: 0.00 t");
        lblTasaFallos = crearTarjetaMetrica("Tasa Fallos Pág: 0.00%");
        lblResumenTerminados = crearTarjetaMetrica("Terminados: 0/0 (Abort: 0)");
        panelMetricas.add(lblEsperaMedia);
        panelMetricas.add(lblTurnaroundMedio);
        panelMetricas.add(lblTasaFallos);
        panelMetricas.add(lblResumenTerminados);

        tabla = new JTable(modeloTabla);
        tabla.setFillsViewportHeight(true);
        tabla.setRowHeight(22);
        tabla.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 12));
        tabla.getTableHeader().setReorderingAllowed(false);

        configurarRenderizadores();
        configurarAnchos();

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setPreferredSize(new Dimension(620, 210));

        add(panelMetricas, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);
    }

    private JLabel crearTarjetaMetrica(String texto) {
        JLabel lbl = new JLabel(texto, SwingConstants.CENTER);
        lbl.setOpaque(true);
        lbl.setBackground(PaletaColoresSO.FONDO_TARJETA);
        lbl.setBorder(BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL));
        lbl.setFont(lbl.getFont().deriveFont(Font.BOLD, 11.5f));
        return lbl;
    }

    private void configurarAnchos() {
        int[] anchos = {45, 115, 90, 42, 68, 56, 84, 62, 56, 75, 150};
        for (int i = 0; i < anchos.length; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        }
    }

    private void configurarRenderizadores() {
        DefaultTableCellRenderer centrado = new DefaultTableCellRenderer();
        centrado.setHorizontalAlignment(SwingConstants.CENTER);
        for (int col : new int[]{3, 4, 5, 6, 7, 8, 9}) {
            tabla.getColumnModel().getColumn(col).setCellRenderer(centrado);
        }

        // Color visual por PID en columna 0
        tabla.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                PCB pcb = modeloTabla.getProcesoEnFila(row);
                if (!isSelected && pcb != null) {
                    Color fondo = PaletaColoresSO.colorParaPid(pcb.getPid(), pcb.isProcesoSistema());
                    setBackground(fondo);
                    setForeground(PaletaColoresSO.colorTextoSobreFondo(fondo));
                    setFont(getFont().deriveFont(Font.BOLD));
                }
                return this;
            }
        });

        // Color de estado en columna 2
        tabla.getColumnModel().getColumn(2).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                setHorizontalAlignment(SwingConstants.CENTER);
                PCB pcb = modeloTabla.getProcesoEnFila(row);
                if (!isSelected && pcb != null) {
                    setForeground(PaletaColoresSO.colorParaEstado(pcb.getEstado(), pcb.isAbortadoPorError()));
                    setFont(getFont().deriveFont(Font.BOLD));
                }
                return this;
            }
        });
    }

    public void actualizar(MotorSO motor) {
        Objects.requireNonNull(motor, "motor no puede ser null");

        List<PCB> visibles = new ArrayList<>();
        visibles.addAll(motor.getProcesosKernel());
        visibles.addAll(motor.getTodosLosProcesosUsuarioSnapshot());
        for (PCB enBandeja : motor.getBandejaCreadosSnapshot()) {
            if (!visibles.contains(enBandeja)) {
                visibles.add(enBandeja);
            }
        }
        modeloTabla.actualizarProcesos(visibles);

        MetricasSistema m = motor.calcularMetricas();
        lblEsperaMedia.setText(String.format("Espera Media: %.2f t", m.tiempoEsperaMedio()));
        lblTurnaroundMedio.setText(String.format("Turnaround Medio: %.2f t", m.tiempoRetornoMedio()));
        lblTasaFallos.setText(String.format(
                "Fallos Pág: %.2f%% (%d/%d)",
                m.getTasaFallosPaginaPorcentaje(),
                m.totalPageFaults(),
                m.totalAccesosMemoria()
        ));
        lblResumenTerminados.setText(String.format(
                "Terminados: %d/%d (Abort: %d)",
                m.procesosTerminados(),
                m.totalProcesosUsuario(),
                m.procesosAbortados()
        ));
    }

    private static final class ModeloTablaProcesos extends AbstractTableModel {

        private static final String[] COLUMNAS = {
                "PID", "Nombre", "Estado", "Prio", "Burst", "%CPU",
                "RAM/Págs", "P.Faults", "Espera", "Turnaround", "Detalle / Motivo"
        };

        private final List<PCB> filas = new ArrayList<>();

        public void actualizarProcesos(List<PCB> procesos) {
            filas.clear();
            filas.addAll(procesos);
            fireTableDataChanged();
        }

        public PCB getProcesoEnFila(int row) {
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
            PCB p = filas.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> "P" + p.getPid();
                case 1 -> p.getNombre();
                case 2 -> p.isProcesoSistema()
                        ? "KERNEL"
                        : (p.isAbortadoPorError() ? "ABORTADO" : p.getEstado().name());
                case 3 -> p.getPrioridad();
                case 4 -> p.isProcesoSistema()
                        ? "-"
                        : p.getTicksEjecutados() + "/" + p.getBurstTotal();
                case 5 -> p.isProcesoSistema()
                        ? "Fijo"
                        : String.format("%.0f%%", p.getPorcentajeAvanceCpu());
                case 6 -> p.getCantidadMarcosEnRam() + "/" + p.getTotalPaginas();
                case 7 -> p.getPageFaults();
                case 8 -> p.getTiempoEspera();
                case 9 -> {
                    Integer ta = p.getTurnaroundTime();
                    yield ta != null ? ta + " t" : "-";
                }
                case 10 -> {
                    if (p.isProcesoSistema()) {
                        yield "SO Residente (Marcos 0..3)";
                    }
                    if (p.getEstado() == EstadoProceso.TERMINADO && p.getMotivoTerminacion() != null) {
                        yield p.getMotivoTerminacion();
                    }
                    yield String.format("T:%d D:%d SH:%d (%d KB)",
                            p.getNumPaginasText(),
                            p.getNumPaginasData(),
                            p.getNumPaginasStackHeap(),
                            p.getTamTotalVirtualKb());
                }
                default -> "";
            };
        }
    }
}

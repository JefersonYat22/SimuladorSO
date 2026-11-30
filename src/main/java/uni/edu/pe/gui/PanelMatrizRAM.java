package uni.edu.pe.gui;

import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.memory.EstadoMarco;
import uni.edu.pe.memory.MarcoInfo;
import uni.edu.pe.memory.MemoryManager;
import uni.edu.pe.memory.SwapManager;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.PageTableEntry;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.border.Border;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;
import java.util.Objects;

/**
 * Panel 2: Matriz visual interactiva 16 x 16 de los 256 marcos físicos de la RAM (1 MB).
 * Colorea marcos 0..3 de Kernel en rojo, libres en gris y procesos de usuario por PID,
 * con tooltips detallados de PID, página virtual, segmento y bits V/M/R.
 */
public final class PanelMatrizRAM extends JPanel {

    private static final int FILAS = 16;
    private static final int COLUMNAS = 16;

    private final JLabel lblResumenRam;
    private final JLabel[] celdasMarcos = new JLabel[MemoriaRAM.TOTAL_MARCOS];

    public PanelMatrizRAM() {
        setLayout(new BorderLayout(6, 6));
        setBorder(BorderFactory.createTitledBorder("PANEL 2: MATRIZ DE RAM FÍSICA (256 MARCOS x 4 KB = 1 MB)"));

        JPanel cabecera = new JPanel(new BorderLayout(4, 4));
        lblResumenRam = new JLabel("RAM: 4/256 ocupados (Kernel 0..3) | Usuario libres: 252/252 | Swap: 0 págs");
        lblResumenRam.setFont(lblResumenRam.getFont().deriveFont(Font.BOLD, 12f));
        cabecera.add(lblResumenRam, BorderLayout.NORTH);
        cabecera.add(crearLeyenda(), BorderLayout.SOUTH);

        JPanel grid = new JPanel(new GridLayout(FILAS, COLUMNAS, 2, 2));
        Font fuenteCelda = new Font(Font.MONOSPACED, Font.BOLD, 10);
        for (int i = 0; i < MemoriaRAM.TOTAL_MARCOS; i++) {
            JLabel celda = new JLabel(String.valueOf(i), SwingConstants.CENTER);
            celda.setOpaque(true);
            celda.setFont(fuenteCelda);
            celda.setPreferredSize(new Dimension(28, 22));
            celda.setBorder(BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL, 1));
            celdasMarcos[i] = celda;
            grid.add(celda);
        }

        add(cabecera, BorderLayout.NORTH);
        add(grid, BorderLayout.CENTER);
    }

    private JPanel crearLeyenda() {
        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        leyenda.add(crearItemLeyenda("0..3 Kernel SO", PaletaColoresSO.MARCO_KERNEL));
        leyenda.add(crearItemLeyenda("Libre", PaletaColoresSO.MARCO_LIBRE));
        leyenda.add(crearItemLeyenda("Swap-in (En carga)", PaletaColoresSO.MARCO_RESERVADO_BORDE));
        leyenda.add(crearItemLeyenda("Proceso (Color por PID)", PaletaColoresSO.INFO_AZUL));
        return leyenda;
    }

    private JPanel crearItemLeyenda(String texto, Color color) {
        JPanel item = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        JLabel cuadro = new JLabel("  ");
        cuadro.setOpaque(true);
        cuadro.setBackground(color);
        cuadro.setBorder(BorderFactory.createLineBorder(Color.DARK_GRAY));
        JLabel etiqueta = new JLabel(texto);
        etiqueta.setFont(etiqueta.getFont().deriveFont(11f));
        item.add(cuadro);
        item.add(etiqueta);
        return item;
    }

    public void actualizar(MemoryManager memoryManager) {
        Objects.requireNonNull(memoryManager, "memoryManager no puede ser null");
        SwapManager swapManager = memoryManager.getSwapManager();

        lblResumenRam.setText(String.format(
                "RAM: %d/%d marcos ocupados | Libres usuario: %d/252 | Reemplazos (%s): %d | Swap: %d págs (%d KB)",
                memoryManager.getTotalMarcosOcupados(),
                MemoriaRAM.TOTAL_MARCOS,
                memoryManager.getMarcosLibresUsuario(),
                memoryManager.getAlgoritmoReemplazo(),
                memoryManager.getTotalReemplazos(),
                swapManager.getTotalPaginasEnSwap(),
                swapManager.getEspacioUsadoKb()
        ));

        List<MarcoInfo> marcos = memoryManager.getTodosLosMarcos();
        for (int i = 0; i < marcos.size(); i++) {
            actualizarCelda(celdasMarcos[i], marcos.get(i));
        }
    }

    private void actualizarCelda(JLabel celda, MarcoInfo info) {
        int id = info.marcoId();
        switch (info.estado()) {
            case LIBRE -> {
                celda.setText(String.valueOf(id));
                celda.setBackground(PaletaColoresSO.MARCO_LIBRE);
                celda.setForeground(PaletaColoresSO.TEXTO_SECUNDARIO);
                celda.setBorder(BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL, 1));
            }
            case KERNEL -> {
                PCB p = info.proceso();
                celda.setText("K" + (p != null ? p.getPid() : ""));
                celda.setBackground(PaletaColoresSO.MARCO_KERNEL);
                celda.setForeground(Color.WHITE);
                celda.setBorder(BorderFactory.createLineBorder(new Color(255, 138, 128), 1));
            }
            case RESERVADO_SWAP_IN -> {
                PCB p = info.proceso();
                Color fondo = p != null ? PaletaColoresSO.colorParaPid(p.getPid(), false).darker() : Color.DARK_GRAY;
                celda.setText(p != null ? "⟳" + p.getPid() : String.valueOf(id));
                celda.setBackground(fondo);
                celda.setForeground(PaletaColoresSO.MARCO_RESERVADO_BORDE);
                Border borde = BorderFactory.createLineBorder(PaletaColoresSO.MARCO_RESERVADO_BORDE, 2);
                celda.setBorder(borde);
            }
            case OCUPADO -> {
                PCB p = info.proceso();
                Color fondo = p != null ? PaletaColoresSO.colorParaPid(p.getPid(), false) : PaletaColoresSO.INFO_AZUL;
                celda.setText(p != null ? "P" + p.getPid() : String.valueOf(id));
                celda.setBackground(fondo);
                celda.setForeground(PaletaColoresSO.colorTextoSobreFondo(fondo));
                boolean dirty = info.pagina() != null && info.pagina().isModificado();
                Border borde = dirty
                        ? BorderFactory.createLineBorder(PaletaColoresSO.MARCO_RESERVADO_BORDE, 2)
                        : BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL, 1);
                celda.setBorder(borde);
            }
        }
        celda.setToolTipText(construirTooltip(info));
    }

    private String construirTooltip(MarcoInfo info) {
        int id = info.marcoId();
        String inicioHex = MemoriaRAM.formatearDireccionHex(MemoriaRAM.direccionInicioMarco(id));
        String finHex = MemoriaRAM.formatearDireccionHex(MemoriaRAM.direccionFinMarco(id));

        if (info.estado() == EstadoMarco.LIBRE) {
            return String.format(
                    "<html><b>Marco #%d</b> [%s - %s]<br>Estado: <b>LIBRE</b> (Bitmap = 0)</html>",
                    id, inicioHex, finHex);
        }

        PCB p = info.proceso();
        PageTableEntry pte = info.pagina();
        if (p == null || pte == null) {
            return String.format("<html><b>Marco #%d</b> [%s - %s]<br>Estado: %s</html>",
                    id, inicioHex, finHex, info.estado());
        }

        return String.format(
                "<html><b>Marco #%d</b> [%s - %s]<br>"
                        + "Estado Marco: <b>%s</b> (Bitmap = 1)<br>"
                        + "Proceso: <b>PID %d (%s)</b><br>"
                        + "Página Virtual: <b>%d</b> (%s)<br>"
                        + "Bits: V=<b>%s</b> | M(Dirty)=<b>%s</b> | R=<b>%s</b><br>"
                        + "FIFO llegada tick: %d | LRU acceso tick: %d</html>",
                id,
                inicioHex,
                finHex,
                info.estado(),
                p.getPid(),
                p.getNombre(),
                pte.getPaginaId(),
                pte.getTipoSegmento().getEtiqueta(),
                pte.isPresente() ? "1" : "0",
                pte.isModificado() ? "1" : "0",
                pte.isReferenciado() ? "1" : "0",
                pte.getTimestampLlegadaRam(),
                pte.getTimestampUltimoAcceso()
        );
    }
}

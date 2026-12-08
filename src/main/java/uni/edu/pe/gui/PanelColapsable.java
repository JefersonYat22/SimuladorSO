package uni.edu.pe.gui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Objects;

/**
 * Contenedor visual con cabecera interactiva que permite minimizar o expandir una sección
 * para ceder espacio vertical a otros paneles de la interfaz.
 */
public final class PanelColapsable extends JPanel {

    private final String tituloBase;
    private final JComponent contenido;
    private final JLabel lblTitulo;
    private final JButton btnToggle;
    private boolean expandido = true;
    private String resumenColapsado = "";
    private Runnable onEstadoCambiado;

    public PanelColapsable(String titulo, JComponent contenido) {
        this.tituloBase = Objects.requireNonNull(titulo, "titulo no puede ser null");
        this.contenido = Objects.requireNonNull(contenido, "contenido no puede ser null");

        setLayout(new BorderLayout(0, 2));
        setBorder(BorderFactory.createLineBorder(PaletaColoresSO.BORDE_SUTIL, 1));

        JPanel barraCabecera = new JPanel(new BorderLayout(8, 0));
        barraCabecera.setBackground(PaletaColoresSO.FONDO_TARJETA);
        barraCabecera.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 6));
        barraCabecera.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        lblTitulo = new JLabel(tituloBase);
        lblTitulo.setFont(lblTitulo.getFont().deriveFont(Font.BOLD, 12f));
        lblTitulo.setForeground(PaletaColoresSO.TEXTO_CLARO);

        btnToggle = new JButton("▼ Minimizar");
        btnToggle.setFont(btnToggle.getFont().deriveFont(Font.PLAIN, 11f));
        btnToggle.setMargin(new Insets(1, 8, 1, 8));
        btnToggle.setFocusPainted(false);
        btnToggle.addActionListener(e -> alternar());

        barraCabecera.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                alternar();
            }
        });

        barraCabecera.add(lblTitulo, BorderLayout.CENTER);
        barraCabecera.add(btnToggle, BorderLayout.EAST);

        // Si el contenido ya tenía un TitledBorder redundante, lo reemplazamos por un margen limpio
        contenido.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));

        add(barraCabecera, BorderLayout.NORTH);
        add(contenido, BorderLayout.CENTER);
    }

    public void alternar() {
        setExpandido(!expandido);
    }

    public void setExpandido(boolean expandir) {
        if (this.expandido == expandir) {
            return;
        }
        this.expandido = expandir;
        contenido.setVisible(expandir);
        btnToggle.setText(expandir ? "▼ Minimizar" : "▶ Expandir");
        actualizarTextoCabecera();
        if (onEstadoCambiado != null) {
            onEstadoCambiado.run();
        }
        revalidate();
        repaint();
    }

    public boolean isExpandido() {
        return expandido;
    }

    public void setResumenColapsado(String resumen) {
        this.resumenColapsado = resumen == null ? "" : resumen;
        actualizarTextoCabecera();
    }

    public void setOnEstadoCambiado(Runnable callback) {
        this.onEstadoCambiado = callback;
    }

    private void actualizarTextoCabecera() {
        if (expandido || resumenColapsado.isBlank()) {
            lblTitulo.setText(tituloBase);
        } else {
            lblTitulo.setText(tituloBase + "  —  [" + resumenColapsado + "]");
        }
    }
}

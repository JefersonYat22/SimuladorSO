package uni.edu.pe;

import com.formdev.flatlaf.FlatDarkLaf;
import uni.edu.pe.gui.VentanaPrincipal;
import uni.edu.pe.kernel.MotorSO;

import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

/**
 * Punto de entrada del Simulador de Sistema Operativo con Memoria Virtual, MMU e Interrupciones.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        FlatDarkLaf.setup();
        ToolTipManager.sharedInstance().setInitialDelay(120);
        ToolTipManager.sharedInstance().setDismissDelay(12000);

        SwingUtilities.invokeLater(() -> {
            MotorSO motor = new MotorSO();
            VentanaPrincipal ventana = new VentanaPrincipal(motor);
            ventana.setVisible(true);
        });
    }
}

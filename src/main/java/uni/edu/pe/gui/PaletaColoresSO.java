package uni.edu.pe.gui;

import uni.edu.pe.model.EstadoProceso;

import java.awt.Color;

/**
 * Paleta centralizada de colores para estados de marcos, estados de proceso e identificación de PID.
 */
public final class PaletaColoresSO {

    public static final Color FONDO_OSCURO = new Color(30, 33, 40);
    public static final Color FONDO_TARJETA = new Color(38, 42, 50);
    public static final Color BORDE_SUTIL = new Color(66, 72, 86);

    public static final Color MARCO_KERNEL = new Color(198, 40, 40);
    public static final Color MARCO_LIBRE = new Color(62, 67, 77);
    public static final Color MARCO_RESERVADO_BORDE = new Color(255, 193, 7);

    public static final Color TEXTO_CLARO = new Color(235, 238, 244);
    public static final Color TEXTO_SECUNDARIO = new Color(165, 173, 187);

    public static final Color EXITO_VERDE = new Color(76, 175, 80);
    public static final Color ALERTA_NARANJA = new Color(255, 152, 0);
    public static final Color ERROR_ROJO = new Color(229, 57, 53);
    public static final Color INFO_AZUL = new Color(66, 165, 245);
    public static final Color PURPURA_MORADO = new Color(171, 71, 188);

    private static final Color[] PALETA_PIDS = {
            new Color(33, 150, 243),   // Azul
            new Color(0, 150, 136),    // Teal
            new Color(67, 160, 71),    // Verde
            new Color(245, 124, 0),    // Naranja
            new Color(142, 36, 170),   // Morado
            new Color(0, 172, 193),    // Cian
            new Color(192, 202, 51),   // Lima
            new Color(92, 107, 192),   // Índigo
            new Color(236, 64, 122),   // Rosa (distinto del rojo Kernel)
            new Color(124, 179, 66),   // Verde claro
            new Color(3, 169, 244),    // Celeste
            new Color(255, 167, 38),   // Ámbar
            new Color(121, 85, 72),    // Marrón
            new Color(38, 166, 154),   // Aguamarina
            new Color(102, 187, 106),  // Esmeralda
            new Color(171, 71, 188),   // Orquídea
            new Color(41, 182, 246),   // Azul cielo
            new Color(255, 112, 67),   // Coral
            new Color(156, 204, 101),  // Pistacho
            new Color(126, 87, 194)    // Violeta
    };

    private PaletaColoresSO() {
    }

    public static Color colorParaPid(int pid, boolean esKernel) {
        if (esKernel || pid <= 1) {
            return MARCO_KERNEL;
        }
        int indice = Math.abs(pid - 2) % PALETA_PIDS.length;
        return PALETA_PIDS[indice];
    }

    public static Color colorTextoSobreFondo(Color fondo) {
        double luminancia = (0.299 * fondo.getRed() + 0.587 * fondo.getGreen() + 0.114 * fondo.getBlue()) / 255.0;
        return luminancia > 0.62 ? Color.BLACK : Color.WHITE;
    }

    public static Color colorParaEstado(EstadoProceso estado, boolean abortado) {
        if (estado == null) {
            return TEXTO_SECUNDARIO;
        }
        return switch (estado) {
            case NUEVO -> TEXTO_SECUNDARIO;
            case LISTO -> INFO_AZUL;
            case EJECUTANDO -> EXITO_VERDE;
            case BLOQUEADO -> ALERTA_NARANJA;
            case TERMINADO -> abortado ? ERROR_ROJO : PURPURA_MORADO;
        };
    }
}

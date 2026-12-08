package uni.edu.pe.model;

import java.util.Arrays;
import java.util.List;

/**
 * Controladores periféricos y dispositivo de paginación del sistema.
 * Incluye los 5 periféricos de usuario y el dispositivo dedicado Disco_Swap.
 */
public enum TipoDispositivo {
    TECLADO("Teclado", true),
    PANTALLA("Pantalla", true),
    DISCO_ARCHIVOS("Disco_Archivos", true),
    IMPRESORA("Impresora", true),
    PUERTO_RED("Puerto_Red", true),
    DISCO_SWAP("Disco_Swap", false);

    private final String nombreMostrado;
    private final boolean perifericoUsuario;

    TipoDispositivo(String nombreMostrado, boolean perifericoUsuario) {
        this.nombreMostrado = nombreMostrado;
        this.perifericoUsuario = perifericoUsuario;
    }

    public String getNombreMostrado() {
        return nombreMostrado;
    }

    public boolean esPerifericoUsuario() {
        return perifericoUsuario;
    }

    /**
     * Retorna únicamente los 5 periféricos destinados a syscalls programadas de E/S.
     */
    public static List<TipoDispositivo> dispositivosUsuario() {
        return Arrays.stream(values())
                .filter(TipoDispositivo::esPerifericoUsuario)
                .toList();
    }
}

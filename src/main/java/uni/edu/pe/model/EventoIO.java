package uni.edu.pe.model;

import java.util.Objects;

/**
 * Evento de E/S programado para un proceso de usuario en un tick específico de su ráfaga CPU.
 */
public final class EventoIO implements Comparable<EventoIO> {

    private final int tickDisparo;
    private final TipoDispositivo dispositivo;
    private final int duracionIo;
    private boolean ejecutado;

    public EventoIO(int tickDisparo, TipoDispositivo dispositivo, int duracionIo) {
        if (tickDisparo < 1) {
            throw new IllegalArgumentException("tickDisparo debe ser >= 1, recibido: " + tickDisparo);
        }
        Objects.requireNonNull(dispositivo, "dispositivo no puede ser null");
        if (!dispositivo.esPerifericoUsuario()) {
            throw new IllegalArgumentException(
                    "Los eventos programados de proceso solo pueden usar periféricos de usuario: " + dispositivo);
        }
        if (duracionIo < 1) {
            throw new IllegalArgumentException("duracionIo debe ser >= 1, recibido: " + duracionIo);
        }
        this.tickDisparo = tickDisparo;
        this.dispositivo = dispositivo;
        this.duracionIo = duracionIo;
        this.ejecutado = false;
    }

    public int getTickDisparo() {
        return tickDisparo;
    }

    public TipoDispositivo getDispositivo() {
        return dispositivo;
    }

    public int getDuracionIo() {
        return duracionIo;
    }

    public boolean isEjecutado() {
        return ejecutado;
    }

    public void marcarEjecutado() {
        this.ejecutado = true;
    }

    @Override
    public int compareTo(EventoIO otro) {
        return Integer.compare(this.tickDisparo, otro.tickDisparo);
    }

    @Override
    public String toString() {
        return String.format("%s@tick=%d(%dt)", dispositivo.getNombreMostrado(), tickDisparo, duracionIo);
    }
}

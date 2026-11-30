package uni.edu.pe.kernel;

import uni.edu.pe.model.TipoDispositivo;

import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * Controlador de un periférico individual con cola FIFO estricta.
 * En cada tick avanza 1 unidad el elemento al frente de la cola y genera una interrupción
 * IO_COMPLETE cuando su contador de latencia llega a 0.
 */
public final class DispositivoIO {

    private final TipoDispositivo tipo;
    private final LinkedList<SolicitudIO> cola = new LinkedList<>();

    public DispositivoIO(TipoDispositivo tipo) {
        this.tipo = Objects.requireNonNull(tipo, "tipo no puede ser null");
    }

    public void encolar(SolicitudIO solicitud) {
        Objects.requireNonNull(solicitud, "solicitud no puede ser null");
        if (solicitud.getDispositivo() != tipo) {
            throw new IllegalArgumentException(
                    "Solicitud para dispositivo " + solicitud.getDispositivo()
                            + " no coincide con controlador " + tipo);
        }
        cola.addLast(solicitud);
    }

    /**
     * Procesa 1 tick del elemento al frente de la cola FIFO.
     * Retorna la solicitud completada si su duración llegó a 0 (IO_COMPLETE), o null si sigue pendiente.
     */
    public SolicitudIO avanzarTick() {
        SolicitudIO frente = cola.peekFirst();
        if (frente == null) {
            return null;
        }
        if (frente.descontarTick()) {
            return cola.removeFirst();
        }
        return null;
    }

    public TipoDispositivo getTipo() {
        return tipo;
    }

    public boolean estaVacia() {
        return cola.isEmpty();
    }

    public int cantidadEnCola() {
        return cola.size();
    }

    public List<SolicitudIO> getColaSnapshot() {
        return List.copyOf(cola);
    }

    public void reiniciar() {
        cola.clear();
    }
}

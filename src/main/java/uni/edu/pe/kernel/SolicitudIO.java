package uni.edu.pe.kernel;

import uni.edu.pe.memory.ResultadoReemplazo;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;

import java.util.Objects;

/**
 * Representa una solicitud activa dentro de la cola FIFO de un controlador de E/S o Disco_Swap.
 */
public final class SolicitudIO {

    private final PCB proceso;
    private final TipoDispositivo dispositivo;
    private final int duracionTotal;
    private int ticksRestantes;
    private final Integer paginaSolicitada;
    private final Integer marcoReservado;
    private final ResultadoReemplazo resultadoReemplazo;

    private SolicitudIO(
            PCB proceso,
            TipoDispositivo dispositivo,
            int duracionTicks,
            Integer paginaSolicitada,
            Integer marcoReservado,
            ResultadoReemplazo resultadoReemplazo) {
        this.proceso = Objects.requireNonNull(proceso, "proceso no puede ser null");
        this.dispositivo = Objects.requireNonNull(dispositivo, "dispositivo no puede ser null");
        if (duracionTicks < 1) {
            throw new IllegalArgumentException("duracionTicks debe ser >= 1, recibido: " + duracionTicks);
        }
        this.duracionTotal = duracionTicks;
        this.ticksRestantes = duracionTicks;
        this.paginaSolicitada = paginaSolicitada;
        this.marcoReservado = marcoReservado;
        this.resultadoReemplazo = resultadoReemplazo;
    }

    public static SolicitudIO paraPerifericoUsuario(
            PCB proceso,
            TipoDispositivo dispositivo,
            int duracionTicks) {
        if (!dispositivo.esPerifericoUsuario()) {
            throw new IllegalArgumentException("Dispositivo debe ser periférico de usuario: " + dispositivo);
        }
        return new SolicitudIO(proceso, dispositivo, duracionTicks, null, null, null);
    }

    public static SolicitudIO paraSwapIn(
            PCB proceso,
            int duracionTicks,
            int paginaSolicitada,
            ResultadoReemplazo resultadoReemplazo) {
        Objects.requireNonNull(resultadoReemplazo, "resultadoReemplazo no puede ser null");
        return new SolicitudIO(
                proceso,
                TipoDispositivo.DISCO_SWAP,
                duracionTicks,
                paginaSolicitada,
                resultadoReemplazo.marcoAsignado(),
                resultadoReemplazo
        );
    }

    public boolean descontarTick() {
        if (ticksRestantes > 0) {
            ticksRestantes--;
        }
        return ticksRestantes == 0;
    }

    public boolean esSwapIn() {
        return dispositivo == TipoDispositivo.DISCO_SWAP;
    }

    public PCB getProceso() {
        return proceso;
    }

    public TipoDispositivo getDispositivo() {
        return dispositivo;
    }

    public int getDuracionTotal() {
        return duracionTotal;
    }

    public int getTicksRestantes() {
        return ticksRestantes;
    }

    public Integer getPaginaSolicitada() {
        return paginaSolicitada;
    }

    public Integer getMarcoReservado() {
        return marcoReservado;
    }

    public ResultadoReemplazo getResultadoReemplazo() {
        return resultadoReemplazo;
    }

    @Override
    public String toString() {
        if (esSwapIn()) {
            return String.format("P%d [pag %d] (%d ticks)",
                    proceso.getPid(), paginaSolicitada, ticksRestantes);
        }
        return String.format("P%d (%d ticks)", proceso.getPid(), ticksRestantes);
    }
}

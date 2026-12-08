package uni.edu.pe.kernel;

import uni.edu.pe.memory.ResultadoReemplazo;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.TipoDispositivo;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Administrador del subsistema de E/S y Disco_Swap.
 * Gestiona las 6 colas FIFO independientes (Teclado, Pantalla, Disco_Archivos, Impresora,
 * Puerto_Red y Disco_Swap) y emite la lista de interrupciones IO_COMPLETE generadas en cada tick.
 */
public final class IOManager {

    private final Map<TipoDispositivo, DispositivoIO> dispositivos = new EnumMap<>(TipoDispositivo.class);

    public IOManager() {
        for (TipoDispositivo tipo : TipoDispositivo.values()) {
            dispositivos.put(tipo, new DispositivoIO(tipo));
        }
    }

    public void encolarUsuario(PCB proceso, TipoDispositivo dispositivo, int duracionTicks) {
        SolicitudIO solicitud = SolicitudIO.paraPerifericoUsuario(proceso, dispositivo, duracionTicks);
        dispositivos.get(dispositivo).encolar(solicitud);
    }

    public void encolarSwapIn(
            PCB proceso,
            int duracionTicks,
            int paginaVirtual,
            ResultadoReemplazo resultadoReemplazo) {
        SolicitudIO solicitud = SolicitudIO.paraSwapIn(
                proceso, duracionTicks, paginaVirtual, resultadoReemplazo);
        dispositivos.get(TipoDispositivo.DISCO_SWAP).encolar(solicitud);
    }

    /**
     * Avanza 1 tick en los 5 controladores FIFO y retorna todas las interrupciones IO_COMPLETE
     * producidas en este tick.
     */
    public List<SolicitudIO> actualizarDispositivos() {
        List<SolicitudIO> interrupcionesCompletadas = new ArrayList<>();
        for (TipoDispositivo tipo : TipoDispositivo.values()) {
            SolicitudIO completada = dispositivos.get(tipo).avanzarTick();
            if (completada != null) {
                interrupcionesCompletadas.add(completada);
            }
        }
        return interrupcionesCompletadas;
    }

    public List<SolicitudIO> getColaSnapshot(TipoDispositivo tipo) {
        Objects.requireNonNull(tipo, "tipo no puede ser null");
        return dispositivos.get(tipo).getColaSnapshot();
    }

    public boolean hayProcesosBloqueados() {
        return dispositivos.values().stream().anyMatch(d -> !d.estaVacia());
    }

    public int totalEnColasIo() {
        return dispositivos.values().stream().mapToInt(DispositivoIO::cantidadEnCola).sum();
    }

    public void reiniciar() {
        dispositivos.values().forEach(DispositivoIO::reiniciar);
    }
}

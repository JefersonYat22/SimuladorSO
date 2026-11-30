package uni.edu.pe.memory;

import uni.edu.pe.hardware.MemoriaRAM;
import uni.edu.pe.model.PCB;
import uni.edu.pe.model.PageTableEntry;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Administra el espacio de paginación en disco (Disco_Swap), organizado en ranuras de 4 KB
 * con capacidad virtualmente ilimitada para respaldar todas las páginas de los procesos.
 */
public final class SwapManager {

    private record ClaveSwap(int pid, int paginaId) {}

    private final Map<ClaveSwap, SwapSlot> ranuras = new LinkedHashMap<>();
    private long totalSwapIns;
    private long totalSwapOuts;

    /**
     * Reserva en Swap una ranura de 4 KB por cada página virtual del proceso.
     */
    public void reservarProceso(PCB proceso) {
        Objects.requireNonNull(proceso, "proceso no puede ser null");
        int pid = proceso.getPid();
        for (PageTableEntry pte : proceso.getTablaPaginas()) {
            ClaveSwap clave = new ClaveSwap(pid, pte.getPaginaId());
            if (ranuras.containsKey(clave)) {
                throw new IllegalStateException(
                        "Ya existe reserva en Swap para PID " + pid + ", página " + pte.getPaginaId());
            }
            byte[] cargaInicial = crearFirmaPagina(pid, pte);
            ranuras.put(clave, new SwapSlot(pid, pte.getPaginaId(), pte.getTipoSegmento(), cargaInicial));
        }
    }

    private byte[] crearFirmaPagina(int pid, PageTableEntry pte) {
        byte[] buffer = new byte[MemoriaRAM.TAMANO_MARCO_BYTES];
        buffer[0] = (byte) (pid & 0xFF);
        buffer[1] = (byte) (pte.getPaginaId() & 0xFF);
        buffer[2] = (byte) (pte.getTipoSegmento().ordinal() & 0xFF);
        return buffer;
    }

    /**
     * Lee desde Swap la página de 4 KB requerida durante un Swap-in.
     */
    public byte[] leerPagina(int pid, int paginaId) {
        SwapSlot slot = obtenerRanura(pid, paginaId);
        totalSwapIns++;
        return slot.getDatos();
    }

    /**
     * Persiste en Swap el contenido actualizado de una página desalojada (Swap-out por dirty bit).
     */
    public void escribirPagina(int pid, int paginaId, byte[] datos) {
        SwapSlot slot = obtenerRanura(pid, paginaId);
        slot.setDatos(datos);
        totalSwapOuts++;
    }

    public boolean contienePagina(int pid, int paginaId) {
        return ranuras.containsKey(new ClaveSwap(pid, paginaId));
    }

    /**
     * Libera todas las ranuras de Swap pertenecientes al proceso indicado.
     */
    public int liberarProceso(int pid) {
        int liberadas = 0;
        var it = ranuras.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getKey().pid() == pid) {
                it.remove();
                liberadas++;
            }
        }
        return liberadas;
    }

    public void reiniciar() {
        ranuras.clear();
        totalSwapIns = 0L;
        totalSwapOuts = 0L;
    }

    public int getTotalPaginasEnSwap() {
        return ranuras.size();
    }

    public int getEspacioUsadoKb() {
        return ranuras.size() * PCB.TAMANO_PAGINA_KB;
    }

    public long getTotalSwapIns() {
        return totalSwapIns;
    }

    public long getTotalSwapOuts() {
        return totalSwapOuts;
    }

    private SwapSlot obtenerRanura(int pid, int paginaId) {
        SwapSlot slot = ranuras.get(new ClaveSwap(pid, paginaId));
        if (slot == null) {
            throw new IllegalStateException(
                    "No existe ranura en Swap para PID " + pid + ", página " + paginaId);
        }
        return slot;
    }
}

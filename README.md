# Simulador de Sistema Operativo — Memoria Virtual Paginada, MMU e Interrupciones

Simulador académico multitarea desarrollado en **Java 21** con interfaz gráfica **Swing + FlatLaf**, basado en una arquitectura de **núcleo monolítico modular** orientada a eventos discretos (**ticks**). Modela de forma integrada la planificación de CPU, traducción de direcciones en hardware (MMU), paginación por demanda pura, reemplazo global de marcos y atención de dispositivos de E/S mediante interrupciones.

---

## Tabla de Contenidos
1. [Arquitectura General del Sistema](#1-arquitectura-general-del-sistema)
2. [Especificaciones de Hardware Simulado](#2-especificaciones-de-hardware-simulado)
3. [Modelo de Procesos, Segmentación y Tabla de Páginas (PCB / PTE)](#3-modelo-de-procesos-segmentación-y-tabla-de-páginas-pcb--pte)
4. [Políticas de Memoria Virtual, Localidad 80/20 y Reemplazo Global](#4-políticas-de-memoria-virtual-localidad-8020-y-reemplazo-global)
5. [Planificación de CPU y Cambio de Contexto](#5-planificación-de-cpu-y-cambio-de-contexto)
6. [Subsistema de E/S, Interrupciones, Abortos y Terminación](#6-subsistema-de-es-interrupciones-abortos-y-terminación)
7. [Generación de Procesos y Parámetros por Defecto](#7-generación-de-procesos-y-parámetros-por-defecto)
8. [Interfaz Gráfica (5 Paneles) y Métricas en Tiempo Real](#8-interfaz-gráfica-5-paneles-y-métricas-en-tiempo-real)
9. [Estructura del Código Fuente y Pruebas](#9-estructura-del-código-fuente-y-pruebas)
10. [Manual de Instalación y Uso](#10-manual-de-instalación-y-uso)
11. [Verificación Automatizada y Deuda Técnica Conocida](#11-verificación-automatizada-y-deuda-técnica-conocida)

---

## 1. Arquitectura General del Sistema

El núcleo opera de forma síncrona mediante llamadas discretas tick a tick (`MotorSO.tick()`). En cada tick se respeta la siguiente secuencia de ejecución:

1. **Admisión de largo plazo (`Job Scheduler` + `Memory Manager`):** los procesos en estado `NUEVO` reservan su espacio virtual en `Disco_Swap`, inicializan su tabla de páginas ausentes y pasan a `LISTO` con **0 marcos en RAM** (*Pure Demand Paging*).
2. **Avance de controladores de E/S y `Disco_Swap` (`IOManager`):** cada uno de los `5` dispositivos descuenta `1` tick al elemento al frente de su cola FIFO. Al llegar a `0`, levanta la interrupción **`IO_COMPLETE`**:
   - Si proviene de `Disco_Swap`, el `MemoryManager` completa el *Swap-in* escribiendo los `4 KB` en el marco reservado de RAM y activando `V = 1` en la PTE.
   - El proceso atendido pasa de `BLOQUEADO` a `LISTO` y vuelve a la Cola de Listos.
3. **Re-planificación y Despacho (`CPUScheduler` + `Dispatcher`):**
   - Si hubo despertares (o nuevas admisiones) y el algoritmo activo es apropiativo por llegada (`SRTF` o `Prioridades Apropiativo`), se evalúa el desalojo inmediato del proceso en CPU.
   - Si la CPU está libre, el `Dispatcher` selecciona al siguiente proceso de la Cola de Listos, carga su `PC` y `quantum` en `CPU`, y apunta el registro `PTBR` de la `MMU` a su Tabla de Páginas.
   - Los procesos que permanecen esperando en `LISTO` incrementan `tiempoEspera += 1`.
4. **Ciclo de CPU + MMU (`1 Tick = 1 Instrucción / Acceso a Memoria`):**
   - Si la CPU queda ociosa (`activo == null`), contabiliza un tick libre (`Idle / PID 0`).
   - Si hay un proceso ejecutando, se determina al vuelo la dirección lógica a traducir, la `MMU` valida límites y consulta su PTE, atendiendo *Page Hit* o *Page Fault* según el bit de validez `V`.
5. **Reloj periódico NRU:** cuando la política de reemplazo activa es `NRU` y se cumple el intervalo de reloj (`tickActual % intervaloLimpiezaNruTicks == 0`, por defecto cada `10` ticks), se reinicia a `0` el bit de referencia `R` de todas las páginas de usuario residentes en los marcos `4..255`.

---

## 2. Especificaciones de Hardware Simulado

### 2.1. Memoria RAM Física (`MemoriaRAM`)
| Parámetro | Valor implementado |
| :--- | :--- |
| **Tamaño total de RAM** | `1 MB` = `1,024 KB` = `1,048,576 bytes` |
| **Tamaño de marco (frame)** | `4 KB` = `4,096 bytes` |
| **Cantidad total de marcos** | `256` marcos físicos (indexados de `0` a `255`) |
| **Rango de direcciones físicas** | `0x00000` a `0xFFFFF` (`20 bits` reales de direccionamiento) |
| **Marcos reservados del Kernel** | Marcos `0` al `3` (`4` marcos = `16 KB`) permanentes para `PID 0` y `PID 1` |
| **Piscina de marcos para usuario** | Marcos `4` al `255` (`252` marcos = `1,008 KB`), compartidos globalmente sin cuota por proceso |
| **Estructura de control en Kernel** | **Mapa de bits (Bitmap) de `256` posiciones** (`0` = libre, `1` = ocupado con asociación a `PID`, `PTE` y estado de marco) |

Estados posibles de cada marco en `MemoryManager` (`EstadoMarco`):
- `LIBRE`: marco disponible (`bitmap = 0`).
- `KERNEL`: marco fijo (`0..3`) perteneciente a `PID 0` o `PID 1`; nunca sufre fallos ni es desalojable.
- `RESERVADO_SWAP_IN`: marco (`4..255`) asignado durante una transferencia en curso desde `Disco_Swap`; protegido para no ser elegido como víctima antes de completar el `IO_COMPLETE`.
- `OCUPADO`: marco residente activo de un proceso de usuario (`4..255`), elegible por las políticas de reemplazo global.

### 2.2. Unidad de Manejo de Memoria (`MMU`)
La `MMU` se interpone síncronamente entre la `CPU` y la `MemoriaRAM` sin administrar políticas de reemplazo:
- Mantiene el registro **`PTBR`** (*Page Table Base Register*) con la referencia a la Tabla de Páginas del proceso en ejecución.
- Recibe una dirección lógica/virtual (`pcVirtual` o dirección de datos) de 32 bits y aplica aritmética de `4 KB`:
  - $\text{Página Virtual } (p) = \lfloor \text{Dirección Virtual} / 4096 \rfloor$
  - $\text{Desplazamiento / Offset } (d) = \text{Dirección Virtual} \pmod{4096}$
- **Protección de límites:** si la dirección es negativa o $p \ge \text{totalPáginas}$, dispara `ViolacionSegmentacionException`.
- **Consulta de la PTE:**
  - Si `presente == false` (bit $V/i = 0$): aborta la instrucción actual sin avanzar el `PC` ni descontar el `burst` y lanza `PageFaultException(p)`.
  - Si `presente == true` (bit $V/i = 1$): actualiza `referenciado = true` (`R = 1`), `timestampUltimoAcceso = tickActual` y, si fue escritura, activa `modificado = true` (`M = 1`). Calcula la dirección física real:
    - $\text{Dirección Física} = (\text{marco\_id} \times 4096) + d$
  - Emite `ResultadoTraduccionMMU` con el desglose para la CPU y el panel visual.

### 2.3. CPU (`CPU`) y Swap (`SwapManager`)
- **CPU:** maneja `procesoActivo`, `pcVirtual` (inicia en `0x0000`), `quantumRestante` (`quantum_timer`), contadores de ticks totales/ocupados y último evento `MMU`. Cada instrucción equivale a `4 bytes` (`TAMANO_INSTRUCCION_BYTES = 4`).
- **Espacio de Swap (`Disco_Swap`):** gestionado por `SwapManager` en ranuras lógicas de `4 KB` (`SwapSlot`) indexadas por `(pid, paginaId)` con capacidad virtualmente ilimitada para respaldar todas las páginas virtuales de los procesos admitidos y persistir páginas sucias al ocurrir *Swap-out*.

---

## 3. Modelo de Procesos, Segmentación y Tabla de Páginas (PCB / PTE)

### 3.1. Máquina Estricta de 5 Estados (`EstadoProceso`)
Las transiciones están validadas estrictamente en `PCB.transicionarA(...)`:

```text
          [Job Scheduler + Memory Manager: 0 marcos en RAM]
  NUEVO ──────────────────────────────────────────────────────► LISTO
                                                                ▲   │
             [IO_COMPLETE: fin de E/S o fin de Swap-in]         │   │ [CPU Scheduler + Dispatcher]
            ┌───────────────────────────────────────────────────┘   ▼
        BLOQUEADO ◄──────────────────────────────────────────── EJECUTANDO ───► TERMINADO
             ▲        [Page Fault o Syscall de E/S]                 │           (Burst = 0,
             │                                                      │            Fin de TEXT o
             └────────[Fin de Quantum / Apropiación SRTF o Prio]────┘            Abort 0.5%)
```

- Transiciones permitidas: `NUEVO -> LISTO`, `LISTO -> EJECUTANDO`, `EJECUTANDO -> LISTO`, `EJECUTANDO -> BLOQUEADO`, `EJECUTANDO -> TERMINADO`, `BLOQUEADO -> LISTO`.
- `TERMINADO` es estado absorbente; cualquier transición inválida lanza `IllegalStateException`.

### 3.2. Segmentación Lógica por Proceso (`PCB` + `TipoSegmento`)
Cada proceso separa sus tres segmentos en páginas virtuales independientes de `4 KB` (una página jamás mezcla contenido de dos segmentos distintos):

1. **`TEXT` (código ejecutable):**
   - $\text{tamTextKB} = \text{tamañoEjecutableKB}$
   - $\text{numPáginasText} = \lceil \text{tamTextKB} / 4.0 \rceil$
2. **`DATA` (variables globales/estáticas):**
   - $\text{tamDataKB} = \lceil \text{tamañoEjecutableKB} \times (\text{pctData} / 100.0) \rceil$
   - $\text{numPáginasData} = \lceil \text{tamDataKB} / 4.0 \rceil$
3. **`STACK_HEAP` (pila de llamadas y memoria dinámica):**
   - $\text{tamStackHeapKB} = \lceil \text{tamañoEjecutableKB} \times (\text{pctStackHeap} / 100.0) \rceil$
   - $\text{numPáginasStackHeap} = \lceil \text{tamStackHeapKB} / 4.0 \rceil$
4. **Totales:**
   - $\text{tamTotalVirtualKB} = \text{tamTextKB} + \text{tamDataKB} + \text{tamStackHeapKB}$
   - $\text{totalPáginas} = \text{numPáginasText} + \text{numPáginasData} + \text{numPáginasStackHeap}$

**Ejemplo (ejecutable de `100 KB` con `20% DATA` y `30% STACK_HEAP`):**
- `TEXT` = `100 KB` (`25` páginas, IDs `0..24`), `DATA` = `20 KB` (`5` páginas, IDs `25..29`), `STACK_HEAP` = `30 KB` (`8` páginas, IDs `30..37`) $\rightarrow$ `38` páginas (`150 KB` virtuales).

### 3.3. Entrada de Tabla de Páginas (`PageTableEntry`)
Cada página virtual `0 .. totalPaginas - 1` almacena:
- `paginaId`: índice virtual dentro del proceso.
- `tipoSegmento`: `TEXT`, `DATA` o `STACK_HEAP`.
- `presente`: Bit de validez $V/i$ (`true` en RAM, `false` en Swap).
- `marcoId`: número de marco físico en RAM (`0..255`) o `null` si está en Swap.
- `modificado`: Bit $M$ (*Dirty bit*), activado al escribir con éxito en RAM.
- `referenciado`: Bit $R$ (*Reference bit*), usado por `Segunda Oportunidad` y `NRU`.
- `timestampLlegadaRam`: tick de ingreso/reciclaje en RAM (usado por `FIFO` y `Segunda Oportunidad`).
- `timestampUltimoAcceso`: tick de último acceso en la `MMU` (usado por `LRU`).

---

## 4. Políticas de Memoria Virtual, Localidad 80/20 y Reemplazo Global

### 4.1. Admisión: Paginación por Demanda Pura (*Pure Demand Paging*)
- **Procesos del Sistema Operativo (arranque):**
  - `PID 0 (Idle / System)`: `8 KB` (`2` páginas `TEXT`, `0% DATA`, `0% STACK_HEAP`), fijado en marcos `0` y `1`.
  - `PID 1 (Init / Core)`: `8 KB` (`2` páginas `TEXT`, `0% DATA`, `0% STACK_HEAP`), fijado en marcos `2` y `3`.
  - Ambos nacen con `V = 1` desde el arranque del sistema y están bloqueados contra desalojos o liberación.
- **Procesos de Usuario:**
  - Al pasar `NUEVO -> LISTO`, todas sus páginas se respaldan en `SwapManager`, sus PTEs quedan en `presente = false`, `marcoId = null` y ocupan **`0` marcos en RAM**.
  - En el **primer tick** de CPU (`accesosMemoria == 0`), el proceso intenta acceder obligatoriamente a `pcVirtual = 0x0000` (página `0`), disparando un **Page Fault inmediato** y entrando a `Disco_Swap`.

> **Nota teórica sobre asignación:** Los algoritmos de asignación contigua (*First Fit*, *Best Fit*, *Worst Fit*) no intervienen en este sistema porque toda la RAM y el Swap están paginados en bloques fijos idénticos de `4 KB`, eliminando la fragmentación externa. Se emplea una política de asignación dinámica global sobre la piscina `4..255`.

### 4.2. Cálculo al Vuelo y Localidad de Referencia (Regla 80/20)
Las direcciones no se pre-calculan al crear el proceso; se generan **al vuelo en cada tick** durante `MotorSO.determinarAccesoMemoria(...)`:
- **Primer acceso absoluto (`0x0000`):** lectura de la página `0` en `TEXT`.
- **Reintento tras *Page Fault*:** si la instrucción o acceso anterior falló (incluyendo fallos en `DATA` o `STACK_HEAP`), `MotorSO` conserva pendiente esa operación exacta (`accesosPendientes`) sin avanzar el `PC` ni consumir `burst`; cuando el proceso regresa `BLOQUEADO -> LISTO -> EJECUTANDO`, vuelve a ejecutar exactamente esa dirección ya cargada en RAM.
- **En ticks siguientes (sin pendiente):**
  - **80% de probabilidad (`Localidad secuencial`):** lee la instrucción actual `pcVirtual` en `TEXT` y, tras el *Page Hit*, avanza `PC = PC + 4`.
  - **20% de probabilidad (`Saltos y accesos a datos`):**
    - `50%` del `20%` (`10%` total): **JUMP** aleatorio alineado a `4 bytes` dentro del rango lógico `TEXT` (`0 .. tamTextKb * 1024 - 4`) como lectura; tras el *Page Hit*, continúa en `destino + 4`.
    - `25%` del `20%` (`5%` total): acceso aleatorio dentro del segmento lógico **`DATA`** con `50%` probabilidad de lectura (`escritura = false`) y `50%` de escritura (`escritura = true`, activando `M = 1`), avanzando `PC = PC + 4` tras completar la operación.
    - `25%` del `20%` (`5%` total): acceso aleatorio dentro del segmento lógico **`STACK_HEAP`** (simulando llamadas/pila/heap) con `50%` lectura y `50%` escritura (`M = 1`), avanzando `PC = PC + 4`.

### 4.3. Atención de *Page Fault* y *Swap-out* (`MemoryManager`)
1. El proceso en CPU pasa a `BLOQUEADO`, incrementa `pageFaults += 1`, libera inmediatamente la `CPU` y la `MMU`, y el `Dispatcher` puede entregar la CPU al siguiente proceso de la Cola de Listos sin bloquear el sistema.
2. El proceso se encola en `Disco_Swap` (`duracionDiscoSwap` = `5` ticks por defecto, configurable de `1` a `20`).
3. El `MemoryManager` prepara el marco (`prepararMarcoParaPageFault`):
   - Si hay algún marco libre en `4..255`, lo reserva en estado `RESERVADO_SWAP_IN`.
   - Si los `252` marcos de usuario están llenos (`256/256` totales ocupados), selecciona una víctima global elegible (`OCUPADO` en `4..255`), realiza **Swap-out** hacia `SwapManager` si `modificado == true` (`M = 1`), marca la PTE de la víctima como ausente (`V = 0`, `marcoId = null`), limpia el marco y lo reserva en `RESERVADO_SWAP_IN`.
4. Al completarse los ticks de `Disco_Swap`, se emite `IO_COMPLETE` y `completarSwapIn(...)` escribe la página en RAM y actualiza la PTE con `V = 1`, `R = 1` y las marcas temporales del tick actual.

### 4.4. Políticas de Reemplazo Global (`AlgoritmoReemplazo`)
Todas actúan globalmente sobre los marcos activos de usuario (`4..255`), protegiendo siempre `0..3`:

| Política | Criterio de selección de víctima |
| :--- | :--- |
| **`FIFO`** | Desaloja la página con menor `timestampLlegadaRam` (más antigua en RAM). |
| **`Segunda Oportunidad`** | Recorre los marcos en orden FIFO. Si `bit_R == 1`, le da segunda oportunidad (`bit_R = 0`, actualiza `timestampLlegadaRam = tickActual` y pasa al final de la cola); si `bit_R == 0`, la desaloja. |
| **`NRU`** *(Not Recently Used)* | Agrupa los marcos en 4 clases: **Clase 0** (`R=0, M=0`), **Clase 1** (`R=0, M=1`), **Clase 2** (`R=1, M=0`), **Clase 3** (`R=1, M=1`), y elige al azar un marco de la clase no vacía de menor numeración. Limpia `bit_R = 0` periódicamente cada `10` ticks por defecto. |
| **`LRU`** | Desaloja la página con menor `timestampUltimoAcceso` (actualizado en la `MMU` en cada *Page Hit*). |

---

## 5. Planificación de CPU y Cambio de Contexto

El planificador de corto plazo (`CPUScheduler` + `AlgoritmoPlanificacion`) soporta **6 modalidades** seleccionables en vivo:

| Algoritmo | Tipo | Regla de selección / desalojo |
| :--- | :--- | :--- |
| **`FCFS`** | No apropiativo | Cola FIFO estricta según orden de llegada a `LISTO`. |
| **`SJF`** | No apropiativo | Selecciona el proceso con menor `burstRestante` (desempate FIFO); no desaloja una vez en CPU. |
| **`SRTF`** | Apropiativo | Si llega o despierta un proceso en `LISTO` con `burstRestante` estrictamente menor al activo en CPU, desaloja al actual a `LISTO`. |
| **`Round Robin`** | Apropiativo por tiempo | Usa un `Quantum` parametrizable (`1..25`, defecto `4`). Cada tick exitoso decrementa `quantumRestante`; al llegar a `0`, desaloja al final de `LISTO`. Si sale antes por bloqueo, su quantum se reinicia en su próxima entrada a CPU. |
| **`Prioridades (No apropiativo)`** | No apropiativo | Selecciona al proceso con mayor prioridad (`1` = máxima, `5` = mínima; desempate FIFO) al quedar libre la CPU. |
| **`Prioridades (Apropiativo)`** | Apropiativo | Si entra o despierta un proceso con menor valor numérico de prioridad que el actual en CPU, realiza apropiación inmediata. |

El **`Dispatcher`** ejecuta el cambio de contexto sincronizado: guarda `pcVirtual` en el `PCB` saliente, limpia o carga el `PTBR` de la `MMU`, registra `tiempoInicio` la primera vez que entra a CPU y contabiliza `totalCambiosContexto`.

---

## 6. Subsistema de E/S, Interrupciones, Abortos y Terminación

### 6.1. Los 5 Dispositivos con Colas FIFO (`IOManager` / `DispositivoIO`)
- **Periféricos de usuario (4):** `Teclado`, `Pantalla`, `Disco_Archivos`, `Impresora`.
- **Dispositivo de memoria virtual (1):** `Disco_Swap`.
- Cada dispositivo atiende estrictamente por orden FIFO al proceso situado al frente de su cola, descontando `1` tick por ciclo de reloj del sistema hasta levantar `IO_COMPLETE`.

### 6.2. Abortos (`0.5%`) y Formas de Terminación (`TERMINADO`)
Cada *Page Hit* exitoso en CPU evalúa primero si ocurre un fallo fatal de software y luego consume `1` tick útil de ráfaga:
1. **Terminación normal por burst completo:** `burstRestante == 0` (`"Completado (burst 100%)"`).
2. **Terminación normal por fin del segmento `TEXT`:** si un salto (`JUMP`) o el avance secuencial ejecuta la última instrucción lógica de `TEXT` (`pc + 4 >= tamTextKb * 1024`), el proceso concluye limpiamente (`"Fin del segmento TEXT (última instrucción alcanzada)"`).
3. **Aborto fatal (`0.5%`):** en cada tick con *Page Hit* en CPU existe probabilidad `0.005` (`random() < 0.005`) de provocar una excepción fatal (`SIGSEGV`, `SIGILL` o excepción aritmética/protección), pasando directo a `TERMINADO` con bandera `abortadoPorError = true` y registrándose en consola y métricas.

En los 3 escenarios, `MemoryManager.liberarMemoriaProceso(...)` limpia los marcos ocupados en `4..255`, restablece el bitmap a `0` y libera todas las ranuras en `SwapManager`.

---

## 7. Generación de Procesos y Parámetros por Defecto

Implementado en `GeneradorProcesos`:

| Parámetro | Lote Automático (`20` procesos) | Creación Manual (`DialogoCrearProceso`) |
| :--- | :--- | :--- |
| **PID asignado** | Consecutivo desde `PID 2` (`0` y `1` reservados SO) | Consecutivo desde `siguientePidUsuario` |
| **Burst Time (ticks CPU)** | Aleatorio `10` a `50` | Editable `1` a `200` (defecto `25`) |
| **Tamaño Ejecutable (`TEXT`)** | Aleatorio `20` a `160` KB | Editable `4` a `1024` KB (defecto `64` KB, paso `4`) |
| **`% DATA`** | Aleatorio `10%` a `30%` | Editable `0%` a `100%` (defecto `20%`) |
| **`% STACK_HEAP`** | Aleatorio `15%` a `35%` | Editable `0%` a `100%` (defecto `25%`) |
| **Prioridad** | Aleatorio `1` (alta) a `5` (baja) | Editable `1` a `5` (defecto `2`) |
| **Eventos de E/S programados** | `5` a `20` eventos distribuidos en `[1 .. burst - 1]` | Opcional (check activo por defecto: `5..20`) |
| **Duración por evento de E/S** | Aleatorio `5` a `20` ticks en uno de los 4 periféricos | Aleatorio `5` a `20` ticks |

**Parámetros globales por defecto del motor (`MotorSO`):**
- Algoritmo CPU inicial: `Round Robin`, `Quantum = 4` (configurable de `1` a `25`).
- Reemplazo global inicial: `LRU`.
- Latencia de `Disco_Swap`: `5` ticks (configurable de `1` a `20`).
- Probabilidad de localidad secuencial: `0.80` (`80%` secuencial / `20%` salto o datos).
- Probabilidad de aborto por tick en CPU: `0.005` (`0.5%`).
- Intervalo de limpieza del bit `R` en `NRU`: `10` ticks (`intervaloLimpiezaNruTicks = 10`).

---

## 8. Interfaz Gráfica (5 Paneles) y Métricas en Tiempo Real

La ventana principal (`VentanaPrincipal`, tema oscuro `FlatDarkLaf`) organiza la visualización en 5 paneles:

1. **Panel 1 — Control y Estados (`PanelControlEstados`):**
   - Botones de proceso: `Generar 20`, `Crear Manual`, `Encolar a NUEVO`.
   - Botones de simulación: `Iniciar / Pausar`, `Paso a Paso`, `Reiniciar`. *(Nota de UX: si se pulsa `Iniciar` o `Paso a Paso` teniendo procesos recién creados en bandeja, se encolan automáticamente a `NUEVO`).*
   - Selectores en vivo: `Algoritmo CPU`, `Reemplazo Global`, `Quantum (RR)`, `Swap (ticks)` y `Velocidad` (`x0.5` = 600 ms, `x1` = 300 ms, `x2` = 150 ms, `x5` = 60 ms, `x10` = 25 ms, `Máx` = 5 ms).
   - Contadores en vivo de `Tick`, `Context Switches`, `Bandeja` y los `5` estados (`NUEVO`, `LISTO`, `EJEC`, `BLOQ`, `TERM`).
2. **Panel 2 — Matriz de RAM Física (`PanelMatrizRAM`):**
   - Cuadrícula interactiva `16 × 16` (`256` marcos `0..255`): rojo para Kernel `0..3`, gris para libres, borde ámbar en tránsito `RESERVADO_SWAP_IN` (`⟳PID`) o páginas modificadas (`Dirty`), y color único determinista por `PID`.
   - Tooltip al pasar el mouse con rango hexadecimal físico, estado, PID/nombre, página virtual, segmento, bits `V/M/R` y timestamps FIFO/LRU.
3. **Panel 3 — CPU, Traductor MMU y Consola (`PanelCpuYMmu`):**
   - Muestra proceso activo en CPU, `PC` virtual, `quantumRestante`, `%` de uso de CPU y la traducción paso a paso de la MMU (`Dirección Virtual`, `p`, `d`, `Segmento`, `Bit V` Hit/Fault, `Marco Físico` y `Dirección Física`).
   - Consola cronológica con los eventos del sistema (`[Tick X]`), incluyendo si cada *Page Hit* o *Page Fault* correspondió a **`[LECTURA]`** o **`[ESCRITURA -> M=1]`** (y detalle de reemplazos/Swap-out).
4. **Panel 4 — Dispositivos de E/S, `Disco_Swap` y Cola de Listos (`PanelDispositivosIO`):**
   - Visualiza en tiempo real la `Cola de Listos` y las `5` colas FIFO (`Disco_Swap`, `Teclado`, `Pantalla`, `Disco_Archivos`, `Impresora`) con los ticks restantes del proceso y totales históricos de `Swap-in`, `Swap-out (Dirty)` y páginas en Swap.
5. **Panel 5 — Tabla de Procesos y Métricas Globales (`PanelTablaProcesos`):**
   - Muestra `PID`, `Nombre`, `Estado` (`KERNEL` / `NUEVO` / `LISTO` / `EJECUTANDO` / `BLOQUEADO` / `TERMINADO` / `ABORTADO`), `Prioridad`, `Burst`, `%CPU`, `RAM/Págs`, `P.Faults`, `Espera`, `Turnaround` y `Detalle/Motivo`.
   - Tarjetas superiores en tiempo real (`MetricasSistema`): **Tiempo de espera medio**, **Turnaround medio**, **Tasa global de fallos de página (`%` y razón `faults/accesos`)** y conteo de **Terminados / Abortados**.

---

## 9. Estructura del Código Fuente y Pruebas

El proyecto consta de **37 clases fuente** en `src/main/java/uni/edu/pe/` y **6 suites de pruebas** (`29` casos JUnit 5) en `src/test/java/uni/edu/pe/`:

```text
SimuladorSO/
├── pom.xml                                  # Maven (Java 21, FlatLaf 3.5.4, JUnit 5.11.0, Shade 3.5.3)
├── dist/SimuladorSO/                        # Carpeta portable generada (SimuladorSO.exe + app + runtime)
└── src/
    ├── main/java/uni/edu/pe/
    │   ├── Main.java                        # Arranque FlatDarkLaf y VentanaPrincipal
    │   ├── model/                           # Modelo PCB, PTE, estados, segmentos y eventos E/S
    │   │   ├── EstadoProceso.java
    │   │   ├── EventoIO.java
    │   │   ├── PCB.java
    │   │   ├── PageTableEntry.java
    │   │   ├── TipoDispositivo.java
    │   │   └── TipoSegmento.java
    │   ├── hardware/                        # Hardware simulado: RAM 1MB, MMU y CPU
    │   │   ├── CPU.java
    │   │   ├── MMU.java
    │   │   ├── MemoriaRAM.java
    │   │   ├── PageFaultException.java
    │   │   ├── ResultadoTraduccionMMU.java
    │   │   └── ViolacionSegmentacionException.java
    │   ├── memory/                          # Memoria virtual, Bitmap 256, Swap y Reemplazo Global
    │   │   ├── AlgoritmoReemplazo.java
    │   │   ├── EstadoMarco.java
    │   │   ├── MarcoInfo.java
    │   │   ├── MemoryManager.java
    │   │   ├── ResultadoReemplazo.java
    │   │   ├── SwapManager.java
    │   │   └── SwapSlot.java
    │   ├── scheduler/                       # Planificadores CPU y Cambio de Contexto
    │   │   ├── AlgoritmoPlanificacion.java
    │   │   ├── CPUScheduler.java
    │   │   └── Dispatcher.java
    │   ├── kernel/                          # Motor por ticks, Generador, IO y Métricas
    │   │   ├── DispositivoIO.java
    │   │   ├── GeneradorProcesos.java
    │   │   ├── IOManager.java
    │   │   ├── MetricasSistema.java
    │   │   ├── MotorSO.java
    │   │   └── SolicitudIO.java
    │   └── gui/                             # Interfaz Swing de los 5 paneles + diálogo manual
    │       ├── DialogoCrearProceso.java
    │       ├── PaletaColoresSO.java
    │       ├── PanelControlEstados.java
    │       ├── PanelCpuYMmu.java
    │       ├── PanelDispositivosIO.java
    │       ├── PanelMatrizRAM.java
    │       ├── PanelTablaProcesos.java
    │       └── VentanaPrincipal.java
    └── test/java/uni/edu/pe/                # Suites JUnit 5 (29 pruebas)
        ├── hardware/MemoriaRamYMmuTest.java
        ├── kernel/GeneradorProcesosTest.java
        ├── kernel/MotorSOTest.java
        ├── memory/MemoryManagerTest.java
        ├── model/PCBTest.java
        └── scheduler/CPUSchedulerYDispatcherTest.java
```

---

## 10. Manual de Instalación y Uso

### 10.1. Opciones de Ejecución

- **Opción A — Ejecutable Portable Windows (Recomendada para usuario final / docente):**
  No requiere instalar Java ni compilador.
  1. Descomprimir la carpeta portable `SimuladorSO/` (contiene `SimuladorSO.exe`, `app/` y `runtime/`).
  2. Mantener el `.exe` junto a sus subcarpetas `app/` y `runtime/` y ejecutar **`SimuladorSO.exe`** con doble clic.

- **Opción B — Archivo `.jar` ejecutable (Requiere JRE/JDK 21):**
  ```powershell
  java -jar target\SimuladorSO-1.0-SNAPSHOT.jar
  ```

- **Opción C — Compilar desde el código fuente (IntelliJ IDEA o Maven + JDK 21):**
  ```powershell
  # Compilar, ejecutar las 29 pruebas JUnit 5 y generar el .jar sombreado:
  mvn clean package
  ```

### 10.2. Regenerar el Ejecutable Portable (`jpackage` en JDK 21)
Desde PowerShell en la raíz del proyecto tras ejecutar `mvn clean package`:

```powershell
New-Item -ItemType Directory -Force -Path "target\jpackage-input", "dist" | Out-Null
Copy-Item "target\SimuladorSO-1.0-SNAPSHOT.jar" "target\jpackage-input\" -Force
if (Test-Path "dist\SimuladorSO") { Remove-Item "dist\SimuladorSO" -Recurse -Force }

jpackage --type app-image `
  --name SimuladorSO `
  --app-version 1.0.0 `
  --vendor "UNI-SO" `
  --input "target\jpackage-input" `
  --main-jar SimuladorSO-1.0-SNAPSHOT.jar `
  --main-class uni.edu.pe.Main `
  --add-modules java.base,java.desktop,java.logging `
  --dest "dist"

Remove-Item "target\jpackage-input" -Recurse -Force
```

### 10.3. Flujo Básico de Uso en la Interfaz
1. Al abrir la aplicación, los marcos **`0..3`** de la matriz RAM aparecen ocupados en rojo por el Kernel (`PID 0` y `PID 1`).
2. Pulsa **`Generar 20`** para crear un lote aleatorio controlado (o **`Crear Manual`** para definir parámetros propios).
3. Pulsa **`Encolar a NUEVO`** y luego **`Paso a Paso`** (para inspeccionar tick a tick los fallos de página iniciales en la pág. `0` y traducciones MMU) o **`Iniciar`** para ejecución continua.
4. Alterna en cualquier momento el **Algoritmo CPU**, el **Reemplazo Global** (`FIFO`, `Segunda Oportunidad`, `NRU`, `LRU`), el **Quantum** y la **Velocidad**; para ver reemplazos globales frecuentes en pantalla, puedes crear procesos manuales de mayor tamaño (`400–800 KB`) o encolar varios lotes seguidos hasta ocupar los `252` marcos de usuario.

---

## 11. Verificación Automatizada y Deuda Técnica Conocida

- **Suite de pruebas verificada (`mvn clean package`):** `37` clases fuente y `6` clases de prueba compiladas con Java 21; **`29` pruebas ejecutadas, `0` fallos, `0` errores, `0` omitidas** (`MemoriaRamYMmuTest`: 3, `GeneradorProcesosTest`: 3, `MotorSOTest`: 8, `MemoryManagerTest`: 7, `PCBTest`: 4, `CPUSchedulerYDispatcherTest`: 4).
- **Empaquetado portable:** `SimuladorSO.exe` (`dist/SimuladorSO/`, `74.99 MB`) probado en arranque sin errores.
- **Deuda técnica registrada (por revisar posteriormente):**
  1. Si se crea un proceso **manual** con **`0% DATA` o `0% STACK_HEAP`**, el respaldo hacia `TEXT` en `MotorSO.direccionAleatoriaConFallback(...)` conserva el sorteo de escritura/lectura; en el lote estándar de 20 procesos (`DATA >= 10%`, `STACK_HEAP >= 15%`) no ocurre, y `TEXT` permanece siempre con `M = 0`.
  2. La operación de escritura (`M = 1`) actualiza los bits de la `PTE` en la `MMU` y ejecuta *Swap-out* real de los 4 KB de `MemoriaRAM` hacia `SwapManager`, sin modificar bytes simbólicos internos dentro del marco durante la instrucción.
  3. Densidad de E/S en el lote aleatorio (`5..20` eventos sobre `10..50` ticks de burst): cumple estrictamente los parámetros base del diseño, aunque produce bloqueos frecuentes cada `~1.5` a `~2.5` ticks útiles.

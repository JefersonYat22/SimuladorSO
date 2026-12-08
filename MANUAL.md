# Manual de Instalación, Compilación y Uso — Simulador SO (Memoria Virtual, MMU e Interrupciones)

Este documento integra en **Parte 1** la guía completa de instalación, portabilidad y compilación (tanto mediante el **ejecutable autocontenido `.exe` sin usar IDE ni terminal**, como **compilando desde el código fuente en IntelliJ IDEA / Maven / GitHub con JDK 21**), y en **Parte 2** el manual detallado de uso de los 5 paneles del simulador.

---

# PARTE 1: Manual de Instalación, Portabilidad y Compilación

Existen **dos modalidades independientes** para ejecutar y evaluar el proyecto:
- **OPCIÓN 1 (Ejecución directa `.exe` — SIN editor de código, SIN terminal y SIN instalar compilador):** para abrir y probar el simulador de inmediato en Windows 10/11 (64 bits).
- **OPCIÓN 2 (Desde código fuente `src` + `pom.xml` o `git clone` — CON editor/IDE IntelliJ IDEA y compilador JDK 21):** para inspeccionar las 38 clases, modificar código, descargar dependencias de Maven, compilar desde cero con `javac 21` y ejecutar las 29 pruebas unitarias.

## 1.1. ¿A qué nos referimos con «Software Portable» y por qué la Opción 1 no pide compilador?

1. **Portabilidad multiplataforma de Java:** el código fuente (`.java`) y el bytecode (`.jar`) pueden compilarse y ejecutarse en Windows, Linux o macOS teniendo instalado un **JDK/JRE 21** (ver **Opción 2**).
2. **Aplicación «Portable» / Autocontenida para Windows (*Self-Contained App Image*):** el paquete `SimuladorSO` de la Opción 1 fue construido con las herramientas oficiales del **JDK 21 (`jdeps`, `jlink` y `jpackage`)**. No usa instalador ni modifica variables de entorno del sistema porque **lleva todo incrustado en su carpeta**:
   - `SimuladorSO.exe`: lanzador nativo para Windows x64.
   - `app\SimuladorSO-1.0-SNAPSHOT.jar`: el código **ya compilado a bytecode Java 21** con la dependencia visual `FlatLaf 3.5.4` empaquetada adentro.
   - `runtime\`: una **JVM mínima recortada de Java 21** (`java.base`, `java.desktop`, `java.logging`).

Por ello, en Windows x64 la **Opción 1** corre con doble clic sin requerir compilador externo. En cambio, para **ver el código en un editor, auditarlo o recompilarlo con el mismo compilador (`javac 21`)**, se debe usar la **Opción 2**.

---

## 1.2. OPCIÓN 1: Ejecutar Directamente con el Archivo Portable (Sin Editor de Código ni Terminal)

- **Requisitos:** Windows 10 o Windows 11 (64 bits) y ~`80 MB` libres. **No requiere instalar Java, ni Maven, ni ningún IDE.**

1. **Descomprimir el ZIP ejecutable completo (Obligatorio):**
   - Haga clic derecho sobre el `.zip` de la versión ejecutable $\rightarrow$ **`Extraer todo...`** (no ejecute el `.exe` desde adentro de la vista previa del `.zip` sin extraer).
2. **Mantener juntos los 3 elementos extraídos dentro de la carpeta `SimuladorSO`:**
   - `SimuladorSO.exe` *(ejecutable principal)*
   - `app\` *(bytecode ya compilado + FlatLaf)*
   - `runtime\` *(Java 21 embebido)*
   > **Importante:** No mueva `SimuladorSO.exe` suelto a otra carpeta sin `app\` y `runtime\`.
3. **Abrir el simulador:**
   - Haga **doble clic** en **`SimuladorSO.exe`**.
   - Si aparece Windows Defender SmartScreen (*«Windows protegió su PC»*, por no tener firma comercial de pago), pulse **`Más información`** $\rightarrow$ **`Ejecutar de todas formas`**.

---

## 1.3. OPCIÓN 2: Abrir, Compilar y Ejecutar desde el Código Fuente (IntelliJ IDEA / GitHub / Maven)

### A. Requisitos Exactos a Nivel de Compilador, Dependencias y Archivos
- **Compilador exacto requerido:** **`JDK 21` (Java Development Kit 21 LTS — `javac 21`, 64 bits)**, como *Eclipse Temurin 21*, *Microsoft OpenJDK 21* u *Oracle OpenJDK 21*. *(Versiones anteriores como Java 8, 11 o 17 no compilarán el proyecto porque `pom.xml` exige nivel 21 y el código usa `record` y expresiones `switch` con `yield`).*
- **Gestor de dependencias:** **Apache Maven 3.8+** *(incluido automáticamente dentro de **IntelliJ IDEA**, sin instalación aparte).*
- **Dependencias en `pom.xml` (descarga automática con Internet):**
  - `com.formdev:flatlaf:3.5.4` (tema visual oscuro moderno sobre Swing).
  - `org.junit.jupiter:junit-jupiter:5.11.0` (ejecución de las 29 pruebas unitarias).
- **Archivos mínimos de código necesarios:** únicamente **`pom.xml`** + la carpeta **`src/`** (`src/main/java` y `src/test/java`) dentro de una misma carpeta raíz.
- **IDE recomendado:** **IntelliJ IDEA Community Edition** (gratuito) o **Ultimate**, ya que trae Maven integrado y permite descargar e instalar el compilador `JDK 21` directamente desde el menú del IDE.

### B. Cómo Obtener el Código Fuente (Drive o GitHub)
- **Desde Google Drive:** descargue y descomprima el `.zip` de código fuente verificando que en la carpeta raíz estén juntos `pom.xml` y `src/`.
- **Clonando desde GitHub:**
  ```bash
  git clone https://github.com/JefersonYat22/SimuladorSO.git
  ```
  *(O desde la pantalla inicial de IntelliJ IDEA haciendo clic en **`Get from VCS`** y pegando `https://github.com/JefersonYat22/SimuladorSO.git`).*

### C. Paso a Paso en IntelliJ IDEA
1. **Abrir el proyecto:** en IntelliJ IDEA vaya a **`File → Open...`**, seleccione la carpeta raíz que contiene **`pom.xml`** (o el propio archivo `pom.xml` $\rightarrow$ *Open as Project*) y pulse **`Trust Project`**.
2. **Seleccionar o instalar el compilador `JDK 21` desde IntelliJ:**
   - Abra **`File → Project Structure...`** (`Ctrl + Alt + Shift + S`) $\rightarrow$ sección **`Project`**.
   - En **`SDK`**, elija una versión **`21`**. Si no tiene Java 21 instalado en la PC, elija **`SDK → Add SDK → Download JDK...`**, seleccione **Version: `21`** (*Eclipse Temurin* o *Microsoft OpenJDK*) y pulse **`Download`**. IntelliJ instalará el compilador automáticamente.
   - Confirme que **`Language level`** esté en **`21`** y pulse **`OK`**.
3. **Instalar las dependencias de `pom.xml`:**
   - Con conexión a Internet, haga **clic derecho** sobre **`pom.xml`** $\rightarrow$ **`Maven → Reload project`** y espere unos segundos a que barra inferior termine de descargar `FlatLaf 3.5.4` y `JUnit 5.11.0`.
4. **Compilar y correr el simulador:**
   - Abra `src/main/java/uni/edu/pe/Main.java` y pulse el botón verde **`▶ Run 'Main.main()'`** (`Shift + F10`).
   - *(Opcional)* Para correr las 29 pruebas automatizadas: clic derecho en `src/test/java` $\rightarrow$ **`Run 'All Tests'`**.

### D. Alternativa por Terminal (sin IDE, con `JDK 21` y `Maven` en `PATH`)
```powershell
javac -version          # Verificar que marque 21.x.x
mvn clean package       # Descarga dependencias, compila 38 clases, corre 29 tests y crea el .jar
java -jar target\SimuladorSO-1.0-SNAPSHOT.jar
```
*(Si aparece `invalid target release: 21`, en IntelliJ verifique también `File → Settings → Build, Execution, Deployment → Build Tools → Maven → Runner → JRE: Project SDK 21`).*

---

# PARTE 2: Manual de Uso del Simulador

## 2.1. Distribución General de la Interfaz (5 Paneles)

La ventana principal está dividida en dos columnas con barras ajustables (`JSplitPane`):

- **Columna Izquierda:**
  - **Panel 1 (Superior):** Control y Estados (creación de procesos, ejecución, selectores de algoritmos y contadores de estado).
  - **Panel 3 (Inferior):** CPU activa, Traductor MMU paso a paso y Consola de Interrupciones y Eventos del Kernel.
- **Columna Derecha** *(cada una de las 3 secciones incluye un botón **`▼ Minimizar` / `▶ Expandir`** en su barra de título para ocultar temporalmente un panel y ceder todo el espacio vertical a `Disco_Swap`, a la Matriz RAM o a la Tabla de Procesos)*:
  - **Panel 2 (Superior):** Matriz Física de RAM (`16 × 16` = `256` marcos) con colores e inspección interactiva por cursor.
  - **Panel 4 (Medio):** Cola de Listos, tabla FIFO prioritaria de `Disco_Swap` y colas de los `5` periféricos (`Teclado`, `Pantalla`, `Disco_Archivos`, `Impresora`, `Puerto_Red`).
  - **Panel 5 (Inferior):** Tarjetas de métricas globales en tiempo real y Tabla de Procesos (`PCB Metrics`).

---

## 2.2. Panel 1: Control y Estados

### A. Botones de Generación y Admisión de Procesos
- **`Generar 20`**: Crea un lote de `20` procesos aleatorios de usuario (`PID 2` en adelante) en estado `NUEVO` dentro de la bandeja previa. Cada proceso recibe parámetros controlados:
  - *Burst Time:* `10` a `50` ticks de CPU.
  - *Tamaño ejecutable (`TEXT`):* `20` a `160` KB.
  - *Segmentos adicionales:* `% DATA` (`10%–30%`) y `% STACK_HEAP` (`15%–35%`), calculados en páginas independientes de `4 KB` sin mezclar segmentos en una misma página.
  - *Prioridad:* `1` (máxima prioridad) a `5` (mínima prioridad).
  - *Interrupciones de E/S programadas:* `5` a `10` solicitudes repartidas durante la ráfaga útil en periféricos de usuario (`5` a `20` ticks de duración cada una).
- **`Crear Manual`**: Abre un cuadro de diálogo donde puedes definir manualmente:
  - *Nombre del proceso*
  - *Tamaño Ejecutable `TEXT` (`4` a `1024 KB`)*
  - *Burst Time (`1` a `200 ticks`)*
  - *Prioridad (`1` alta a `5` baja)*
  - *`% DATA` (`0%` a `100%`, defecto `20%`)* y *`% STACK/HEAP` (`0%` a `100%`, defecto `25%`)*
  - Casilla *`Generar 5..10 eventos E/S`* (activada por defecto).
- **`Encolar a NUEVO`**: Toma los procesos recién creados en bandeja y los envía a la cola de admisión del Kernel (`Job Scheduler`). En el siguiente tick pasarán a `LISTO` bajo **Paginación por Demanda Pura** (reservando todas sus páginas en `Disco_Swap`, pero ingresando con **`0` marcos ocupados en RAM**).

### B. Botones de Control de Simulación
- **`Iniciar` / `Pausar`**: Inicia o detiene el avance automático continuo tick a tick. Si se pulsa **`Iniciar`** teniendo procesos en bandeja pendientes de encolar, el simulador los encola automáticamente a `NUEVO`. Cuando todos los procesos terminan, el simulador se pausa solo.
- **`Paso a Paso`**: Ejecuta exactamente **1 tick** de reloj discreto por cada clic. Es la opción ideal para observar en detalle el cambio de contexto, el primer fallo de página obligatorio en la página `0`, las traducciones de la `MMU` y el avance en las colas.
- **`Reiniciar`**: Detiene la simulación y restablece el sistema al `Tick 0` (limpia marcos de usuario, colas de E/S, `Swap`, métricas y consola, reinicia el contador de PIDs a `2` y deja fijos los marcos `0..3` del Kernel).

### C. Selectores de Políticas y Parámetros en Vivo
Pueden modificarse tanto antes de iniciar como en caliente durante una pausa o ejecución:
- **`Algoritmo CPU`**: permite elegir entre `6` modalidades de planificación de corto plazo:
  1. **`FCFS (No apropiativo)`**: atiende por orden estricto de llegada a la Cola de Listos hasta que el proceso termine o se bloquee.
  2. **`SJF (No apropiativo)`**: elige al proceso listo con menor `burstRestante` sin desalojarlo una vez en CPU.
  3. **`SRTF (Apropiativo)`**: si entra o despierta un proceso en `LISTO` con `burstRestante` estrictamente menor al activo en CPU, desaloja inmediatamente al actual hacia `LISTO`.
  4. **`Round Robin`**: asigna un turno continuo de **`Quantum`** ticks en CPU; al llegar a `0`, devuelve el proceso al final de la Cola de Listos. Si el proceso sale antes por bloqueo de E/S o fallo de página, su quantum se reinicia completo en su próxima entrada a CPU.
  5. **`Prioridades (No apropiativo)`**: elige al proceso con mayor prioridad (menor número: `1` es mayor que `5`) solo cuando la CPU queda libre.
  6. **`Prioridades (Apropiativo)`**: desaloja al proceso en ejecución si ingresa a `LISTO` otro con mayor prioridad numérica.
- **`Reemplazo Global`**: selecciona cuál algoritmo buscará una página víctima entre los marcos de usuario (`4..255`) cuando la RAM física alcance los `256/256` marcos ocupados:
  1. **`FIFO`**: expulsa la página que lleva más tiempo cargada en RAM (`timestampLlegadaRam` más antiguo).
  2. **`Segunda Oportunidad`**: recorre los marcos en orden de antigüedad FIFO; si la página tiene `bit_R = 1`, apaga `bit_R = 0` y actualiza su timestamp poniéndola al final; si tiene `bit_R = 0`, la desaloja.
  3. **`NRU` *(Not Recently Used)***: clasifica los marcos residentes en `4` clases según `(R, M)` — Clase 0 `(0,0)`, Clase 1 `(0,1)`, Clase 2 `(1,0)`, Clase 3 `(1,1)` — y desaloja al azar una página de la menor clase no vacía. Cada `10` ticks el reloj limpia `bit_R = 0` en usuario para medir la actividad reciente.
  4. **`LRU`**: expulsa la página que lleva más tiempo sin ser accedida por la CPU (`timestampUltimoAcceso` más antiguo).
- **`Quantum (RR)`**: valor de `1` a `25` ticks (por defecto `4`; activo cuando la política CPU es `Round Robin`).
- **`Swap (ticks)`**: latencia de transferencia de página en `Disco_Swap` (`1` a `20` ticks, por defecto `5`).
- **`Velocidad`**: regula la pausa visual entre ticks automáticos (`x0.5` = 600 ms, `x1` = 300 ms, `x2` = 150 ms, `x5` = 60 ms, `x10` = 25 ms, `Máx` = 5 ms).

### D. Resumen Rápido de Estados
En la parte inferior del Panel 1 se muestran en tiempo real:
- `Tick`, total de `Context Switches` (cambios de contexto) y procesos en `Bandeja`.
- Conteo instantáneo por estado de la máquina de 5 estados: `NUEVO`, `LISTO`, `EJEC` (`EJECUTANDO`), `BLOQ` (`BLOQUEADO`) y `TERM` (`TERMINADO`).

---

## 2.3. Panel 2: Matriz de RAM Física (`256` Marcos) e Inspección con Cursor

Representa la memoria física completa de **`1 MB`** (`0x00000` a `0xFFFFF`), dividida en **`256` marcos de `4 KB`** dispuestos en una cuadrícula de **`16 × 16` casillas** (numeradas del `0` al `255`).

### Significado de Colores, Etiquetas y Bordes
- **Casillas rojas (`K0`, `K1` en marcos `0`, `1`, `2`, `3`):** reservados permanentemente para los dos procesos base del Sistema Operativo (`PID 0: Idle / System` y `PID 1: Init / Core`). Nunca sufren fallos de página ni entran en reemplazo.
- **Casillas grises (`4` a `255`):** marcos libres (`Bitmap = 0`), disponibles para procesos de usuario.
- **Casillas de colores (`P2`, `P3`, `P4`...):** marcos ocupados (`Bitmap = 1`) con un color asignado por `PID`, permitiendo distinguir visualmente cómo se reparten los marcos entre procesos sin requerir contigüidad.
- **Borde amarillo con icono `⟳PID`:** marco en estado **`RESERVADO_SWAP_IN`**. Indica que un proceso sufrió un *Page Fault* y tiene ese marco reservado mientras espera completar sus ticks en `Disco_Swap`.
- **Borde amarillo en casilla sólida `P{pid}`:** indica que la página almacenada tiene activo su **bit de modificación `M = 1` (*Dirty bit*)** por una operación de escritura en `DATA` o `STACK_HEAP` (si es desalojada, realizará *Swap-out*).

### Tooltip Interactivo al Pasar el Cursor
Al mantener el puntero del mouse sobre cualquiera de las `256` casillas se despliega una ficha técnica con:
- **Identificación física:** número de marco (`#0`–`#255`) y rango exacto de bytes en hexadecimal (ej. `[0x08000 - 0x08FFF]`).
- **Estado del marco:** `LIBRE`, `KERNEL`, `RESERVADO_SWAP_IN` o `OCUPADO` y su bit en el Bitmap (`0` o `1`).
- **Propietario:** `PID` y nombre del proceso dueño del marco.
- **Página virtual y segmento:** índice de página virtual del proceso y segmento (`TEXT`, `DATA` o `STACK_HEAP`).
- **Bits de control:** `V` (Validez en RAM), `M(Dirty)` (modificada o limpia) y `R` (referenciada recientemente).
- **Marcas temporales:** tick de llegada/reciclaje (`FIFO`) y tick de último acceso (`LRU`).

En la cabecera del Panel 2 también se muestra el resumen instantáneo: marcos totales ocupados sobre `256`, marcos libres de usuario sobre `252`, total de reemplazos globales ejecutados con la política actual y páginas/KB respaldados en Swap.

---

## 2.4. Panel 3: CPU, Traductor MMU y Consola del Kernel

### A. CPU Activa y Recuadro `TRADUCCIÓN MMU (Hardware)`
- **Línea de CPU:** muestra el `PID`, nombre, `PC` virtual actual en hexadecimal y `Quantum rest.` (si aplica Round Robin). Cuando la CPU queda libre (por ejemplo, cuando todos los procesos están esperando E/S o Swap), muestra `IDLE (PID 0)` y el tick actual.
- **Recuadro `TRADUCCIÓN MMU`:** muestra el cálculo exacto realizado en hardware en el último acceso:
  - `Dirección Virtual` en hexadecimal y decimal, acompañada de `[LECTURA]` o `[ESCRITURA -> Dirty=1]` en los hits.
  - `Página Virtual` ($p = \lfloor \text{dir} / 4096 \rfloor$), `Offset` ($d = \text{dir} \bmod 4096$) y `Segmento` (`TEXT`, `DATA` o `STACK_HEAP`).
  - `Bit Validez`: **`VÁLIDO (V=1 — Page Hit!)`** en verde cuando la página está en RAM, o **`AUSENTE (i=0 — PAGE FAULT!)`** en rojo cuando falta en RAM.
  - `Marco Físico` asignado y `Dirección Física` resultante en hexadecimal (`0x00000`–`0xFFFFF`), o aviso de espera en `Disco_Swap` si falló.

### B. Consola de Interrupciones y Eventos
Muestra cronológicamente cada evento relevante ocurrido en cada tick (`[Tick X]`), facilitando la trazabilidad completa:
- **`JobScheduler`**: registra la admisión `NUEVO -> LISTO` con sus páginas en Swap y `0` marcos en RAM.
- **`Dispatcher: Context Switch`**: indica qué proceso entró a CPU y con qué `PC` virtual.
- **`Page Hit PID X [LECTURA]` o `[ESCRITURA -> M=1]`**: confirma si la instrucción o acceso a datos fue de lectura o escritura y su traducción física exacta.
- **`PAGE FAULT PID X [LECTURA/ESCRITURA] ... -> BLOQUEADO en Disco_Swap`**: informa página, segmento, latencia, el marco libre asignado o el detalle del reemplazo global (`víctima PID Y pág Z -> marco K`, añadiendo `[Swap-out Dirty]` si la víctima tenía `M = 1`).
- **`IO_COMPLETE`**: señala cuando `Disco_Swap` o un periférico (`Teclado`, `Pantalla`, `Disco_Archivos`, `Impresora`, `Puerto_Red`) termina de atender al frente de su cola y devuelve el proceso a `LISTO`.
- **`Planificador` / `Fin de Quantum`**: muestra apropiaciones (`SRTF`, `Prioridades Apropiativo`) y vencimientos de quantum (`Round Robin`).
- **`Reloj NRU`**: reporta cada `10` ticks cuando se reinicia `bit_R = 0` bajo la política `NRU`.
- **`Syscall E/S`**: muestra cuando un proceso solicita un periférico y pasa a `BLOQUEADO`.
- **`ABORT (0.5%)`** y **`TERMINADO`**: reporta abortos aleatorios de software (`0.5%` por tick en CPU), finalización al completar el `100%` del burst o terminación al alcanzar la última instrucción de `TEXT`.

> **Nota sobre ticks sin línea nueva en consola:** si observas que la consola salta por ejemplo del `[Tick 34]` al `[Tick 36]`, el `Tick 35` **sí se ejecutó**: ocurrió que todos los procesos activos estaban simultáneamente `BLOQUEADO` esperando E/S o `Disco_Swap`, por lo que la CPU ejecutó `IDLE (PID 0)` mientras los dispositivos descontaban sus contadores internamente hasta el siguiente `IO_COMPLETE`.

---

## 2.5. Panel 4: `Disco_Swap`, Dispositivos de E/S y Cola de Listos

Muestra en vivo las colas de atención en orden estricto **FIFO** (siempre alineadas desde el primero al frente de la cola):
- **`Cola de Listos (N)`**: procesos en estado `LISTO` junto con su burst restante (ejemplo: `P7(45t), P3(22t)`).
- **Tabla prioritaria `COLA FIFO DISCO_SWAP` (con scroll vertical y cabecera de estadísticas):** muestra en orden de salida cada fallo de página pendiente con las columnas **`Posición`** (`#1 ACTIVO` resaltado arriba para el proceso próximo a salir), **`PID`** (con el color del proceso en RAM), **`Proceso`**, **`Página (Seg.)`**, **`Marco Res.`** (marco físico reservado), **`Ticks Rest.`** (`restantes / total`) y **`Asignación / Reemplazo`** (`Marco libre` o víctima desalojada + `[Dirty]`), además del conteo de `Swap-in`, `Swap-out (Dirty)` y páginas totales en Swap (`KB`).
- **Periféricos de E/S (`[Teclado]`, `[Pantalla]`, `[Disco_Archivos]`, `[Impresora]`, `[Puerto_Red]`):** los `5` periféricos de usuario con contador de procesos en cola y tooltip completo al pasar el cursor (`P4 (5 ticks), P2 (9 ticks)`).

---

## 2.6. Panel 5: Tabla de Procesos (`PCB Metrics`) y Rendimiento

### Tarjetas de Métricas Globales (Tiempo Real)
1. **`Espera Media`**: promedio de ticks que los procesos admitidos han esperado en la Cola de Listos.
2. **`Turnaround Medio`**: promedio de tiempo de retorno ($\text{tiempoFinal} - \text{tiempoLlegada}$) de los procesos ya terminados.
3. **`Fallos Pág`**: tasa global de *Page Faults* sobre el total de accesos a memoria ($\text{totalPageFaults} / \text{totalAccesos}$ en porcentaje y fracción).
4. **`Terminados`**: total de procesos concluidos respecto al total admitido y cuántos finalizaron por aborto (`Abort`).

### Columnas de la Tabla de Procesos
- **`PID`**: identificador coloreado con el mismo color del proceso en la matriz RAM.
- **`Nombre`**: etiqueta del proceso (`Idle / System`, `Init / Core`, o nombre de usuario).
- **`Estado`**: `KERNEL` para `PID 0/1`, estados activos (`NUEVO`, `LISTO`, `EJECUTANDO`, `BLOQUEADO`, `TERMINADO`) o `ABORTADO` (resaltado en rojo) si ocurrió fallo `0.5%`.
- **`Prio`**: prioridad asignada (`1` alta a `5` baja).
- **`Burst`**: progreso de CPU (`ticksEjecutados / burstTotal`).
- **`%CPU`**: porcentaje completado de su ráfaga de CPU.
- **`RAM/Págs`**: cantidad de marcos actualmente residentes en RAM frente al total de páginas virtuales del proceso (inicia siempre en `0/N` al pasar a `LISTO`).
- **`P.Faults`**: fallos de página acumulados por ese proceso.
- **`Espera`**: ticks acumulados esperando en la Cola de Listos.
- **`Turnaround`**: tiempo total desde su admisión hasta su finalización (`-` mientras siga activo).
- **`Detalle / Motivo`**: mientras corre muestra el desglose de páginas por segmento (`T:text D:data SH:stack_heap` y tamaño virtual en `KB`); al finalizar muestra la causa exacta (`Completado (burst 100%)`, `Fin del segmento TEXT` o motivo del `Abort 0.5%`).

---

## 2.7. Escenarios Recomendados para Probar y Demostrar el Simulador

1. **Verificar Paginación por Demanda Pura (*Pure Demand Paging*):**
   - Pulsa **`Generar 20`** $\rightarrow$ **`Encolar a NUEVO`** $\rightarrow$ **`Paso a Paso`** `2` o `3` veces.
   - Comprobarás en el Panel 5 que los procesos entran a `LISTO` con `0/N` en `RAM/Págs`, y en su primer tick de CPU disparan `PAGE FAULT` en la página `0`, pasando a `[Disco_Swap]` sin detener la CPU para el siguiente proceso listo.
2. **Observar Localidad `80/20`, Lectura/Escritura y Bit `M` (`Dirty`):**
   - Avanza en **`Paso a Paso`** mirando la consola y el Traductor MMU: verás secuencias continuas `PC = PC + 4` en `TEXT` como `[LECTURA]` y saltos puntuales a `DATA` o `STACK_HEAP` donde, al salir `[ESCRITURA -> M=1]`, el marco correspondiente en el Panel 2 adquiere borde amarillo (`M(Dirty)=1` en el tooltip).
3. **Forzar RAM llena (`256/256` marcos) y comparar `FIFO`, `Segunda Oportunidad`, `NRU` y `LRU`:**
   - Un lote estándar de 20 procesos suele liberar marcos conforme terminan antes de saturar los `252` marcos de usuario simultáneamente.
   - Para observar reemplazo global intensivo en vivo, usa **`Crear Manual`** para crear `4` o `5` procesos grandes (por ejemplo `Tamaño TEXT = 320 KB`, `% DATA = 20%`, `% STACK/HEAP = 25%`, `Burst = 140`, con o sin eventos E/S) o genera `2`–`3` lotes seguidos antes de dar **`Iniciar`**. Al alcanzar `256/256` marcos ocupados, verás activarse el algoritmo seleccionado en consola, cambiar dinámicamente los colores de la matriz `16×16` y ejecutarse *Swap-outs* cuando salga una página con `M = 1`.

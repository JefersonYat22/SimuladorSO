# Manual de Instalación, Portabilidad y Compilación — Simulador de Sistema Operativo

Este documento detalla de forma específica las **dos formas independientes** de ejecutar y evaluar el **Simulador de Sistema Operativo (Memoria Virtual, MMU e Interrupciones)**:

| Modalidad | ¿Para quién está pensada? | ¿Qué necesita instalar en la PC? | ¿Usa editor de código o terminal? |
| :--- | :--- | :--- | :--- |
| **OPCIÓN 1: Ejecutable Autocontenido («Portable» `.exe`)** | Ejecución inmediata de la interfaz gráfica para probar el simulador sin configurar entorno de desarrollo. | **Nada** (solo Windows 10/11 de 64 bits). | **No.** No usa IDE, ni editor de código, ni terminal. |
| **OPCIÓN 2: Desde Código Fuente (`src` + `pom.xml` o GitHub)** | Inspeccionar las 38 clases en un editor/IDE, modificar código, compilar desde cero y correr las 29 pruebas unitarias. | **Compilador JDK 21** + **IntelliJ IDEA** (trae Maven integrado) + Internet el primer minuto para dependencias. | **Sí.** Desde **IntelliJ IDEA** (recomendado) o por terminal con Maven. |

---

## Nota Técnica Previa: ¿A qué nos referimos con «Software Portable» y por qué la Opción 1 no pide compilador?

En Ingeniería de Software el término **portabilidad** suele emplearse en dos sentidos distintos que conviene precisar:

1. **Portabilidad multiplataforma del código Java (*Write Once, Run Anywhere*):** el código fuente (`.java`) y el *bytecode* compilado (`.jar`) del proyecto son independientes del sistema operativo y pueden compilarse/ejecutarse en **Windows, Linux o macOS** siempre que exista un **JDK/JRE 21** instalado (ver **Opción 2**).
2. **Aplicación «Portable» o Autocontenida de Escritorio (*Self-Contained Application Image*):** en distribución de software para Windows, se denomina *versión portable* a un paquete precompilado que **no requiere instalador**, no modifica el Registro de Windows ni variables de entorno (`PATH` / `JAVA_HOME`), y **lleva incrustado dentro de su propia carpeta todo lo necesario para ejecutarse**:
   - **`SimuladorSO.exe`**: lanzador nativo para Windows x64 generado con la herramienta oficial `jpackage` del JDK 21.
   - **`app\SimuladorSO-1.0-SNAPSHOT.jar`**: el código del simulador **ya compilado a bytecode Java 21**, con la dependencia visual `FlatLaf 3.5.4` empaquetada adentro (*Shaded / Uber-JAR*).
   - **`runtime\`**: una **Máquina Virtual de Java 21 mínima recortada** creada con `jdeps` + `jlink` (contiene únicamente los módulos oficiales `java.base`, `java.desktop` y `java.logging`).

**En resumen:**
- Si solo se desea **abrir y probar el simulador rápidamente en Windows**, la **Opción 1** funciona con doble clic porque el código ya va compilado en `app\` y su propio motor Java 21 va dentro de `runtime\`.
- Si se desea **ver el código en un editor, auditar la arquitectura, hacer cambios en vivo o compilar con el mismo compilador del equipo**, pase directamente a la **Opción 2**.

---

# OPCIÓN 1: Ejecución Directa SIN Editor de Código, SIN Terminal y SIN Instalar Compilador

> **Use esta opción únicamente si desea abrir el simulador de inmediato como aplicación de escritorio en Windows 10 / 11 (64 bits), sin abrir ningún IDE ni consola.**

### Requisitos
- **Sistema Operativo:** Windows 10 o Windows 11 (64 bits).
- **Compilador / Java / IDE requerido:** **Ninguno** (todo viene incluido dentro de la carpeta).
- **Espacio libre en disco:** ~`80 MB` al descomprimir.

### Pasos para Ejecutar
1. **Descargar el paquete ejecutable:** descargue de Google Drive el archivo comprimido de la versión ejecutable (ej. `SimuladorSO.zip` o `SimuladorSO-Ejecutable.zip`).
2. **Descomprimir toda la carpeta (Obligatorio):**
   - Haga **clic derecho** sobre el archivo `.zip` $\rightarrow$ **`Extraer todo...`** (o *Extraer aquí* con WinRAR / 7-Zip).
   - *Importante:* **No** ejecute `SimuladorSO.exe` haciendo doble clic desde adentro de la ventana previa del `.zip` sin descomprimir, ya que Windows no permitirá cargar las subcarpetas `app\` y `runtime\`.
3. **Verificar que los 3 elementos sigan juntos en la misma carpeta:**
   Dentro de la carpeta extraída `SimuladorSO\` deben permanecer juntos:
   ```text
   SimuladorSO\
   ├── SimuladorSO.exe   <-- Lanzador nativo Windows (doble clic aquí)
   ├── app\              <-- Bytecode ya compilado (.jar) + configuración
   └── runtime\          <-- Entorno de ejecución Java 21 embebido
   ```
   *(No mueva `SimuladorSO.exe` suelto al Escritorio sin sus carpetas `app\` y `runtime\`).*
4. **Iniciar el simulador:**
   - Haga **doble clic** en **`SimuladorSO.exe`**.
   - Si Windows muestra el aviso azul de **SmartScreen** (*«Windows protegió su PC»*, normal en ejecutables académicos sin certificado comercial pagado), haga clic en **`Más información`** y luego en **`Ejecutar de todas formas`**.

---

# OPCIÓN 2: Abrir, Compilar y Ejecutar el Código Fuente desde un IDE (IntelliJ IDEA / GitHub / Maven)

> **Use esta opción para revisar el código fuente completo, verificar las dependencias de `pom.xml`, compilar el proyecto con el compilador exacto (`javac 21`) y ejecutarlo desde un entorno de desarrollo.**

## 2.1. Especificaciones Exactas del Entorno de Compilación

Para compilar el código fuente se requiere exactamente lo siguiente:

1. **Compilador exacto requerido:**
   - **Java Development Kit 21 LTS (`JDK 21` — compilador `javac 21`)**, de 64 bits.
   - Distribuciones compatibles probadas: *Microsoft Build of OpenJDK 21*, *Eclipse Temurin (Adoptium) 21* u *Oracle OpenJDK 21*.
   - **¿Por qué tiene que ser JDK 21 (o superior) y no JDK 8, 11 o 17?** El código fuente está configurado con `<maven.compiler.source>21</maven.compiler.source>` y `<maven.compiler.target>21</maven.compiler.target>` en `pom.xml`, utiliza clases `record`, expresiones `switch` modernas con `->` y `yield`, y codificación `UTF-8`.
2. **Gestor de construcción y dependencias:**
   - **Apache Maven 3.8 o superior**.
   - *(Ventaja: si utiliza **IntelliJ IDEA**, **no necesita instalar Maven por separado**, porque IntelliJ IDEA ya trae Maven 3 integrado de fábrica).*
3. **Dependencias externas declaradas en `pom.xml` (se descargan solas con Internet):**
   - `com.formdev:flatlaf:3.5.4` — Librería de tema visual oscuro moderno (*FlatDarkLaf*) para Java Swing.
   - `org.junit.jupiter:junit-jupiter:5.11.0` — Framework de pruebas unitarias para ejecutar los `29` tests automatizados.
4. **Archivos mínimos necesarios a nivel de código:**
   - Únicamente se requiere una carpeta raíz que contenga el archivo **`pom.xml`** y la carpeta **`src/`** (`src/main/java` con las 38 clases del simulador y `src/test/java` con las 6 clases de prueba). No hace falta ningún otro archivo binario para compilar y correr.
5. **IDE recomendado:**
   - **IntelliJ IDEA (Community Edition — 100 % gratuito, o Ultimate Edition)**. Se recomienda especialmente porque permite **descargar e instalar el compilador JDK 21 automáticamente desde adentro del propio IDE** sin configurar variables de entorno manuales en Windows, e instala las dependencias del `pom.xml` por sí solo.

---

## 2.2. Obtener el Código Fuente (Elija Drive o GitHub)

Puede obtener el proyecto de cualquiera de estas dos maneras:

### Alternativa A — Desde la carpeta/ZIP de Código Fuente en Google Drive
1. Descargue del Drive el archivo comprimido del código fuente (o los elementos **`src/`** y **`pom.xml`**).
2. Descomprímalo en una carpeta local (por ejemplo `C:\Proyectos\SimuladorSO\`), asegurándose de que adentro queden juntos:
   ```text
   SimuladorSO\
   ├── pom.xml
   └── src\
       ├── main\java\uni\edu\pe\Main.java  (+ paquetes gui, hardware, kernel, memory, model, scheduler)
       └── test\java\uni\edu\pe\...        (6 suites JUnit 5)
   ```

### Alternativa B — Clonando directamente el Repositorio de GitHub
- **Con comando `git` en cualquier terminal:**
  ```bash
  git clone https://github.com/JefersonYat22/SimuladorSO.git
  ```
- **O directamente desde IntelliJ IDEA (sin usar terminal):**
  En la pantalla de bienvenida de IntelliJ IDEA, pulse **`Get from VCS`**, pegue la URL `https://github.com/JefersonYat22/SimuladorSO.git` y haga clic en **`Clone`**.

---

## 2.3. Paso a Paso para Configurar el Compilador, Instalar Dependencias y Ejecutar en IntelliJ IDEA

### Paso 1: Abrir el proyecto Maven
1. Abra **IntelliJ IDEA** (puede descargarse gratis la versión *Community Edition* desde `https://www.jetbrains.com/idea/download/`).
2. Vaya a **`File → Open...`** y seleccione la carpeta raíz **`SimuladorSO`** (donde se encuentra **`pom.xml`**) — o seleccione directamente el archivo **`pom.xml`** y elija **`Open as Project`**.
3. Si aparece el diálogo de seguridad, pulse **`Trust Project`**.

### Paso 2: Seleccionar o Instalar el Compilador Exacto (`JDK 21`) desde IntelliJ
IntelliJ facilita instalar el compilador exacto en 3 clics si la computadora aún no tiene Java 21:
1. En el menú superior, abra **`File → Project Structure...`** (atajo `Ctrl + Alt + Shift + S`).
2. En la sección **`Project`** (columna izquierda), revise el desplegable **`SDK`**:
   - **Si ya aparece un JDK `21`** en la lista, selecciónelo.
   - **Si NO tiene JDK 21 instalado:** haga clic en el desplegable **`SDK → Add SDK → Download JDK...`**:
     - En **Version**, elija **`21`**.
     - En **Vendor**, elija **`Eclipse Temurin (AdoptOpenJDK)`** o **`Microsoft OpenJDK`**.
     - Pulse **`Download`**. IntelliJ descargará y configurará el compilador `javac 21` automáticamente.
3. Verifique que **`Language level`** indique **`21`** (o *SDK default*) y haga clic en **`Apply`** y **`OK`**.

### Paso 3: Instalar las Dependencias del `pom.xml` (Maven)
1. Asegúrese de contar con conexión a Internet.
2. Al abrir el `pom.xml`, IntelliJ descarga automáticamente `FlatLaf 3.5.4` y `JUnit 5.11.0` desde Maven Central (verá una barra de progreso en la esquina inferior derecha).
3. Para confirmar o forzar la instalación limpia de dependencias:
   - Haga **clic derecho** sobre el archivo **`pom.xml`** en el árbol izquierdo del proyecto $\rightarrow$ **`Maven → Reload project`** *(o pulse el botón de recarga en el panel lateral derecho **Maven**)*.
   - Una vez terminada la barra inferior, no debe aparecer ninguna línea roja en los `import`.

### Paso 4: Compilar y Ejecutar el Simulador
1. En el panel izquierdo (**Project**), despliegue la ruta:
   `src` $\rightarrow$ `main` $\rightarrow$ `java` $\rightarrow$ `uni.edu.pe` $\rightarrow$ **`Main.java`**
2. Haga doble clic en **`Main.java`**.
3. Haga clic en el botón verde **`▶` (Run `'Main.main()'`)** que aparece a la izquierda de `public static void main(String[] args)` (o presione `Shift + F10`).
4. IntelliJ invocará al compilador `javac 21`, compilará las 38 clases y abrirá inmediatamente la ventana gráfica del **Simulador SO**.

*(Opcional — Ejecutar las 29 pruebas unitarias del sistema):* haga clic derecho sobre la carpeta `src/test/java` $\rightarrow$ **`Run 'All Tests'`**. Verá las 29 pruebas de MMU, PCB, Memoria Virtual, Planificador y Motor del SO pasar en verde.

---

## 2.4. Alternativa por Terminal Pura (Maven + JDK 21 sin IDE)

Si prefiere compilar y ejecutar desde consola (`PowerShell`, `CMD` o terminal `bash` en Linux/macOS) teniendo **`JDK 21`** y **`Apache Maven 3.8+`** instalados en el `PATH`:

1. **Verificar que la terminal esté usando el compilador Java 21:**
   ```powershell
   javac -version
   mvn -version
   ```
   *(Ambos comandos deben reportar Java versión `21.x.x`).*

2. **Ubicarse en la carpeta raíz del proyecto (donde está `pom.xml`), compilar, descargar dependencias, pasar los 29 tests y empaquetar el `.jar`:**
   ```powershell
   cd ruta\a\SimuladorSO
   mvn clean package
   ```
   *(Al finalizar mostrará `Tests run: 29, Failures: 0` y `BUILD SUCCESS`, generando `target\SimuladorSO-1.0-SNAPSHOT.jar` con `FlatLaf` incluido).*

3. **Ejecutar el simulador compilado:**
   ```powershell
   java -jar target\SimuladorSO-1.0-SNAPSHOT.jar
   ```

---

## 2.5. Solución Rápida de Problemas Comunes al Compilar

| Síntoma / Mensaje de error | Causa | Solución exacta |
| :--- | :--- | :--- |
| `error: invalid target release: 21` o `release version 21 not supported` | El IDE o Maven está intentando compilar con un Java antiguo instalado previamente en la PC (Java 8, 11 o 17). | En IntelliJ: vaya a **`File → Project Structure → Project → SDK`** y elija **`21`**. Luego vaya a **`File → Settings → Build, Execution, Deployment → Build Tools → Maven → Runner`** y en **`JRE`** seleccione **`Project SDK (21)`**. |
| `package com.formdev.flatlaf does not exist` | Maven aún no descargó las dependencias declaradas en `pom.xml`. | Conectarse a Internet, hacer clic derecho sobre **`pom.xml`** $\rightarrow$ **`Maven → Reload project`** y esperar a que concluya la descarga. |
| Al abrir `SimuladorSO.exe` (Opción 1) dice *«Failed to launch JVM»* | Se movió `SimuladorSO.exe` fuera de su carpeta o se ejecutó sin descomprimir el `.zip`. | Descomprimir todo el `.zip` y ejecutar `SimuladorSO.exe` dejándolo dentro de la misma carpeta que `app\` y `runtime\`. |

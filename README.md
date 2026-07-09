# ERP Galax — Guía de instalación y ejecución

Este proyecto es el **ERP del minimarket Galax**: una aplicación de **escritorio hecha en Java
(Swing)** que se conecta a una base de datos **PostgreSQL**. La base de datos corre dentro de
**Docker**, así que **no necesitas instalar PostgreSQL a mano** ni cargar datos: se levanta y se
puebla sola.

Esta guía te lleva desde cero — instalar los programas — hasta ver la aplicación funcionando en
tu PC.

- **Tiempo estimado:** 20–30 minutos la primera vez (la mayor parte es esperar descargas).
- **Sistema:** pensada para **Windows 10/11**.
- **Qué harás, en resumen:** instalar 3 programas → descomprimir el proyecto → encender la base de
  datos con un comando → pulsar *Run* en VS Code → iniciar sesión.

---

## Antes de empezar: qué instalar

| # | Programa | Para qué sirve | ¿Obligatorio? |
|---|----------|----------------|---------------|
| 1 | **Docker Desktop** | Levanta la base de datos PostgreSQL | ✅ Sí |
| 2 | **JDK 17** (Temurin) | Compila y ejecuta la aplicación Java | ✅ Sí |
| 3 | **VS Code** + *Extension Pack for Java* | Editar y ejecutar el proyecto | ✅ Sí |
| 4 | **TablePlus** | Ver la base de datos con una interfaz gráfica | ⬜ Opcional |

> Instala primero los programas 1–3, luego descomprime el proyecto y sigue los pasos en orden.

---

## Paso 1 — Instalar Docker Desktop

1. Descarga desde **https://www.docker.com/products/docker-desktop/** → *Download for Windows (AMD64)*.
2. Ejecuta el instalador. Deja marcada la opción **"Use WSL 2 instead of Hyper-V"** (recomendado).
3. **Reinicia la PC** cuando lo pida.
4. Abre **Docker Desktop** y acepta el acuerdo de servicio. Puedes **saltar el inicio de sesión**
   (no hace falta crear cuenta para uso local).
5. Espera a que el ícono de la ballena (barra de tareas, abajo a la derecha) indique
   **"Engine running"**.

**Comprueba** que quedó bien. Abre **PowerShell** y ejecuta:

```powershell
docker --version
docker compose version
```

Ambos deben responder con un número de versión.

> **Si Docker no arranca:** casi siempre es la virtualización deshabilitada. Entra al BIOS/UEFI y
> activa **Virtualization (Intel VT-x / AMD-V)**. En Windows, abre PowerShell **como administrador**
> y ejecuta `wsl --install`, luego reinicia.

---

## Paso 2 — Instalar el JDK 17

La aplicación necesita **Java 17** (o superior) para compilar y ejecutarse.

1. Descarga desde **https://adoptium.net/temurin/releases/?version=17** → paquete **`.msi`** para
   Windows x64.
2. Durante la instalación, activa **"Set JAVA_HOME variable"** y **"Add to PATH"**.

**Comprueba** en PowerShell:

```powershell
java -version
```

Debe decir `17.x` (o superior).

---

## Paso 3 — Instalar VS Code + extensiones de Java

1. Instala **VS Code** desde **https://code.visualstudio.com/**.
2. Dentro de VS Code, abre *Extensiones* (`Ctrl+Shift+X`) e instala el **"Extension Pack for Java"**
   (publicado por Microsoft). Incluye el compilador, el ejecutor y el depurador de Java.

> No hay que configurar nada más: el proyecto ya trae la configuración de rutas y librerías en la
> carpeta `.vscode`. VS Code compila el proyecto automáticamente al abrirlo.

---

## Paso 4 — (Opcional) Instalar TablePlus

Solo si quieres **ver o editar la base de datos** con una interfaz visual.

1. Descarga desde **https://tableplus.com/** e instala (la versión gratuita es suficiente).
2. La conexión se configura **después** de encender la base de datos (ver Paso 7).

---

## Paso 5 — Descomprimir el proyecto

1. Haz **clic derecho** sobre el archivo `.zip` que recibiste → **"Extraer todo…"**.
2. Extráelo a una ruta **corta y simple**, por ejemplo **`C:\Galax_TPS`**.
   Evita rutas muy largas o dentro de carpetas que se sincronizan en la nube (OneDrive, Drive),
   porque a veces bloquean archivos.
3. **Importante:** no trabajes con la vista previa que Windows muestra *dentro* del `.zip`; extrae la
   carpeta de verdad primero.

Al terminar, dentro de la carpeta deberías ver, entre otros:

```
Galax_TPS/
├── galax-tps/          (código Java + librerías en galax-tps/lib)
├── sql/                (esquema y datos de la base de datos)
├── docs/               (documentación del proyecto)
├── .vscode/            (configuración para VS Code)
├── docker-compose.yml  (definición de la base de datos)
└── README.md           (esta guía)
```

> Si **no ves la carpeta `.vscode`**, no te preocupes: revisa el **Apéndice B** al final, que explica
> cómo recrearla en 1 minuto.

---

## Paso 6 — Levantar la base de datos (Docker)

Con **Docker Desktop abierto y corriendo**:

1. Abre la carpeta del proyecto en el Explorador de Windows.
2. Abre una terminal **en esa carpeta**. Truco fácil: escribe `powershell` en la barra de direcciones
   del Explorador y pulsa Enter.
3. Ejecuta:

```powershell
docker compose up -d
```

**Qué pasa la primera vez:** Docker descarga la imagen de PostgreSQL, crea la base de datos y la
**puebla automáticamente** con el esquema y los datos de prueba. Puede tardar 1–2 minutos.

**Comprueba que quedó lista:**

```powershell
docker compose ps
```

El estado debe mostrar **`healthy`** (sana).

Comandos útiles para el día a día:

```powershell
docker compose stop     # apagar la base de datos (conserva los datos)
docker compose start    # volver a encenderla
docker compose down -v  # BORRAR TODO, datos incluidos (la deja como recién instalada)
```

---

## Paso 7 — (Opcional) Conectar TablePlus a la base de datos

En TablePlus: **Create a new connection → PostgreSQL**, con estos datos:

| Campo | Valor |
|-------|-------|
| Host | `localhost` |
| Port | **`5433`** |
| User | `galax` |
| Password | `galax123` |
| Database | `galax_erp` |

Pulsa **Test** y luego **Connect**. Verás las tablas del ERP.

---

## Paso 8 — Abrir y ejecutar en VS Code

1. Abre VS Code → **File → Open Folder…** y selecciona la carpeta raíz del proyecto (`Galax_TPS`).
   Si aparece el aviso *"Do you trust the authors of the files…"*, elige **Yes, I trust the authors**.
2. Espera a que termine la barra **"Java: Building…"** (abajo a la derecha). La **primera vez tarda**
   porque está indexando y compilando el proyecto.
3. Abre el archivo **`galax-tps/src/galax/Main.java`**.
4. Justo encima del método `main` aparece un botón **▶ Run**. Púlsalo (o presiona `F5`).

Se abrirá la **pantalla de inicio de sesión** del ERP. 🎉

> Si en vez del login ves un mensaje *"Base de datos no disponible"*, significa que la aplicación
> arrancó pero la base de datos no estaba lista. Vuelve al Paso 6 (`docker compose ps` debe decir
> `healthy`) y pulsa *Run* de nuevo.

---

## Paso 9 — Iniciar sesión

Usa cualquiera de estos usuarios de prueba (ya vienen cargados en la base de datos):

| Usuario | Contraseña | Rol |
|---------|-----------|-----|
| `admin` | `admin1234` | Administrador (acceso completo) |
| `cajero01` | `cajero01` | Cajero (punto de venta / caja) |

> Son credenciales **de prueba para uso local**, no datos reales.

---

## Apéndice A — Ejecutar sin VS Code (por terminal)

Si prefieres la línea de comandos (con la base de datos ya encendida y el JDK 17 instalado), abre
**PowerShell en la carpeta del proyecto** y ejecuta:

```powershell
# 1) Compilar todo el código a la carpeta galax-tps/out
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out (Get-ChildItem -Recurse galax-tps/src/*.java).FullName

# 2) Ejecutar la aplicación (en Windows el separador del classpath es ";")
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

---

## Apéndice B — Solución de problemas

| Síntoma | Causa y solución |
|---------|------------------|
| `docker` no se reconoce como comando | Docker Desktop no está instalado o no está abierto. Ábrelo y espera a "Engine running". |
| La base de datos no levanta: **puerto 5433 ocupado** | Ya tienes algo usando ese puerto. Abre `docker-compose.yml`, cambia `"5433:5432"` por `"5434:5432"` y usa el puerto `5434` en TablePlus. (Si cambias el puerto, la app necesita saberlo: ver la nota al final.) |
| La app dice **"Base de datos no disponible"** | Docker no está corriendo o la base aún no está `healthy`. Ejecuta `docker compose up -d` y espera unos segundos. |
| Al iniciar sesión **no acepta ningún usuario** | La base se creó vacía (un volumen viejo de Docker sin los datos). Ejecuta `docker compose down -v` y luego `docker compose up -d` para reconstruirla con los datos de prueba. |
| VS Code marca **muchos errores en rojo** o *"The import … cannot be resolved"* | Falta el **Extension Pack for Java** (instálalo, Paso 3) **o** no llegó la carpeta `.vscode` en el zip (recréala, ver abajo). Luego: `Ctrl+Shift+P` → **"Java: Clean Java Language Server Workspace"** → *Reload*. |
| No aparece el botón **▶ Run** sobre `main` | Falta el Extension Pack for Java o el JDK 17. Verifica `java -version` y reinicia VS Code. |

### Recrear la carpeta `.vscode` (si no llegó en el zip)

VS Code necesita saber dónde están el código y las librerías. Si al abrir el proyecto ves imports
sin resolver y **no existe** la carpeta `.vscode`, créala:

1. En la raíz del proyecto, crea una carpeta llamada **`.vscode`**.
2. Dentro, crea un archivo **`settings.json`** con este contenido exacto:

```json
{
    "java.project.sourcePaths": [
        "galax-tps/src"
    ],
    "java.project.referencedLibraries": [
        "galax-tps/lib/flatlaf-3.5.4.jar",
        "galax-tps/lib/postgresql-42.7.11.jar",
        "galax-tps/lib/xchart-3.8.7.jar",
        "galax-tps/lib/ikonli-core-12.4.0.jar",
        "galax-tps/lib/ikonli-feather-pack-12.4.0.jar",
        "galax-tps/lib/ikonli-swing-12.4.0.jar"
    ]
}
```

3. Guarda, cierra y vuelve a abrir la carpeta en VS Code.

### Nota: si cambiaste el puerto de la base de datos

Por defecto la app se conecta a `localhost:5433`. Si tuviste que usar otro puerto (p. ej. `5434`),
arranca la app definiendo la variable de entorno antes, en la misma terminal de PowerShell:

```powershell
$env:GALAX_DB_URL = "jdbc:postgresql://localhost:5434/galax_erp"
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

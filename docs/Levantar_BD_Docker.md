# Cómo levantar la BD (Docker + TablePlus)

## Datos de conexión
| Campo | Valor |
|---|---|
| Host | `127.0.0.1` |
| Puerto | `5433` |
| Usuario | `galax` |
| Contraseña | `galax123` |
| Base de datos | `galax_erp` |

## Comandos (desde la carpeta del proyecto, en PowerShell)
```powershell
docker compose up -d      # Levantar Postgres (usa la imagen postgres:15.3 local)
docker compose ps         # Ver estado (debe decir "Up ... (healthy)")
docker compose stop       # Apagar al terminar (los datos se conservan)
docker compose start      # Volver a encender
docker compose logs db    # Ver los registros si algo falla
docker compose down -v    # Borrar contenedor Y datos (empezar de cero)
```

## Ejecutar el esquema
En TablePlus: conectar → abrir pestaña SQL → pegar el contenido de `sql/esquema.sql`
→ seleccionar todo (Ctrl+A) → Run. El script tiene `DROP ... IF EXISTS`, así que se
puede re-ejecutar sin problema (reconstruye todo desde cero).

## Que Docker no arranque solo
Docker Desktop → Settings → General → desmarcar
"Start Docker Desktop when you sign in".

---

## Migración de datos TPS → BD (Fase A)

El proyecto **no usa Maven/Gradle**: el driver JDBC de PostgreSQL se añade a mano.
Ya está descargado en `galax-tps/lib/postgresql-42.7.11.jar` (junto a FlatLaf).

### Requisitos previos
1. La BD levantada y *healthy* (`docker compose up -d`).
2. El esquema cargado (`sql/esquema.sql`). Tras cargarlo, las únicas filas son las
   semillas: 8 categorías, parámetros y segmentos. El migrador exige que las tablas
   transaccionales estén vacías; si no lo están, re-ejecuta `esquema.sql`.

### Compilar y ejecutar el migrador
**Importante:** ejecutar desde la **raíz del proyecto** (donde está la carpeta `/data`),
porque el `FileManager` del TPS resuelve la ruta `data/` de forma relativa.

```bash
# Compilar (genera galax-tps/out). En Git Bash o terminal POSIX:
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out \
      -sourcepath galax-tps/src galax-tps/src/galax/erp/migracion/MigradorTPS.java

# Ejecutar (en Windows el separador de classpath es ';'):
java -Dfile.encoding=UTF-8 -cp "galax-tps/out;galax-tps/lib/*" galax.erp.migracion.MigradorTPS
```

En PowerShell la sintaxis del classpath es idéntica (usa comillas). En Linux/Mac
el separador sería `:` en vez de `;`.

### Qué hace el migrador
Carga los 10 archivos `/data/*.txt` en orden de dependencias (maestros → transaccionales)
dentro de **una sola transacción ACID** (si algo falla, revierte todo). Al terminar
imprime los **totales de control** (conteos por tabla y sumas de montos) y las anomalías.

Conexión configurable por variables de entorno sin recompilar: `GALAX_DB_URL`,
`GALAX_DB_USER`, `GALAX_DB_PASS` (por defecto apuntan al contenedor local).

### Decisiones de traducción aplicadas
- `usuario.id_admin_creador = 0` → `NULL`; `venta.id_cliente = 0/ausente` → `NULL`.
- `producto.categoria` (texto) → `id_categoria` (FK); `precioCompra` → `costo_promedio`.
- `item_venta`: se descarta `idAdminAutoriza` (no existe columna en el ERP).
- `movimiento_stock.precio_compra_unit`: sólo se conserva en los `INGRESO`.
- Producto `Cifrut` (id 12, borrado físicamente en el TPS pero referenciado por
  movimientos) se **recrea como INACTIVO** para no romper la FK.
- `historial_precio`: 2 filas con precio `1.0E10` (artefacto de prueba del TPS, excede
  `DECIMAL(10,2)`) se **omiten y reportan** como anomalías.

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

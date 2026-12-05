# Minimarket_ERP

Aplicación de escritorio para gestionar un minimarket. El proyecto, desarrollado para el curso de Sistemas Empresariales, amplía un punto de venta existente para que caja, inventario, compras, finanzas y recursos humanos trabajen sobre la misma base de datos.

## Qué se construyó

| Área | Funcionalidades |
| --- | --- |
| **Ventas y clientes** | Punto de venta, turnos de caja, devoluciones, promociones y fidelización. |
| **Inventario** | Registro de lotes, control de vencimientos, bajas, valorización y sugerencias de reposición. |
| **Compras** | Proveedores, órdenes con aprobación, recepción de mercadería y cuentas por pagar. |
| **Finanzas** | Gastos, flujo de caja, presupuesto y reportes derivados de las operaciones. |
| **Recursos humanos** | Registro de empleados, asistencia, planilla y evaluación de desempeño. |

El cajero entra directamente al punto de venta. Administración y gerencia tienen una interfaz de supervisión con acceso a los módulos según el rol.

## Cómo se construyó

- **Java 17 y Swing, con MVC.** Las vistas están en `galax.erp.vista`, la lógica de los flujos en `galax.erp.controlador` y las entidades de negocio en `galax.erp.dominio`. Las vistas del punto de venta y de administración comparten el mismo modelo.
- **JDBC y PostgreSQL.** Los DAO encapsulan el acceso a datos. Operaciones como el cobro y la recepción de mercadería agrupan cambios de varias tablas en una transacción. Se usa `BigDecimal` en Java y valores decimales en SQL para los importes.
- **Stock y caja integrados.** El punto de venta prioriza los lotes con vencimiento más cercano (FEFO). La recepción incorpora los lotes al inventario; el cobro registra la venta y actualiza el stock.
- **Comprobantes e informes.** Los reportes se exportan a PDF (OpenPDF) y Excel (Apache POI). La emisión de comprobantes se separa del cobro: primero se registra la venta, luego se procesa el comprobante, de modo que un fallo del proveedor no deshace el cobro. El entorno local usa simulación por defecto; la consulta de identidad y la emisión con Nubefact son integraciones opcionales.

Los libros de ventas y compras y los indicadores fiscales son reportes de gestión derivados de las operaciones registradas. El proyecto no implementa contabilidad de partida doble ni genera declaraciones oficiales.

## Demo local

Requisitos: **JDK 17 o posterior**, **Docker Compose** y un entorno de escritorio. Desde la raíz del repositorio, en PowerShell:

```powershell
docker compose up -d
docker compose ps
```

Cuando PostgreSQL figure como `healthy`, compila y abre la aplicación:

```powershell
$fuentes = Get-ChildItem galax-tps/src -Recurse -Filter *.java -File | ForEach-Object { Resolve-Path -Relative $_.FullName }
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out @fuentes
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

Un volumen nuevo se inicializa con el esquema y los datos de demostración. Para probar el punto de venta, usa la cuenta local `cajero01` (contraseña `cajero01`); para explorar los módulos de administración, `admin` (contraseña `admin1234`). Estas cuentas son solo para la demo. PostgreSQL queda disponible en el puerto local `5433`. No necesitas un IDE ni credenciales de servicios externos.

## Código y datos

- [`galax-tps/src/`](galax-tps/src/): código Java, con `galax.Main` como punto de entrada.
- [`galax-tps/lib/`](galax-tps/lib/): dependencias Java incluidas para compilar.
- [`sql/esquema.sql`](sql/esquema.sql): definición ejecutable del modelo de datos.
- [`sql/datos.sql`](sql/datos.sql): datos de demostración cargados en el primer arranque.
- [`docker-compose.yml`](docker-compose.yml): entorno local de PostgreSQL.

## Contexto de desarrollo

[`CLAUDE.md`](CLAUDE.md) conserva el contexto original de trabajo: la evolución del TPS al ERP, las decisiones de arquitectura y la forma de organizar el desarrollo. Es una referencia histórica; las instrucciones vigentes para ejecutar el proyecto están en este README.

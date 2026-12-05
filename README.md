# Minimarket_ERP

## ¿Qué problema resuelve?

En un minimarket, una venta, una recepción de mercadería y un gasto afectan a más de un área. Si caja, inventario y compras llevan registros separados, cuesta saber qué se vendió, cuánto stock queda y qué pagos están pendientes. El proyecto amplía un sistema de ventas (TPS) a un ERP de escritorio que comparte la misma base de datos entre cinco módulos.

## ¿Qué hace?

- **Ventas y clientes:** registra cobros y devoluciones, gestiona turnos de caja, promociones y puntos de fidelización.
- **Inventario:** controla existencias por lote, vencimientos, bajas y sugerencias de reposición. Al vender perecibles, prioriza el lote que vence primero (FEFO).
- **Compras:** registra proveedores, órdenes y recepciones parciales, con cuentas por pagar cuando corresponde.
- **Finanzas:** reúne gastos, flujo de caja, presupuestos y comprobantes. La venta queda registrada antes de procesar la boleta electrónica; la demostración de abajo usa comprobantes simulados.
- **Recursos humanos:** registra empleados, asistencia, planilla y evaluaciones.

## ¿Cuál fue mi participación?

Fue el proyecto final de **Sistemas Empresariales** y lo desarrollamos en equipo. Fui el coordinador: organicé el reparto de tareas, delegué actividades y revisé el trabajo integrado. En la revisión final probé y corregí el trabajo entregado por el equipo.

## ¿Con qué se construyó?

**Java 17 y Swing** para la aplicación de escritorio, **PostgreSQL y JDBC** para los datos, y **Docker Compose** para levantar la base local. El código separa vistas, controladores y acceso a datos mediante MVC y DAO. El cobro y la recepción agrupan cambios relacionados en transacciones; los montos se trabajan con `BigDecimal`.

Usé asistentes de IA como apoyo para definir requisitos, diseñar diagramas e interfaces e implementar partes del sistema. El trabajo incluyó precisar lo que necesitábamos, revisar las propuestas y probar el resultado. El [`CLAUDE.md`](CLAUDE.md) original conserva contexto histórico del desarrollo; las instrucciones vigentes de arranque están abajo.

## ¿Cómo se ve?

Capturas de la aplicación en un entorno aislado, con productos, usuarios y operaciones de demostración ficticios.

**Punto de venta:** ticket con tres productos antes de cobrar.

![Punto de venta con tres productos y total de la compra](docs/capturas/punto-de-venta.png)

<details>
<summary>Ver inventario y comprobantes</summary>

**Inventario:** stock por lote con fechas de vencimiento.

![Inventario con lotes y fechas de vencimiento](docs/capturas/inventario-lotes.png)

**Comprobantes:** en la captura se usó el modo de simulación; la boleta de esa venta aparece en Finanzas.

![Vista de comprobantes con la boleta simulada de la venta de demostración](docs/capturas/comprobantes.png)

</details>

## ¿Cómo se prueba?

No hay una demo en línea. Para ejecutarlo localmente en Windows, necesitas **JDK 17 o posterior**, Docker Desktop con **Docker Compose** y acceso al repositorio. Desde la raíz del proyecto en PowerShell:

```powershell
docker compose up -d
docker compose ps
```

Cuando el servicio `db` figure como `healthy`, compila y abre la aplicación desde la misma carpeta:

```powershell
$fuentes = Get-ChildItem galax-tps/src -Recurse -Filter *.java -File | ForEach-Object { Resolve-Path -Relative $_.FullName }
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out @fuentes
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

En una instalación nueva con los datos de demo incluidos, usa `cajero01` / `cajero01` para entrar al punto de venta o `admin` / `admin1234` para explorar los módulos. Las cuentas son solo para la demo local. Puedes registrar una venta en efectivo y luego buscar la boleta `SIMULADO` en **Finanzas → Comprobantes**. No necesitas una cuenta de facturación externa.

## ¿En qué estado está?

**Proyecto académico con demo local.** Integra los cinco módulos en una aplicación de escritorio; no es un servicio desplegado ni un sistema de facturación activo en producción.

## ¿Qué mejoraría?

1. Añadir pruebas automáticas para verificar que un cobro actualice venta y stock, y que una recepción parcial actualice lotes y la cuenta por pagar sin dejar registros a medias.
2. Separar los datos de demostración de cualquier importación y usar un conjunto íntegramente ficticio que pueda reiniciarse sin tocar la base de trabajo.
3. Incorporar un flujo de recuperación de comprobantes fallidos, con estados visibles y reintento controlado, sin duplicar la venta ni la numeración.

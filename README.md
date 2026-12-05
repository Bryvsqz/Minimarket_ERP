# Minimarket_ERP

Aplicación de escritorio para un minimarket. Una venta cambia el inventario y una recepción de mercadería puede generar una cuenta por pagar. Si cada área maneja sus propios registros, responder cuánto queda en stock o qué pagos están pendientes cuesta más. El proyecto parte de un sistema de ventas (TPS) y lo amplía a un ERP con una base de datos compartida.

Lo desarrollamos en equipo como proyecto final de **Sistemas Empresariales**. Tiene una demo local; no es un servicio desplegado ni un sistema de facturación en producción.

## Una operación, cinco áreas conectadas

- **Ventas y clientes:** cobros, devoluciones, turnos de caja, promociones y fidelización.
- **Inventario:** existencias por lote, vencimientos, bajas y reposición. Al vender perecibles, prioriza el lote que vence primero (FEFO).
- **Compras:** proveedores, órdenes y recepciones parciales, con cuentas por pagar cuando corresponde.
- **Finanzas:** gastos, flujo de caja, presupuestos y comprobantes. La venta queda registrada antes de procesar la boleta electrónica.
- **Recursos humanos:** empleados, asistencia, planilla y evaluaciones.

Este ticket y las vistas de inventario y finanzas corresponden a una venta en un entorno aislado, con productos y cuentas ficticios.

![Punto de venta con tres productos y el total antes de cobrar](docs/capturas/punto-de-venta.png)

<details>
<summary>Ver inventario por lote y la boleta simulada</summary>

![Inventario con lotes y fechas de vencimiento](docs/capturas/inventario-lotes.png)

![Boleta simulada de la venta, disponible en Finanzas](docs/capturas/comprobantes.png)

</details>

## Del TPS al ERP

Fui el coordinador del equipo: repartí tareas, delegué actividades y revisé y corregí lo que íbamos integrando hasta la entrega final.

La aplicación usa **Java 17 y Swing**, **PostgreSQL con JDBC** y **Docker Compose** para la base local. Separa las vistas, los controladores y el acceso a datos mediante MVC y DAO. El cobro y la recepción agrupan los cambios relacionados en transacciones; los montos se calculan con `BigDecimal`.

Usé IA como apoyo para definir requisitos, diseñar diagramas e interfaces e implementar partes del sistema. Mi trabajo también fue precisar lo que necesitábamos, revisar las propuestas y probar el resultado. El [`CLAUDE.md`](CLAUDE.md) original conserva ese contexto histórico; los pasos vigentes de arranque están aquí.

## Ejecutar en Windows

Necesitas **JDK 17 o posterior**, Docker Desktop con **Docker Compose** y acceso al repositorio. Desde la raíz del proyecto en PowerShell:

```powershell
docker compose up -d
docker compose ps
```

Cuando `db` figure como `healthy`, compila y abre la aplicación desde la misma carpeta:

```powershell
$fuentes = Get-ChildItem galax-tps/src -Recurse -Filter *.java -File | ForEach-Object { Resolve-Path -Relative $_.FullName }
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out @fuentes
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

En una instalación nueva con los datos de demo incluidos, usa `cajero01` / `cajero01` para entrar al punto de venta o `admin` / `admin1234` para explorar los módulos. Puedes registrar una venta en efectivo y buscar la boleta `SIMULADO` en **Finanzas → Comprobantes**. No se necesita una cuenta de facturación externa para la demo local.

## Próximos pasos

1. Automatizar las pruebas de cobro y recepción parcial para comprobar que venta, lotes, stock y cuentas por pagar se actualicen sin dejar registros a medias.
2. Separar la demo de cualquier importación y usar datos íntegramente ficticios que se puedan reiniciar sin tocar la base de trabajo.
3. Incorporar un flujo de recuperación de comprobantes fallidos, con estados visibles y reintento controlado, sin duplicar ventas ni numeración.

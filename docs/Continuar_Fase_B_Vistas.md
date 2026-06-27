# Continuación — Fase B: vistas Swing como cascarón navegable

> Prompt auto-contenido para abrir una sesión nueva y limpia de Claude Code
> (pensado para **Sonnet 4.6, esfuerzo medio**). Copia el bloque o di:
> "lee `docs/Continuar_Fase_B_Vistas.md` y sigue desde ahí".

---

Continúo el proyecto **ERP Galax** (curso Sistemas Empresariales, UPAO). Actúa como
Senior Software Architect y dev full-stack; explica decisiones y comenta en español la
lógica compleja. Antes de un cambio amplio, propón un plan corto y espera mi visto bueno.

## Estado al iniciar Fase B (2026-06-26)

- **TPS terminado** (Java Swing, MVC, **sin Maven/Gradle**). Línea base **aceptada: NO
  modificar sin indicación**. Sus simplificaciones son deliberadas, no defectos.
- **BD del ERP (PostgreSQL 15.3 en Docker, `localhost:5433`): diseñada, implementada y
  poblada.** 34 tablas + 1 vista. Conexión: db `galax_erp`, user `galax`/`galax123`.
  Levantar: `docker compose up -d`.
- **Fase A TERMINADA y verificada** (commits en rama `main`). Existe la capa de
  persistencia y el dominio del ERP en **`galax-tps/src/galax/erp/**`** (paquetes nuevos,
  sin tocar el TPS):
  - `galax.erp.persistencia`: `ConnectionManager`, `BaseDAO` (transacción ACID +
    helpers), `PersistenciaException`.
  - `galax.erp.dominio`: **34 POJOs** con `BigDecimal` y validaciones en setters,
    alineados al esquema físico. **Son la fuente de verdad de los tipos para las vistas.**
  - `galax.erp.persistencia.dao`: DAOs de inserción (migración) — se ampliarán en Fase C.
  - `galax.erp.migracion.MigradorTPS`: migración `.txt → BD` ya ejecutada.
- **Interfaces:** **43 mockups HTML** en `docs/mockups/` (espejo 1:1 para Swing) + `index.html`.
  Diseño cerrado. **Son el espejo visual de cada pantalla a construir.**

## Orden de trabajo (3 fases). Esta sesión = Fase B

- **Fase A — HECHA:** dominio + persistencia + migración.
- **Fase B — ESTA SESIÓN:** implementar **todas** las vistas Swing como **cascarón
  navegable**, construidas sobre los POJOs de `galax.erp.dominio` y con *controllers*
  **stub** (sin lógica de negocio). Los 43 mockups son el espejo.
- **Fase C:** cablear la lógica (DAO → controller → vista) **módulo por módulo**.

## Reglas de oro de Fase B (CRÍTICAS — evitan rehacer en Fase C)

1. **Cascarón navegable, NO lógica.** Toda interacción que requiera negocio/persistencia
   queda como método **`// TODO Fase C`** en el controller stub. La navegación entre
   pantallas SÍ funciona; los datos no se cargan de la BD todavía.
2. **Las vistas usan los POJOs reales** de `galax.erp.dominio` (tipos como `Producto`,
   `OrdenCompra`, etc.), **no** datos hardcodeados sueltos. Para poblar tablas/formularios
   usa listas de POJOs de ejemplo construidas con sus setters, o un método
   `cargarDatos()` vacío con `// TODO Fase C: traer del DAO`.
3. **Estilo: reutilizar `GalaxTheme` + FlatLaf.** NO inventar estilos ni paletas. El
   `GalaxTheme` (`galax-tps/src/galax/util/GalaxTheme.java`) es la fuente única de estilo;
   los mockups ya reflejan esa identidad (burgundy sobrio). Minimalismo visual: un solo
   canal para cada estado (no duplicar color + texto para lo mismo).
4. **NO modificar el TPS.** Las vistas del ERP viven en un árbol nuevo (ver Arquitectura);
   se pueden *leer* las vistas del TPS como referencia de patrón, pero no se editan.
5. **Cotejar cada pantalla** contra su mockup, contra los criterios del RF
   (`docs/Requerimientos_Funcionales.md` / `docs/Historias_Usuario.md`) y contra el esquema
   físico (`sql/esquema.sql`): **no inventar campos** que no estén en la BD ni en el POJO.
6. Login con **tokenización**: el TPS ya tiene `TokenManager`; en Fase B se deja el
   enganche listo (el cableado real es Fase C).

## Leer al entrar (lectura SELECTIVA y barata — no explores todo)

Obligatorio:
- `CLAUDE.md` y la memoria del proyecto (se cargan solas).
- `docs/Interfaces_ERP.md` → sistema de diseño, navegación RBAC, dashboards, las 7 Must.
- `docs/Mapa_Pantallas_ERP.md` → inventario de pantallas por módulo, **rol** y **prioridad**
  (Must/Should/Could). **Fuente de verdad de qué pantallas hay y quién las ve.**
- `galax-tps/src/galax/util/GalaxTheme.java` → estilo a reutilizar.
- 1-2 vistas Swing del TPS como molde de patrón:
  `galax-tps/src/galax/view/cajero/POSView.java` y
  `galax-tps/src/galax/view/admin/InventarioView.java`.
- Los POJOs del módulo que toque, en `galax-tps/src/galax/erp/dominio/`.

Por parte: solo los **mockups del módulo** correspondiente (lista abajo). **No** hace falta
releer FileManager, los DAOs de migración, los `.txt` ni el esquema completo.

## Stack y cómo compilar/ejecutar (sin Maven)

- Java Swing + FlatLaf (`galax-tps/lib/flatlaf-3.5.4.jar`). Driver JDBC también en `lib/`
  (no se usa en Fase B, pero está).
- Punto de entrada nuevo del ERP a crear en B0: `galax.erp.MainERP` (lanza el shell del ERP,
  análogo a `galax.Main` del TPS pero para el marco ERP).
- Compilar (desde la raíz del proyecto):
  ```bash
  javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out \
        -sourcepath galax-tps/src galax-tps/src/galax/erp/MainERP.java
  ```
- Ejecutar:
  ```bash
  java -cp "galax-tps/out;galax-tps/lib/*" galax.erp.MainERP
  ```
  (En Windows el separador del classpath es `;`. La app Swing requiere entorno gráfico.)

## Arquitectura propuesta de la capa de vista (definir en B0)

Árbol nuevo, sin tocar el TPS:
- `galax.erp.vista` → `MainFrame`/shell, navegación RBAC de 3 niveles, paneles por módulo.
- `galax.erp.vista.<modulo>` → pantallas de cada módulo (ventas, inventario, compras,
  finanzas, rrhh).
- `galax.erp.controlador` → controllers **stub** (métodos `// TODO Fase C`).
- Reutilizar `GalaxTheme`, `Validator`, `TokenManager` del TPS (solo lectura/uso, sin editar).

## Segmentación de Fase B (una parte por sesión; compactar entre partes)

Cada parte termina con: **compila** (`javac …`) y **arranca** (`MainERP` navega a las
pantallas nuevas). Al cerrar una parte → `git commit` → `/compact` → siguiente.

### B0 · Marco + molde  *(recomendado: esfuerzo alto / Opus — fija el patrón)*
Construir el esqueleto que todas las demás partes copian:
- `MainERP` + `MainFrame` (shell), navegación RBAC unificada de 3 niveles.
- Dashboards (placeholder navegable):
  `galax_navegacion_unificada_rbac.html`, `galax_dashboard_administrador.html`,
  `galax_dashboard_gerente_torre_control.html`, `galax_dashboard_modulo_ventas.html`,
  `galax_dashboard_modulo_inventario.html`, `galax_dashboard_modulo_compras.html`,
  `galax_dashboard_modulo_finanzas.html`, `galax_dashboard_modulo_rrhh.html`.
- **1 pantalla piloto completa** (sugerido: `galax_pos_extendido.html` o una lista CRUD
  como `galax_proveedores_lista.html`) que fije EL PATRÓN de: tabla, formulario/diálogo,
  binding a POJO, controller stub, estilo. Las B1-B5 replican este molde.

### B1 · Ventas / CRM
`galax_pos_extendido.html`, `galax_pos_canje_puntos.html`, `galax_pos_bloqueo_fefo.html`,
`galax_clientes_lista.html`, `galax_cliente_ficha_crm.html`, `galax_promociones_lista.html`,
`galax_promocion_editor.html`, `galax_fidelizacion_config.html`, `galax_metas_venta.html`,
`galax_segmentos_config.html`.
POJOs: `Venta`, `ItemVenta`, `Cliente`, `Promocion`, `MovimientoPuntos`, `MetaVenta`, `Segmento`.

### B2 · Inventario / Almacén
`galax_ingreso_mercaderia_lote.html`, `galax_control_lotes_fefo.html`,
`galax_valorizacion_inventario.html`, `galax_bajas_lista.html`, `galax_baja_registro.html`,
`galax_reposicion_sugerencia.html`.
POJOs: `Producto`, `Lote`, `BajaInventario`, `MovimientoStock`.

### B3 · Compras / Aprovisionamiento
`galax_proveedores_lista.html`, `galax_proveedor_dialogo_edicion.html`,
`galax_ordenes_compra_lista.html`, `galax_orden_compra_editor.html`,
`galax_aprobacion_ordenes_bandeja.html`, `galax_aprobacion_orden_detalle.html`,
`galax_recepcion_mercaderia.html`, `galax_cuentas_pagar_lista.html`, `galax_pago_cxp.html`.
POJOs: `Proveedor`, `ProductoProveedor`, `OrdenCompra`, `DetalleOrdenCompra`, `Recepcion`,
`DetalleRecepcion`, `CuentaPorPagar`, `Pago`.

### B4 · Finanzas / Contabilidad
`galax_estado_resultados_margen.html`, `galax_gastos_lista.html`, `galax_gasto_registro.html`,
`galax_flujo_caja.html`, `galax_presupuesto_ejecucion.html`.
POJOs: `Gasto`, `Presupuesto` (+ vista `vw_margen_item` para FIN-01, ya en el esquema).

### B5 · Recursos Humanos
`galax_empleados_lista.html`, `galax_empleado_dialogo_edicion.html`,
`galax_asistencia_control.html`, `galax_planilla.html`, `galax_evaluacion_desempeno.html`.
POJOs: `Empleado`, `Asistencia`, `Planilla`, `DetallePlanilla`, `Evaluacion`, `DetalleEvaluacion`.

> Las pantallas básicas del TPS que el ERP reusa/extiende (login, POS base, gestión de
> productos, usuarios, cierre de caja, devoluciones, reimpresión, reportes) y su prioridad
> Must/Should/Could están en `docs/Mapa_Pantallas_ERP.md`: **cotéjalo en B0** para no omitir
> ninguna ni duplicar.

## Cómo trabajamos
- Una parte (B0…B5) por sesión. Al terminar: commit + `/compact` + siguiente.
- Antes de un cambio amplio: plan corto y espera mi visto bueno.
- Cotejar cada pantalla contra mockup + criterios del RF + esquema físico. No inventar campos.
- B0 fija el molde con cuidado; B1-B5 lo replican (ideal para Sonnet 4.6 medio).

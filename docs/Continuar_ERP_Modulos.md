# Continuación — Hacer crecer el TPS hacia el ERP, módulo por módulo (Camino A)

> Prompt auto-contenido para abrir una sesión nueva y limpia de Claude Code.
> Copia el bloque o di: "lee `docs/Continuar_ERP_Modulos.md` y sigue desde ahí".

---

Continúo el proyecto **ERP Galax** (curso Sistemas Empresariales, UPAO). Actúa como
Senior Software Architect y dev full-stack; explica decisiones y comenta en español la
lógica compleja. Antes de un cambio amplio, propón un plan corto y espera mi visto bueno.

## La idea central (Camino A)

**El TPS NO se reemplaza: se hace crecer hasta ser el ERP.** Un solo programa, un solo
login, un solo menú, una sola base de datos. El TPS es la base que evoluciona in-place:
sus clases **se modifican** para reconectarlas a PostgreSQL, y se le **añaden** los módulos
nuevos. No son dos sistemas.

## Arquitectura: MVC (igual que el TPS, se mantiene al crecer)

- **Modelo** = `galax.erp.dominio` (entidades/POJOs en BigDecimal) + `galax.erp.persistencia`
  (acceso a datos, patrón DAO sobre JDBC).
- **Vista** = `galax.erp.vista` (Swing) — *se crea en M0*.
- **Controlador** = `galax.erp.controlador` (lógica de negocio; orquesta DAO ↔ vista) —
  *se crea en M0*.

La lógica de negocio vive en el controlador, **nunca** en la vista (igual que el TPS).

## Progreso (actualizado 2026-07-02)

**Hecho y verificado** (compila + smoke + render offscreen contra la BD):
- **M0** — cimientos: shell RBAC de 3 niveles, login+token con rol GERENTE, gestión de
  usuarios, dashboards navegables.
- **M1 · Ventas / CRM + POS** — migrado al patrón de PESTAÑAS in-shell (`VentasModuloView`):
  Resumen · Ventas · Clientes · Promociones · Fidelización · Metas + POS del cajero.
- **M2 · Inventario / Almacén** — migrado al patrón de pestañas in-shell (commit `b1c9984`,
  `InventarioModuloView`): Resumen · Catálogo · Lotes · Valorización · Bajas · Reposición.
  Valorización con **fecha de corte histórica** (stock reconstruido del audit trail
  `movimiento_stock`), reposición con **config compartida** con el dashboard.
- **M3 · Compras / Aprovisionamiento** — migrado al patrón de pestañas in-shell
  (`ComprasModuloView`): Resumen (dashboard real: KPIs + compras por rango + OC por estado
  + gasto por proveedor + CxP próximas) · Proveedores · Órdenes de compra · Recepción ·
  Cuentas por pagar. La **bandeja de aprobación del Gerente vive DENTRO de "Órdenes de
  compra"** (lista única con acciones por rol: Aprobar/Rechazar sobre PENDIENTE_APROBACION
  + filtro rápido "Por aprobar"). La pestaña **Recepción** (RF-COM-03) es la worklist de
  OCs recibibles que abre `RecepcionMercaderiaDialog` (transaccional). Backend nuevo:
  `ComprasDAO` + `ComprasConsultaController` (solo lectura). Jubilados los JFrames
  `ProveedoresView`, `OrdenesCompraView`, `AprobacionOrdenesView`, `CuentasPorPagarView`;
  sus modales viven como diálogos top-level (`ProveedorEditorDialog`,
  `OrdenCompraEditorDialog`, `RecepcionMercaderiaDialog`, `PagoCxPDialog`).
- **M4 · Finanzas / Contabilidad** — migrado al patrón de pestañas in-shell
  (`FinanzasModuloView`, 7 pestañas): Resumen (dashboard real: KPIs del mes + ingresos vs.
  egresos por rango + composición del gasto + mini estado de resultados + barra de
  presupuesto) · Estado de resultados · Gastos · Flujo de caja · Presupuesto · **Libros** ·
  **Fiscal**. Los 4 tabs del viejo `FinanzasView` (jubilado) son ahora paneles autónomos
  con su propio `PeriodoSelector`. **Agregados de nota (contabilidad DERIVADA, sin doble
  partida):** Libros = libro de ventas (tickets de ventas COBRADAS) + libro de compras
  (recepciones) con base/IGV derivados del total; Fiscal = IGV (débito vs. crédito fiscal,
  saldo a pagar/a favor), renta estimada y balance simplificado + utilidad neta + ROI/ROE.
  Tasas en `parametro` (`tasa_igv`, `tasa_renta`; defaults 18 % y 29.5 %).
- **Dedup del núcleo de entrada de stock** — `InventarioController.aplicarEntradaStock`
  (lote si perecible + stock + costo promedio ponderado + `movimiento_stock`) es ahora el
  ÚNICO camino de entrada: lo usan el ingreso directo de M2 (rotulado "Ingreso directo
  (sin orden)") y la recepción de M3. **Fix de paso:** la auto-aprobación de OC bajo el
  umbral ahora registra resolutor y fecha (`registrarResolucion`) — antes violaba el CHECK
  de `orden_compra`.

**Patrón vigente** (M1/M2 lo fijan; M3–M5 deben adoptarlo):
- Navegación por **pestañas dentro de la MISMA shell** con
  `galax.erp.vista.componentes.PestanasModulo` + **breadcrumb** ("Dashboard › Módulo ›
  Pestaña"). Un `XxxModuloView` (JPanel) reemplaza al `DashboardModuloPanel` genérico en
  `MainShell`. **NO abrir ventanas para navegar**; los diálogos modales se reservan para
  edición/registro (nuevo, editar, ingreso, baja, pago…).
- Reutilizar `Componentes` (kpiPlano, pill, barra, estilizarTabla), `Fmt` (formato es-PE),
  `PanelColumna` (scroll vertical sin recorte a la derecha) y **XChart** para los dashboards.
- El **Resumen** de cada módulo es su dashboard real (KPIs + gráficos), no un placeholder.
- **Referencia a copiar:** `VentasModuloView` / `InventarioModuloView` y sus paneles de pestaña
  (`ResumenInventarioPanel`, `ValorizacionPanel`, `ReposicionPanel`, `CatalogoPanel`, …).

**Pendiente — backend/vistas YA EXISTEN como JFrames en el patrón VIEJO → migrar:**
- **M5 · RR.HH.** sigue registrado en `MainShell` con `DashboardModuloPanel` +
  `accionesRRHH()` que abre el JFrame `RrhhView` (y `UsuariosView`). Sus DAOs/POJOs/
  controlador están hechos. Falta crear `RrhhModuloView` con pestañas (Resumen · Empleados
  · Asistencia · Planilla · Evaluación [+ Usuarios]), reconectar los 4 tabs de `RrhhView`
  como paneles de pestaña y jubilar el JFrame (conservando los diálogos de edición).

## Estado al iniciar (2026-06-26)

- **TPS terminado** (Java Swing, MVC, **sin Maven/Gradle**), hoy en `galax.*`
  (`galax.Main`, `galax.model.entities`/`dao`, `galax.controller`, `galax.view`,
  `galax.util`). Persiste en archivos `.txt` vía `FileManager`.
- **BD del ERP (PostgreSQL 15.3 en Docker): diseñada, implementada y POBLADA.** 34 tablas
  + 1 vista. Conexión: `localhost:5433`, db `galax_erp`, user `galax`/`galax123`.
  Levantar: `docker compose up -d`. Esquema: `sql/esquema.sql`.
- **Datos del TPS YA migrados** a la BD y verificados (`galax.erp.migracion.MigradorTPS`,
  un solo uso, ya cumplido).
- **Fase A HECHA** — base sobre la que se construye todo (NO rehacer):
  - `galax.erp.persistencia`: `ConnectionManager`, `BaseDAO` (transacción ACID
    `enTransaccion` + helpers de PreparedStatement), `PersistenciaException`.
  - `galax.erp.dominio`: **34 POJOs con `BigDecimal`** y validaciones en setters, espejo
    del esquema. **Es el dominio oficial del sistema** (reemplaza a las entidades del TPS).
  - `galax.erp.persistencia.dao`: DAOs **solo de inserción** (se usaron en la migración).
    **Hay que ampliarlos a CRUD** (buscar/listar/actualizar/borrado lógico) por módulo.
- **43 mockups HTML** en `docs/mockups/` (espejo 1:1 para Swing). Diseño cerrado.

## Reglas de oro

1. **Camino A:** el TPS se modifica. Al reconectar un módulo, su código pasa de
   `FileManager`(archivos) + `galax.model.entities`(double) → `galax.erp.persistencia`(JDBC)
   + `galax.erp.dominio`(BigDecimal). **Preservar la lógica de negocio probada** del TPS
   (cálculo de vuelto, arqueo de caja, consolidación de ítems, FEFO conceptual); solo
   cambia de dónde salen/entran los datos.
2. **Montos en `BigDecimal`** (nunca double). Operaciones multi-tabla (cobro, recepción de
   compra) **transaccionales** con `BaseDAO.enTransaccion`.
3. **Estilo:** reutilizar `GalaxTheme` + FlatLaf (fuente única). No inventar paletas.
4. **Convivencia durante la transición:** mantener el sub-paquete `galax.erp.*`. Las
   entidades viejas del TPS (`galax.model.entities`, double) **siguen vivas hasta que su
   módulo se reconecte**; entonces se jubilan. No mezclar ambas versiones en un mismo flujo.
5. **Cotejar** cada pantalla contra su mockup + criterios del RF
   (`docs/Requerimientos_Funcionales.md` / `docs/Historias_Usuario.md`) + esquema físico
   (`sql/esquema.sql`). **No inventar campos** que no estén en la BD ni en el POJO.
6. **No "corregir"** las simplificaciones deliberadas del TPS, salvo donde un RF las extienda.
7. Login con **tokenización** (`TokenManager` ya existe): reconectar contra la BD, sumando
   el rol **GERENTE** (3.er rol del ERP, ausente en el TPS).

## Leer al entrar (SELECTIVO y barato — no explores todo)

- `CLAUDE.md` + memoria del proyecto (se cargan solas).
- `docs/Mapa_Pantallas_ERP.md` → inventario de pantallas por módulo, **rol** y **prioridad**
  (Must/Should/Could). **Fuente de verdad de qué hay y quién lo ve.**
- `docs/Interfaces_ERP.md` → sistema de diseño, navegación RBAC, dashboards.
- `galax-tps/src/galax/util/GalaxTheme.java` → estilo a reutilizar.
- Por módulo: la(s) vista(s) del TPS a reconectar + los mockups nuevos + los POJOs de
  `galax.erp.dominio` involucrados (listados abajo).

**No** hace falta releer `FileManager`, el migrador ni los `.txt`.

## Stack y cómo compilar/ejecutar (sin Maven)

Java Swing + FlatLaf (`galax-tps/lib/flatlaf-3.5.4.jar`) + driver JDBC
(`galax-tps/lib/postgresql-42.7.11.jar`) + XChart para los gráficos
(`galax-tps/lib/xchart-3.8.7.jar`) + Ikonli para los íconos (pack Feather:
`galax-tps/lib/ikonli-core-12.4.0.jar`, `ikonli-swing-12.4.0.jar`,
`ikonli-feather-pack-12.4.0.jar`; fachada en `galax.util.Iconos`).
Requiere la BD levantada (`docker compose up -d`).

```bash
# Compilar toda la app desde la raíz del proyecto (galax.Main arrastra lo que usa):
javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out \
      -sourcepath galax-tps/src galax-tps/src/galax/Main.java
# Ejecutar (en Windows el separador del classpath es ';'):
java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
```

El punto de entrada sigue siendo `galax.Main` (evoluciona en M0 para arrancar contra la BD).

## Recorrido por módulos (cada módulo = vista + lógica + persistencia JUNTAS)

Cada módulo cierra con: **compila** + **arranca** + la pantalla **funciona contra la BD**.
Al terminar un módulo → `git commit` → `/compact` → siguiente.

### M0 · Cimientos del sistema unificado  *(hacer primero; fija el patrón)*
- Ampliar los DAO de `galax.erp.persistencia.dao` a **CRUD** (empezar por `UsuarioDAO`).
- Reconectar **autenticación**: `AuthController`/`LoginView` contra la BD; añadir rol
  **GERENTE**; mantener `TokenManager`.
- **Shell + navegación RBAC de 3 niveles** y dashboards (placeholder navegable):
  `galax_navegacion_unificada_rbac.html`, `galax_dashboard_administrador.html`,
  `galax_dashboard_gerente_torre_control.html`, `galax_dashboard_modulo_*.html` (5).
- Evolucionar `galax.Main` para abrir el shell tras el login (en vez de la `AdminView`/POS
  sueltas del TPS).
- **Gestión de usuarios** (reconectar `UsuariosView` + `UsuarioController` a la BD).
- Este módulo define EL PATRÓN (DAO CRUD → controller → vista contra POJO) que copian M1-M5.

### M1 · Ventas / CRM
- **Reconectar (TPS):** `POSView`, `PantallaClienteView`, `CierreCajaView`,
  `DevolucionesView`, `ReimpresionView`; controllers `VentaController`, `CajaController`,
  `DevolucionController`. El **cobro** debe ser transaccional (venta + ítems + ticket +
  stock + turno).
- **Añadir (mockups):** `galax_pos_extendido`, `galax_pos_canje_puntos`,
  `galax_pos_bloqueo_fefo`, `galax_clientes_lista`, `galax_cliente_ficha_crm`,
  `galax_promociones_lista`, `galax_promocion_editor`, `galax_fidelizacion_config`,
  `galax_metas_venta`, `galax_segmentos_config`.
- **POJOs:** Venta, ItemVenta, Ticket, Turno, Cliente, Promocion, MovimientoPuntos,
  MetaVenta, Segmento.

### M2 · Inventario / Almacén
- **Reconectar (TPS):** `InventarioView`, `EditarProductoDialog`, `IngresoMercaderiaDialog`,
  `AlertasStockDialog`; `InventarioController`. Producto: categoría como FK, `costo_promedio`.
- **Añadir:** `galax_ingreso_mercaderia_lote`, `galax_control_lotes_fefo`,
  `galax_valorizacion_inventario`, `galax_bajas_lista`, `galax_baja_registro`,
  `galax_reposicion_sugerencia`.
- **POJOs:** Producto, Lote, MovimientoStock, BajaInventario, Categoria.

### M3 · Compras / Aprovisionamiento  *(✅ MIGRADO a pestañas — ver Progreso)*
- **Hecho:** `ComprasModuloView` con pestañas **Resumen** (dashboard real) · **Proveedores** ·
  **Órdenes de compra** (con la bandeja de aprobación del Gerente integrada como acciones por
  rol) · **Recepción** (worklist de OCs recibibles → `RecepcionMercaderiaDialog`,
  transaccional) · **Cuentas por pagar**. Backend de consulta: `ComprasDAO` +
  `ComprasConsultaController`. Aprobación del Gerente sobre el **umbral** (parámetro
  `umbral_aprobacion_oc`); la auto-aprobación bajo umbral registra resolutor y fecha.
- Mockups cubiertos: `galax_dashboard_modulo_compras`, `galax_proveedores_lista`,
  `galax_proveedor_dialogo_edicion`, `galax_ordenes_compra_lista`, `galax_orden_compra_editor`,
  `galax_aprobacion_ordenes_bandeja`, `galax_aprobacion_orden_detalle`,
  `galax_recepcion_mercaderia`, `galax_cuentas_pagar_lista`, `galax_pago_cxp`.

### M4 · Finanzas / Contabilidad  *(✅ MIGRADO a pestañas + AGREGADOS — ver Progreso)*
- **Hecho:** `FinanzasModuloView` con 7 pestañas: **Resumen** (dashboard real) · **Estado de
  resultados** · **Gastos** · **Flujo de caja** · **Presupuesto** · **Libros** · **Fiscal**.
  Mockups cubiertos: `galax_dashboard_modulo_finanzas`, `galax_estado_resultados_margen`,
  `galax_gastos_lista`, `galax_gasto_registro`, `galax_flujo_caja`,
  `galax_presupuesto_ejecucion`.
- **Agregados implementados** (contabilidad DERIVADA; sin libro mayor / doble partida):
  1. **Libros** (pestaña): libro de ventas + libro de compras con base/IGV derivados y
     totales de ingresos/egresos del período.
  2. **Fiscal** (pestaña): IGV (débito vs. crédito fiscal, saldo a pagar/a favor) + renta
     estimada + balance simplificado, utilidad neta, ROI/ROE. Tasas en `parametro`.
  3. **Pendiente (opcional):** cuentas por cobrar en cuotas (espejo de CxP) — requiere
     tablas nuevas; descartado por ahora para no tocar el esquema.
  > **Facturación local + IGV** (numeración boleta/factura) es también un agregado de nota,
  > pero **extiende el módulo Ventas** (POS), no Finanzas; las APIs RENIEC/SUNAT quedan como
  > opcional final. Ver la memoria `project-erp-alcance-opcionales` para la lista completa.

### M5 · Recursos Humanos  *(todo nuevo)*
- `galax_empleados_lista`, `galax_empleado_dialogo_edicion`, `galax_asistencia_control`,
  `galax_planilla`, `galax_evaluacion_desempeno`.
- **POJOs:** Empleado, Asistencia, Planilla, DetallePlanilla, Evaluacion, DetalleEvaluacion.

> **Transversal:** Reportes del TPS (`ReportesView`, `ReporteController`, `ExportPDF`,
> `ExportExcel`) se reconectan al reconectar su módulo de origen. Cotejar siempre
> `docs/Mapa_Pantallas_ERP.md` para no omitir pantallas ni duplicar.

## Cómo trabajamos
- Un módulo (M0…M5) a la vez. Al terminar: commit + `/compact` + siguiente.
- Antes de un cambio amplio: plan corto y espera mi visto bueno.
- M0 fija el patrón con cuidado; M1-M5 lo replican.
- Sugerencia de modelo: M0 con esfuerzo alto (define el molde); M1-M5 con Sonnet 4.6 medio.

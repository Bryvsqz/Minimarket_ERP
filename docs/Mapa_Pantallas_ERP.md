# Mapa de Pantallas del ERP – Galax

Inventario de interfaces del ERP, trazable con los 20 RF y las capacidades del
TPS que migran. Es la **fuente de verdad de qué pantallas se construyen y para
qué rol**. Complementa a `Requerimientos_Funcionales.md` (qué hace el sistema)
y a `Modelo_Datos_ERP.md` (dónde se guardan los datos).

> Medio de diseño: mockups de alta fidelidad generados en Claude Code con los
> tokens reales de `GalaxTheme` (paleta burgundy, Segoe UI, header/cards/tablas).
> Cada mockup sirve de **espejo** para construir luego la vista Swing 1:1.
> Los 19 mockups están **exportados como HTML autónomos** en `docs/mockups/`
> (galería navegable: `docs/mockups/index.html`).

## Convenciones

**Prioridad**
- **Must / Should / Could** — prioridad del RF que origina la pantalla.
- **Núcleo** — capacidad que ya existe en el TPS y migra al ERP (no está entre
  los 20 RF, pero debe existir).
- **Plus** — Dashboard (valor agregado de supervisión).

**Origen** — trazabilidad: el código `RF-XXX-NN`, o `TPS: NombreVista` cuando
hereda una vista actual del TPS.

---

## 1. Transversales / estructura

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Login (token + 3 roles) | TPS: `LoginView` | Todos | Núcleo |
| Shell unificada con menú de módulos (RBAC) | TPS: `AdminView` (extiende) | Admin, Gerente | Núcleo |
| Dashboard general (contenido según el rol) | Nuevo | Admin, Gerente | Plus |
| Dashboards de módulo (Ventas, Inventario, Compras, Finanzas, RR.HH.) | Nuevo | Admin, Gerente | Plus |
| Reportes y exportación PDF/Excel | TPS: `ReportesView` | Admin, Gerente | Núcleo |

## 2. Ventas / CRM

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Punto de venta (cobro) | TPS: `POSView` | Cajero | Núcleo |
| Pantalla de cliente (display) | TPS: `PantallaClienteView` | Cajero | Núcleo |
| Cierre de caja | TPS: `CierreCajaView` | Cajero, Admin | Núcleo |
| Devoluciones | TPS: `DevolucionesView` | Cajero, Admin | Núcleo |
| Reimpresión de ticket | TPS: `ReimpresionView` | Cajero, Admin | Núcleo |
| Gestión de clientes / ficha CRM | TPS (registro) + RF-VEN-01/03 | Admin, Cajero | Should |
| Promociones | RF-VEN-02 | Admin | Should |
| Configuración de fidelización (puntos) | RF-VEN-01 | Admin | Should |
| Configuración de segmentos | RF-VEN-03 | Admin | Could |
| Metas de venta | RF-VEN-04 | Gerente | Should |

> El **canje de puntos** y la **aplicación de promociones** no son pantallas
> nuevas: ocurren dentro del POS. Se diseñan como extensión de `POSView`.

## 3. Inventario / Almacén

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Catálogo de productos | TPS: `InventarioView` / `EditarProductoDialog` | Admin | Núcleo |
| Ingreso de mercadería (lote + vencimiento) | TPS: `IngresoMercaderiaDialog` + RF-INV-01 | Admin | **Must** |
| Control de lotes y vencimientos (FEFO) | RF-INV-01 | Admin | **Must** |
| Alertas de stock | TPS: `AlertasStockDialog` | Admin | Núcleo |
| Valorización de inventario (costo prom.) | RF-INV-02 | Admin, Gerente | Should |
| Bajas de inventario (merma/vencido) | RF-INV-03 | Admin | Should |
| Sugerencia de reposición | RF-INV-04 | Admin | Could |

## 4. Compras / Aprovisionamiento

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Maestro de proveedores | RF-COM-01 | Admin | **Must** |
| Órdenes de compra (lista + edición) | RF-COM-02 | Admin | **Must** |
| Aprobación de órdenes (bandeja) | RF-COM-02 | Gerente | **Must** |
| Recepción de mercadería | RF-COM-03 | Admin | Should |
| Cuentas por pagar | RF-COM-04 | Admin, Gerente | Could |

## 5. Finanzas / Contabilidad

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Estado de resultados / margen bruto | RF-FIN-01 | Gerente, Admin | **Must** |
| Gastos operativos | RF-FIN-02 | Admin | Should |
| Flujo de caja | RF-FIN-03 | Gerente, Admin | Could |
| Presupuesto vs ejecución | RF-FIN-04 | Gerente | Could |

## 6. Recursos Humanos

| Pantalla | Origen | Rol(es) | Prioridad |
|----------|--------|---------|-----------|
| Maestro de empleados | RF-RH-01 | Admin | **Must** |
| Gestión de usuarios (cuenta de acceso) | TPS: `UsuariosView` (+ vínculo a empleado) | Admin | Núcleo |
| Control de asistencia | RF-RH-02 | Admin, Gerente | Should |
| Planilla | RF-RH-03 | Admin | Should |
| Evaluación de desempeño | RF-RH-04 | Admin (registra), Gerente (aprueba) | Could |

---

## Resumen

**~40 pantallas**: 11 Núcleo, 7 Must, 10 Should, 6 Could, 6 Plus (1 dashboard general adaptado por rol + 5 dashboards de módulo).
Ya diseñado: el **marco** (login + shell unificada + dashboard general + 5 dashboards de módulo) y las **7 Must**.

## Arquitectura de navegación (RBAC, 3 niveles)

Tras el login (valida token y rol), el sistema deriva según el rol. El **Cajero**
conserva su `POSView` dedicada (velocidad en caja, sin menú de módulos).
**Administrador** y **Gerente** comparten **la misma shell con el mismo menú de
módulos**; el rol no cambia qué módulos se ven, sino las **acciones** disponibles
dentro de cada uno y el **contenido del dashboard** (control de acceso por rol).

Navegación de 3 niveles para Admin/Gerente:

1. **Dashboard general** — Admin: operativo (pendientes del día, accesos rápidos).
   Gerente: torre de control (KPIs globales + "ruta del negocio"
   Compras→Inventario→Ventas→Finanzas→RR.HH. + tendencia de ventas).
2. **Dashboard de módulo** — al entrar a un módulo (o por drill-down desde el
   general): panel gráfico del módulo (KPIs + gráficos con selector de rango
   temporal Día / Semana / Mes / Año / Histórico).
3. **Pantallas operativas** — las listas y formularios del módulo.

Permisos por rol (las pantallas de decisión del Gerente viven **dentro** de su
módulo, no en un menú aparte):

| Módulo | Administrador | Gerente |
|--------|---------------|---------|
| Ventas / CRM | Promos, clientes, precios | + define metas (VEN-04) |
| Inventario | Catálogo, ingresos, lotes, bajas | Consulta / supervisa |
| Compras | Crea OC, proveedores, recepción | + aprueba OC sobre umbral (COM-02) |
| Finanzas | Registra gastos, ve reportes | + define presupuesto (FIN-04) |
| RR. HH. | Empleados, usuarios, asistencia, planilla | + aprueba evaluaciones (RH-04) |

## Orden de diseño de las 7 Must

Sigue la cadena de valor Compras → Inventario → Finanzas, para reutilizar
componentes (tablas maestro-detalle, selector de productos):

- [x] 1. Maestro de proveedores · `RF-COM-01`
- [x] 2. Orden de compra · `RF-COM-02`
- [x] 3. Aprobación de órdenes (Gerente) · `RF-COM-02`
- [x] 4. Ingreso de mercadería con lote/vencimiento · `RF-INV-01`
- [x] 5. Control de lotes y FEFO · `RF-INV-01`
- [x] 6. Estado de resultados / margen · `RF-FIN-01`
- [x] 7. Maestro de empleados · `RF-RH-01`

## Estado de implementación (código)

_Actualizado: 2026-07-02._ Patrón vigente: navegación por **pestañas dentro de la shell**
(`PestanasModulo` + breadcrumb), un `XxxModuloView` por módulo; los diálogos modales se
reservan para edición/registro. Ver `docs/Continuar_ERP_Modulos.md`.

- **M0 cimientos** (shell RBAC, login+token, usuarios, dashboards): ✅ hecho.
- **M1 Ventas / CRM + POS**: ✅ hecho y migrado a pestañas (`VentasModuloView`).
- **M2 Inventario / Almacén**: ✅ hecho y migrado a pestañas (`InventarioModuloView`,
  commit `b1c9984`): Resumen · Catálogo · Lotes · Valorización (fecha de corte histórica) ·
  Bajas · Reposición.
- **M3 Compras**: ✅ hecho y migrado a pestañas (`ComprasModuloView`): Resumen (dashboard
  real) · Proveedores · Órdenes de compra (bandeja de aprobación del Gerente integrada
  como acciones por rol) · Recepción (RF-COM-03, worklist + diálogo transaccional) ·
  Cuentas por pagar. JFrames jubilados; modales promovidos a diálogos top-level.
- **M4 Finanzas**: ✅ hecho y migrado a pestañas (`FinanzasModuloView`, 7 pestañas):
  Resumen (dashboard real) · Estado de resultados · Gastos · Flujo de caja · Presupuesto ·
  **Libros** (libro de ventas/compras con base+IGV derivados) · **Fiscal** (IGV
  débito/crédito, renta estimada, balance simplificado + ROI/ROE). `FinanzasView` jubilado.
- **M5 RR.HH.**: ⏳ hecho como `RrhhView` (JFrame); **falta migrar** a pestañas.

## Estado (diseño)

_Última actualización: 2026-06-24._

- **Paso 1 — mapa de pantallas + arquitectura de navegación:** completo (2026-06-18); navegación revisada a **RBAC unificada de 3 niveles** (2026-06-24).
- **Paso 2 — marco visual:** completo (2026-06-24) — navegación unificada, dashboard general (Admin + Gerente) y los 5 dashboards de módulo.
- **Paso 3 — 7 pantallas Must:** diseñadas (2026-06-24). Pendiente reubicar 2 a la nav unificada: aprobación de órdenes → pestaña de Compras; estado de resultados → sección de Finanzas.
- **Cambio de BD asociado:** `orden_compra` ganó `observacion` + estado `RECHAZADA` (flujo de rechazo del Gerente); reflejado en `esquema.sql`, `Modelo_Datos_ERP.md` y `galax_erp.dbml`.
- **Pendiente de diseño:** los Should/Could operativos (13 RF) y el detalle de especificación en `Interfaces_ERP.md`.
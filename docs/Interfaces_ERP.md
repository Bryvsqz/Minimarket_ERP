# Especificación de Interfaces del ERP – Galax

Documento consolidado del **diseño de interfaces** del ERP Galax. Recoge el sistema
visual, la arquitectura de navegación, los dashboards y la especificación de las
pantallas, con trazabilidad a los requerimientos funcionales y al modelo de datos.

- **Qué construir** → `Requerimientos_Funcionales.md` (los 20 RF).
- **Qué pantallas y para qué rol** → `Mapa_Pantallas_ERP.md` (inventario).
- **Dónde se guardan los datos** → `Modelo_Datos_ERP.md` + `sql/esquema.sql`.
- **Cómo se ven** → este documento.

> **Medio.** Los mockups son de alta fidelidad, generados en Claude Code con los
> tokens reales de `GalaxTheme` (HTML interactivo, con gráficos Chart.js en los
> dashboards). Son el **espejo 1:1** para construir luego la vista Java Swing. No
> se incrustan aquí por ser interactivos; este documento es su especificación.

_Última actualización: 2026-06-24._

---

## 1. Sistema de diseño

Fuente única de estilo: `galax-tps/src/galax/util/GalaxTheme.java`. El ERP **reutiliza
y extiende** el tema del TPS; no se crea un estilo nuevo.

| Token | Valor | Uso |
|-------|-------|-----|
| Acción primaria (burgundy) | `#9B2C2C` | CTA, barra de marca, foco, series principales |
| Acción crítica | `#781919` | Anular, rechazar |
| Secundario (pizarra) | `#495057` | Acciones secundarias, series comparativas |
| Acento dorado | `#C19A3C` | Totales / foco puntual |
| Éxito / Advertencia | `#288246` / `#C18223` | Estados del sistema |
| Fondos | `#F8F9FA` / `#FFFFFF` | Página / paneles |
| Texto | `#1A2028` / `#6C757D` | Principal / secundario |
| Borde | `#DEE2E6` | Bordes y separadores |
| Tipografía | Segoe UI | Toda la UI |

Componentes base (de `GalaxTheme`): header con barra burgundy de 4 px + logo "GALAX",
cards con borde sutil, tablas con zebra striping, chips de estado, botones
primario / crítico / secundario / ghost.

**Principio de minimalismo visual:** un solo canal por dato. El estado se comunica
con un único chip de color (no se duplica con atenuado de fila + pill).

---

## 2. Arquitectura de navegación (RBAC, 3 niveles)

Tras el login (valida token y rol), el sistema deriva según el rol:

- **Cajero** → `POSView` dedicada (sin menú de módulos; prioriza velocidad en caja).
- **Administrador** y **Gerente** → **misma shell, mismo menú de módulos**. El rol no
  cambia *qué* módulos se ven, sino las **acciones** dentro de cada uno y el
  **contenido del dashboard** (control de acceso por rol).

Tres niveles para Admin/Gerente:

1. **Dashboard general** (adaptado por rol).
2. **Dashboard de módulo** (panel gráfico; drill-down desde el general o al entrar al módulo).
3. **Pantallas operativas** (listas y formularios).

Permisos por rol — las pantallas de decisión del Gerente viven **dentro** de su módulo:

| Módulo | Administrador | Gerente |
|--------|---------------|---------|
| Ventas / CRM | Promos, clientes, precios | + define metas (VEN-04) |
| Inventario | Catálogo, ingresos, lotes, bajas | Consulta / supervisa |
| Compras | Crea OC, proveedores, recepción | + aprueba OC sobre umbral (COM-02) |
| Finanzas | Registra gastos, ve reportes | + define presupuesto (FIN-04) |
| RR. HH. | Empleados, usuarios, asistencia, planilla | + aprueba evaluaciones (RH-04) |

---

## 3. Dashboards

### 3.1 Dashboard general

| Rol | Contenido |
|-----|-----------|
| **Administrador** (operativo) | KPIs del día (ventas, tickets, stock bajo, lotes por vencer), lista "requiere tu atención" (stock bajo, lotes por vencer, OC rechazada, OC en borrador) y accesos rápidos. |
| **Gerente** (torre de control) | KPIs globales (ventas vs meta, margen, OC por aprobar, caja), la **"ruta del negocio"** Compras→Inventario→Ventas→Finanzas→RR.HH. (cada eslabón abre su módulo) y la tendencia de ventas de los últimos 6 meses. |

### 3.2 Dashboards de módulo

Cada módulo tiene un panel gráfico (nivel 2) con un patrón común: breadcrumb
(`Dashboard › Módulo`), sub-pestañas (`Resumen` + pantallas operativas), KPIs,
gráficos (Chart.js) y, en los gráficos de serie, un **selector de rango temporal**
(Día / Semana / Mes / Año / Histórico).

| Módulo | Contenido principal |
|--------|---------------------|
| Ventas / CRM | Ventas por período, métodos de pago (dona), top productos, avance de meta |
| Finanzas | Ingresos vs. egresos (serie), composición del gasto, estado de resultados, presupuesto |
| Inventario | Entradas vs. salidas, valor por categoría, próximos a vencer, sugerencia de reposición |
| Compras | Compras por período, OC por estado, gasto por proveedor, cuentas por pagar |
| RR. HH. | Costo de planilla, planilla por cargo, asistencia del mes, evaluaciones |

> Parte de los indicadores de Finanzas, Inventario, Compras y RR. HH. dependen de
> RF Should/Could aún no implementados (ver §6). El layout ya los contempla; se
> llenan con datos reales al construir esos RF.

---

## 4. Pantallas Must (especificación)

Las 7 pantallas de los 5 RF "Must". Patrón general: **vista de lista + diálogo de
edición** (igual que el TPS), salvo las analíticas.

### 4.1 Maestro de proveedores · `RF-COM-01` · Administrador

Vista de lista (búsqueda, filtro por estado, "Nuevo proveedor") + diálogo de
alta/edición. Tabla `proveedor` (+ puente `producto_proveedor`).

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Crear/editar/buscar/inactivar; RUC 11 dígitos, único | Lista + diálogo (RUC validado, único) | `proveedor.ruc CHAR(11)` UNIQUE, CHECK `^[0-9]{11}$` |
| Producto ↔ uno o más proveedores con precio de costo de referencia | Diálogo → "Productos que suministra" | `producto_proveedor.precio_costo_ref` |
| No eliminar con OC; inactivar conservando trazabilidad | Acción `Inactivar` (no `Eliminar`) + aviso | `proveedor.estado` |

Campos del diálogo (espejo exacto del esquema): `razon_social`, `ruc`, `contacto`,
`telefono`, `condicion_pago` (CONTADO/CREDITO), `estado`. **No** hay email ni días
de crédito en el modelo.

### 4.2 Orden de compra · `RF-COM-02` · Administrador

Lista de OC (con estados) + editor (cabecera + líneas). Tablas `orden_compra` y
`detalle_orden_compra`.

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Crear OC con proveedor, productos, cantidades, costos; total automático | Editor (líneas `cant. × costo`, total derivado) | `detalle_orden_compra`, `orden_compra.total` |
| Sobre umbral → "pendiente de aprobación"; bajo umbral → Admin la envía | Banner + botón condicional (`Enviar a aprobación` / `Enviar al proveedor`) | `parametro.umbral_aprobacion_oc = 1000.00` |
| No se envía sobre umbral sin aprobación del Gerente | El flujo lo impide; registro en pantalla #4.3 | `orden_compra.estado` |

Estados (chips) = dominio de `orden_compra.estado`. El subtotal de línea no se
almacena: se deriva.

### 4.3 Aprobación de órdenes · `RF-COM-02` · Gerente

Bandeja (cola de OC sobre umbral) + detalle de revisión (solo lectura) con
`Aprobar` / `Rechazar`.

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Solo el Gerente aprueba | Bandeja en la shell del Gerente | — |
| Aprobación registrada con usuario y fecha | Aviso de registro; CHECK de coherencia | `orden_compra.id_gerente_aprueba` + `fecha_aprobacion` |
| No se envía sin aprobación | Ciclo `BORRADOR → PENDIENTE_APROBACION → APROBADA → ENVIADA` | `orden_compra.estado` |

**Decisión de modelo (2026-06-24):** se añadió el estado `RECHAZADA` y la columna
`observacion` (motivo obligatorio al rechazar). El comentario es opcional al
aprobar y obligatorio al rechazar (validación dinámica de la UI).

### 4.4 Ingreso de mercadería con lote/vencimiento · `RF-INV-01` · Administrador

Diálogo de ingreso. Si el producto es perecible, exige lote y vencimiento.

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Perecible → obliga lote y vencimiento; sin ellos no guarda | Sección condicional con campos `*` + validación | `producto.es_perecible`, `lote.numero_lote`, `lote.fecha_vencimiento` |
| (FEFO al vender) | Pantalla #4.5 + POS | `lote`, índice `idx_lote_fefo` |

El ingreso crea un registro en `lote` (`UNIQUE (id_producto, numero_lote)`), escribe
un `movimiento_stock` tipo `INGRESO` y recalcula `producto.costo_promedio` (INV-02).
Operación transaccional (ACID).

### 4.5 Control de lotes y FEFO · `RF-INV-01` · Administrador

Tablero de lotes ordenado por vencimiento (FEFO), con resumen (por vencer / vencidos).

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Listar lotes ≤ 30 días e impedir vender vencidos | Clasificación (ámbar ≤30 d, rojo vencido); bloqueo de venta en POS | `lote.fecha_vencimiento`, `lote.estado` |
| Base FEFO | Orden ascendente por vencimiento | `idx_lote_fefo (id_producto, fecha_vencimiento)` |

`Por vencer` y `Vigente` son **clasificaciones derivadas** (fecha vs. hoy); solo
`Vencido` coincide con un estado almacenado.

### 4.6 Estado de resultados / margen · `RF-FIN-01` · Gerente / Administrador

Pantalla analítica. Estado de resultados (P&L) + margen por categoría, sobre la
vista `vw_margen_item`.

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Ventas netas, CMV y margen bruto del período | P&L superior | `vw_margen_item` |
| Margen por producto y categoría; mayor/menor rentabilidad | Tabla por categoría (orden por %, badges) + drill-down | `vw_margen_item` (agrupado) |
| Incorporar gastos → resultado del período | **Parcial**: línea atenuada (depende de FIN-02) | requiere tabla `gasto` (no existe aún) |

El margen cuenta solo ventas `COBRADA` y el costo es a `costo_promedio`.

### 4.7 Maestro de empleados · `RF-RH-01` · Administrador

Lista + diálogo. Separa la persona (`empleado`) de su cuenta de acceso (`usuario`).

| Criterio de aceptación | Resuelto en | BD |
|------------------------|-------------|-----|
| Registrar/editar/inactivar; DNI validado, único | Lista + diálogo (DNI 8 dígitos, único) | `empleado.dni CHAR(8)` UNIQUE |
| Vincular a una cuenta de usuario, separando dato laboral y acceso | Diálogo → sección "Cuenta de acceso" (1:0..1) | `empleado.id_usuario` UNIQUE → `usuario` |
| No eliminar con historial; inactivar | Acción `Inactivar` + aviso | `empleado.estado` |

El `cargo` (puesto laboral) es distinto del `rol` (permiso de acceso): viven en
tablas separadas.

---

## 5. Decisiones de diseño

- **Navegación unificada (RBAC).** Un solo menú para Admin y Gerente; el rol modula
  acciones y contenido, no la visibilidad de módulos.
- **Dashboards de 3 niveles** con drill-down general → módulo → pantallas; gráficos
  Chart.js y selector de rango temporal en las series.
- **Fidelidad al modelo.** Cada pantalla se cotejó contra los criterios de
  aceptación del RF y el esquema físico; no se inventan campos.
- **Cambio de BD asociado.** `orden_compra` ganó `observacion` + estado `RECHAZADA`
  (reflejado en `esquema.sql`, `Modelo_Datos_ERP.md` y `galax_erp.dbml`).
- **Contabilidad derivada** (sin libro mayor ni doble partida): los reportes se
  calculan desde ventas/compras/gastos.

---

## 6. Pendientes

- **Reubicar 2 pantallas** a la navegación unificada: aprobación de órdenes →
  pestaña de Compras; estado de resultados → sección de Finanzas.
- **Pantallas Should/Could** (13 RF): POS extendido (FEFO/puntos/promos), recepción
  (COM-03), gastos (FIN-02), flujo de caja (FIN-03), presupuesto (FIN-04),
  asistencia (RH-02), planilla (RH-03), evaluación (RH-04), clientes/CRM, promos,
  metas, segmentos, valorización, bajas, reposición.
- **Dependencias de datos** para completar dashboards: FIN-02 (gastos), RH-03
  (planilla → "personal"), FIN-04 (presupuesto), COM-04 (cuentas por pagar).
- **Opcionales que suben nota** (post-base): ver `Mapa_Pantallas_ERP.md` y la
  memoria de alcance. Facturación local primero; APIs RENIEC/SUNAT al final.

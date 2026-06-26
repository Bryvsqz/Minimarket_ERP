# Modelo de Datos del ERP Galax — Esquema lógico

**Fase:** Diseño. **Alcance:** base completa del TPS (10 tablas migradas) + los **20 RF** (5 Must + 9 Should + 6 Could). **34 tablas + 1 vista**, espejo de `sql/esquema.sql`.
**Motor objetivo:** PostgreSQL. **Convención:** español, `snake_case`.
**Montos:** `DECIMAL` (nunca `double`). **Eliminaciones:** lógicas (campo `estado`), nunca físicas.

> Este documento es el puente entre el modelo ER conceptual y el script SQL (DDL).
> Aquí se fijan columnas, tipos, llaves primarias (PK), llaves foráneas (FK) y
> restricciones. El siguiente entregable es el `esquema.sql` ejecutable.

## RF cubiertos en esta versión

| RF | Módulo | Qué habilita en el modelo |
|---|---|---|
| RF-INV-01 (Must) | Inventario | Tabla `lote` con vencimiento; FEFO vía `item_venta.id_lote` |
| RF-COM-01 (Must) | Compras | `proveedor` + puente `producto_proveedor` |
| RF-COM-02 (Must) | Compras | `orden_compra` + `detalle_orden_compra`, umbral de aprobación |
| RF-FIN-01 (Must) | Finanzas | `producto.costo_promedio` + vista de margen (no es tabla) |
| RF-RH-01 (Must) | RRHH | `empleado` separado de `usuario`, vínculo 1:0..1 |
| RF-VEN-01 (Should) | Ventas | `cliente.saldo_puntos`, `movimiento_puntos`, parámetros de fidelización |
| RF-VEN-02 (Should) | Ventas | `promocion` + `item_venta.id_promocion` |
| RF-VEN-04 (Should) | Ventas | `meta_venta` (avance derivado de las ventas) |
| RF-VEN-03 (Could) | Ventas | `cliente.segmento` + `segmento` (reglas) |
| RF-INV-02 (Should) | Inventario | `producto.costo_promedio` (valorización; ya existía) |
| RF-INV-03 (Should) | Inventario | `baja_inventario` |
| RF-INV-04 (Could) | Inventario | derivado de la rotación (sin tabla nueva) |
| RF-COM-03 (Should) | Compras | `recepcion` + `detalle_recepcion` |
| RF-COM-04 (Could) | Compras | `cuenta_por_pagar` + `pago` |
| RF-FIN-02 (Should) | Finanzas | `gasto` |
| RF-FIN-03 (Could) | Finanzas | derivado de ventas/compras/gastos (sin tabla) |
| RF-FIN-04 (Could) | Finanzas | `presupuesto` |
| RF-RH-02 (Should) | RRHH | `asistencia` |
| RF-RH-03 (Should) | RRHH | `planilla` + `detalle_planilla` |
| RF-RH-04 (Could) | RRHH | `evaluacion` + `detalle_evaluacion` |

## Base del TPS — completa

Las 10 tablas operativas del TPS ya están migradas: además del núcleo, se incluyen
`turno`, `ticket`, `devolucion`, `movimiento_stock` e `historial_precio` (ver sección
"Tablas operativas del TPS" más abajo). `venta.id_turno` ya enlaza con `turno` por FK.

---

## Diccionario de datos

### `categoria` — catálogo de categorías de producto
Sustituye los 8 valores fijos del TPS por una tabla gestionable (necesario para FIN-01).

| Columna | Tipo | Restricción |
|---|---|---|
| `id_categoria` | SERIAL | **PK** |
| `nombre` | VARCHAR(40) | NOT NULL, UNIQUE |
| `estado` | VARCHAR(8) | CHECK in ('ACTIVO','INACTIVO'), DEFAULT 'ACTIVO' |

*Semilla:* ABARROTES, SNACKS, BEBIDAS, LICORES, LÁCTEOS, HIGIENE, LIMPIEZA, OTROS.

### `usuario` — cuenta de acceso (login), NO la persona
| Columna | Tipo | Restricción |
|---|---|---|
| `id_usuario` | SERIAL | **PK** |
| `usuario` | VARCHAR(20) | NOT NULL, UNIQUE, CHECK longitud 3–20 |
| `password_hash` | CHAR(64) | NOT NULL (SHA-256 hex) |
| `rol` | VARCHAR(15) | CHECK in ('CAJERO','ADMINISTRADOR','GERENTE') |
| `estado` | VARCHAR(8) | CHECK in ('ACTIVO','INACTIVO'), DEFAULT 'ACTIVO' |
| `fecha_creacion` | TIMESTAMP | DEFAULT now() |
| `id_admin_creador` | INT | FK→`usuario`(id_usuario), NULL |

> **Cambio respecto al TPS:** se agrega el rol `GERENTE` (antes solo CAJERO/ADMINISTRADOR).

### `empleado` — la persona / dato laboral (RF-RH-01)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_empleado` | SERIAL | **PK** |
| `dni` | CHAR(8) | NOT NULL, UNIQUE, CHECK `~ '^[0-9]{8}$'` |
| `nombres` | VARCHAR(80) | NOT NULL |
| `apellidos` | VARCHAR(80) | NOT NULL |
| `cargo` | VARCHAR(40) | NOT NULL |
| `tipo_contrato` | VARCHAR(30) | NOT NULL |
| `fecha_ingreso` | DATE | NOT NULL |
| `remuneracion_base` | DECIMAL(10,2) | CHECK >= 0 |
| `estado` | VARCHAR(8) | CHECK in ('ACTIVO','INACTIVO'), DEFAULT 'ACTIVO' |
| `id_usuario` | INT | FK→`usuario`(id_usuario), **UNIQUE**, NULL |

> `id_usuario` UNIQUE + nullable = relación **1:0..1**: cada empleado puede tener a lo
> sumo una cuenta, y un mismo usuario no se asigna a dos empleados.

### `cliente`
| Columna | Tipo | Restricción |
|---|---|---|
| `id_cliente` | SERIAL | **PK** |
| `dni` | CHAR(8) | UNIQUE, CHECK `~ '^[0-9]{8}$'` |
| `nombres_apellidos` | VARCHAR(120) | NOT NULL |
| `fecha_registro` | TIMESTAMP | DEFAULT now() |
| `saldo_puntos` | INT | CHECK >= 0, DEFAULT 0 (RF-VEN-01) |
| `segmento` | VARCHAR(12) | CHECK in ('NUEVO','RECURRENTE','PREFERENTE'), DEFAULT 'NUEVO' (RF-VEN-03) |

> **Corrige PD-7 del AS-IS:** ahora el DNI se valida en la BD, no solo en la vista.
> `saldo_puntos` y `segmento` se añaden con los RF Should/Could (ver sección de extensiones).

### `proveedor` (RF-COM-01)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_proveedor` | SERIAL | **PK** |
| `ruc` | CHAR(11) | NOT NULL, UNIQUE, CHECK `~ '^[0-9]{11}$'` |
| `razon_social` | VARCHAR(120) | NOT NULL |
| `contacto` | VARCHAR(80) | NULL |
| `telefono` | VARCHAR(20) | NULL |
| `condicion_pago` | VARCHAR(30) | CHECK in ('CONTADO','CREDITO') |
| `estado` | VARCHAR(8) | CHECK in ('ACTIVO','INACTIVO'), DEFAULT 'ACTIVO' |

> No se elimina un proveedor con órdenes asociadas: se inactiva (RF-COM-01).

### `producto`
| Columna | Tipo | Restricción |
|---|---|---|
| `id_producto` | SERIAL | **PK** |
| `codigo_barras` | VARCHAR(30) | NOT NULL, UNIQUE |
| `nombre` | VARCHAR(80) | NOT NULL |
| `id_categoria` | INT | NOT NULL, FK→`categoria`(id_categoria) |
| `precio_venta` | DECIMAL(10,2) | CHECK > 0 |
| `costo_promedio` | DECIMAL(12,4) | CHECK >= 0, DEFAULT 0 |
| `stock` | INT | CHECK >= 0, DEFAULT 0 |
| `stock_minimo` | INT | CHECK >= 0, DEFAULT 0 |
| `es_perecible` | BOOLEAN | NOT NULL, DEFAULT false |
| `estado` | VARCHAR(8) | CHECK in ('ACTIVO','INACTIVO'), DEFAULT 'ACTIVO' |

> - `costo_promedio` con 4 decimales para el promedio ponderado (FIN-01 / INV-02).
> - `es_perecible` decide si al ingresar mercadería se exige lote+vencimiento (INV-01).
> - `stock` es el total autoritativo (cache mantenido transaccionalmente); para
>   perecibles equivale a la suma de `stock_lote` de sus lotes.

### `producto_proveedor` — tabla puente N:M (RF-COM-01)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_producto` | INT | FK→`producto`, **PK compuesta** |
| `id_proveedor` | INT | FK→`proveedor`, **PK compuesta** |
| `precio_costo_ref` | DECIMAL(12,4) | CHECK >= 0 |

> PK compuesta `(id_producto, id_proveedor)`: impide duplicar la misma pareja.

### `lote` (RF-INV-01)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_lote` | SERIAL | **PK** |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `numero_lote` | VARCHAR(40) | NOT NULL |
| `fecha_vencimiento` | DATE | NOT NULL |
| `stock_lote` | INT | CHECK >= 0 |
| `costo_unitario` | DECIMAL(12,4) | CHECK >= 0 |
| `fecha_ingreso` | DATE | NOT NULL, DEFAULT CURRENT_DATE |
| `estado` | VARCHAR(10) | CHECK in ('ACTIVO','AGOTADO','VENCIDO') |

> - UNIQUE `(id_producto, numero_lote)`.
> - **Índice** `(id_producto, fecha_vencimiento)` → habilita FEFO eficiente
>   (tomar primero el lote que vence antes).

### `orden_compra` (RF-COM-02)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_orden` | SERIAL | **PK** |
| `id_proveedor` | INT | NOT NULL, FK→`proveedor` |
| `fecha_emision` | TIMESTAMP | DEFAULT now() |
| `total` | DECIMAL(12,2) | CHECK >= 0 |
| `estado` | VARCHAR(22) | CHECK (ver lista abajo) |
| `id_usuario_crea` | INT | NOT NULL, FK→`usuario` |
| `id_gerente_aprueba` | INT | FK→`usuario`, NULL (gerente que resuelve: aprueba o rechaza) |
| `fecha_aprobacion` | TIMESTAMP | NULL (fecha de la resolución) |
| `observacion` | VARCHAR(200) | NULL (motivo de la decisión; obligatorio al RECHAZAR) |

> `estado` ∈ {BORRADOR, PENDIENTE_APROBACION, APROBADA, RECHAZADA, ENVIADA,
> RECIBIDA_PARCIAL, RECIBIDA_TOTAL, ANULADA}.
> Si `total` > umbral configurado → estado `PENDIENTE_APROBACION` y solo el
> Gerente la resuelve: al **aprobar** pasa a `APROBADA`; al **rechazar** pasa a
> `RECHAZADA` con motivo en `observacion`. Ambas resoluciones registran
> `id_gerente_aprueba` + `fecha_aprobacion` (lo exige un CHECK).

### `detalle_orden_compra` (RF-COM-02)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_detalle` | SERIAL | **PK** |
| `id_orden` | INT | NOT NULL, FK→`orden_compra` |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `cantidad` | INT | CHECK > 0 |
| `costo_unitario` | DECIMAL(12,4) | CHECK >= 0 |
| `cantidad_recibida` | INT | CHECK >= 0, DEFAULT 0 |

> UNIQUE `(id_orden, id_producto)`. `cantidad_recibida` soporta recepciones
> parciales (lo usará RF-COM-03 más adelante).

### `venta`
| Columna | Tipo | Restricción |
|---|---|---|
| `id_venta` | SERIAL | **PK** |
| `fecha_hora` | TIMESTAMP | NOT NULL, DEFAULT now() |
| `id_cajero` | INT | NOT NULL, FK→`usuario` |
| `id_turno` | INT | FK→`turno`, NULL (se asigna al cobrar) |
| `id_cliente` | INT | FK→`cliente`, NULL |
| `metodo_pago` | VARCHAR(10) | CHECK in ('EFECTIVO','YAPE','PLIN') |
| `total` | DECIMAL(10,2) | CHECK >= 0 |
| `estado` | VARCHAR(10) | CHECK in ('PENDIENTE','COBRADA','ANULADA') |

> **Corrige PD-5/D-7:** `total` en DECIMAL elimina el `14.100000000000001`.

### `item_venta`
| Columna | Tipo | Restricción |
|---|---|---|
| `id_item` | SERIAL | **PK** |
| `id_venta` | INT | NOT NULL, FK→`venta` |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `id_lote` | INT | FK→`lote`, NULL (sólo perecibles, FEFO) |
| `nombre_producto` | VARCHAR(80) | NOT NULL (snapshot histórico) |
| `cantidad` | INT | CHECK > 0 |
| `precio_unitario` | DECIMAL(10,2) | CHECK > 0 |
| `descuento` | DECIMAL(5,2) | CHECK between 0 and 100 |
| `id_promocion` | INT | FK→`promocion`, NULL (RF-VEN-02: promo aplicada, auditoría) |

> `nombre_producto` es una desnormalización **deliberada** (igual que el TPS):
> congela el nombre al momento de la venta para integridad del histórico.
> El `subtotal` NO se almacena: se deriva (`cantidad * precio_unitario * (1 - descuento/100)`).

---

## Tablas operativas del TPS

Tablas que ya existían en el TPS, migradas con `DECIMAL`, FKs y `snake_case`. En su
mayoría son **documentos inmutables** (no se actualizan; se consultan para auditoría).

### `turno` — turno de caja
Un único turno `ABIERTO` a la vez (regla del TPS).

| Columna | Tipo | Restricción |
|---|---|---|
| `id_turno` | SERIAL | **PK** |
| `fecha_apertura` | TIMESTAMP | NOT NULL, DEFAULT now() |
| `fecha_cierre` | TIMESTAMP | NULL (mientras está ABIERTO) |
| `id_usuario_apertura` | INT | NOT NULL, FK→`usuario` |
| `id_usuario_cierre` | INT | FK→`usuario`, NULL |
| `total_efectivo_calc` | DECIMAL(12,2) | esperado por el sistema |
| `total_digital_calc` | DECIMAL(12,2) | — |
| `total_efectivo_contado` | DECIMAL(12,2) | NULL (físico, al cerrar) |
| `diferencia` | DECIMAL(12,2) | NULL (contado − neto efectivo) |
| `num_ventas` | INT | CHECK >= 0 |
| `estado` | VARCHAR(15) | CHECK in ('ABIERTO','CERRADO','CON_DIFERENCIA') |
| `observaciones` | VARCHAR(200) | NULL |

> **PD-17 del AS-IS:** `id_usuario_apertura` puede contener un CAJERO cuando el turno
> se crea automáticamente al cobrar. Es fiel al TPS, no un error.

### `ticket` — comprobante por venta cobrada (1:1 con `venta`)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_ticket` | SERIAL | **PK** |
| `correlativo` | VARCHAR(14) | NOT NULL, UNIQUE (formato `GLX-000001`) |
| `id_venta` | INT | NOT NULL, **UNIQUE**, FK→`venta` |
| `fecha_hora` | TIMESTAMP | NOT NULL, DEFAULT now() |
| `total_cobrado` | DECIMAL(10,2) | CHECK >= 0 |
| `monto_pagado` | DECIMAL(10,2) | CHECK >= 0 |
| `vuelto` | DECIMAL(10,2) | CHECK >= 0, DEFAULT 0 |
| `impreso` | BOOLEAN | NOT NULL, DEFAULT false |

### `devolucion` — REEMBOLSO o CAMBIO (documento inmutable)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_devolucion` | SERIAL | **PK** |
| `id_venta_original` | INT | NOT NULL, FK→`venta` |
| `correlativo_ticket` | VARCHAR(14) | NOT NULL (snapshot) |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `nombre_producto` | VARCHAR(80) | NOT NULL (snapshot) |
| `cantidad` | INT | CHECK > 0 |
| `monto_devolver` | DECIMAL(10,2) | CHECK >= 0 |
| `tipo_resolucion` | VARCHAR(10) | CHECK in ('REEMBOLSO','CAMBIO') |
| `motivo` | VARCHAR(200) | NULL |
| `id_admin` | INT | NOT NULL, FK→`usuario` |
| `nombre_admin` | VARCHAR(80) | NOT NULL (snapshot) |
| `fecha_hora` | TIMESTAMP | NOT NULL, DEFAULT now() |

> **Corrige PD-13:** en SQL el `motivo` ya no puede corromper el archivo (no hay `|`).

### `movimiento_stock` — auditoría de stock (documento inmutable)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_movimiento` | SERIAL | **PK** |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `nombre_producto` | VARCHAR(80) | NOT NULL (snapshot) |
| `tipo` | VARCHAR(15) | CHECK in ('AJUSTE_MANUAL','INGRESO','VENTA','DEVOLUCION','BAJA') |
| `stock_anterior` | INT | CHECK >= 0 |
| `stock_nuevo` | INT | CHECK >= 0 |
| `precio_compra_unit` | DECIMAL(12,4) | NULL, CHECK >= 0 (sólo INGRESO) |
| `id_usuario` | INT | NOT NULL, FK→`usuario` |
| `nombre_usuario` | VARCHAR(80) | NOT NULL (snapshot) |
| `fecha_hora` | TIMESTAMP | NOT NULL, DEFAULT now() |
| `referencia` | VARCHAR(120) | NULL |

### `historial_precio` — cambios de precio venta/compra (documento inmutable)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_historial` | SERIAL | **PK** |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `nombre_producto` | VARCHAR(80) | NOT NULL (snapshot) |
| `pv_anterior` / `pv_nuevo` | DECIMAL(10,2) | CHECK >= 0 (precio venta) |
| `pc_anterior` / `pc_nuevo` | DECIMAL(12,4) | CHECK >= 0 (precio compra) |
| `id_admin` | INT | NOT NULL, FK→`usuario` |
| `nombre_admin` | VARCHAR(80) | NOT NULL (snapshot) |
| `fecha_hora` | TIMESTAMP | NOT NULL, DEFAULT now() |

---

### `parametro` — configuración del sistema (clave/valor)
Necesaria para el umbral de aprobación de órdenes (RF-COM-02) y futuros parámetros
(tasa de puntos, etc.) sin recompilar.

| Columna | Tipo | Restricción |
|---|---|---|
| `clave` | VARCHAR(40) | **PK** |
| `valor` | VARCHAR(120) | NOT NULL |
| `descripcion` | VARCHAR(160) | NULL |

*Semilla:* `umbral_aprobacion_oc` = '1000.00'; y las reglas de fidelización/segmentación
`puntos_por_sol` = '1', `puntos_por_sol_canje` = '100', `canje_minimo_puntos` = '100',
`segmento_periodo_dias` = '90' (RF-VEN-01/03).

---

## Extensiones de los RF Should/Could

16 tablas nuevas reveladas por los mockups de interfaz (`docs/mockups/`) y cotejadas
contra los criterios de cada RF. Mismas convenciones (snake_case, `DECIMAL`, estados
con `CHECK`, snapshots). Contabilidad **derivada**: flujo de caja, valorización y
avance de metas se calculan por consulta, no se almacenan.

### Ventas / CRM

#### `segmento` — reglas de segmentación (RF-VEN-03)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_segmento` | SERIAL | **PK** |
| `nombre` | VARCHAR(12) | NOT NULL, UNIQUE, CHECK in ('NUEVO','RECURRENTE','PREFERENTE') |
| `min_compras` | INT | CHECK >= 0, DEFAULT 0 |
| `min_monto` | DECIMAL(12,2) | CHECK >= 0, DEFAULT 0 |
| `orden_prioridad` | INT | NOT NULL (mayor = se evalúa primero) |

> El segmento de cada `cliente` se recalcula en una ventana de `segmento_periodo_dias`
> (parámetro). *Semilla:* PREFERENTE (≥8 / ≥S/2000), RECURRENTE (≥3 / ≥S/500), NUEVO (resto).

#### `promocion` — promoción aplicada en el POS (RF-VEN-02)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_promocion` | SERIAL | **PK** |
| `nombre` | VARCHAR(80) | NOT NULL |
| `tipo` | VARCHAR(12) | CHECK in ('CATEGORIA','COMBO','VOLUMEN') |
| `id_categoria` | INT | FK→`categoria`, NULL (ámbito) |
| `cantidad_min` | INT | NULL — VOLUMEN: u. mínimas; COMBO: "lleva" |
| `cantidad_paga` | INT | NULL — COMBO: "paga" (2×1 ⇒ lleva 2 paga 1) |
| `porcentaje` | DECIMAL(5,2) | NULL, CHECK 0–100 (CATEGORIA/VOLUMEN) |
| `fecha_inicio` / `fecha_fin` | DATE | NOT NULL, CHECK `fecha_fin >= fecha_inicio` |
| `estado` | VARCHAR(12) | CHECK in ('PROGRAMADA','VIGENTE','VENCIDA','INACTIVA') |

> El estado se deriva de las fechas pero se persiste para permitir `INACTIVA` manual.
> La promo aplicada queda en `item_venta.id_promocion`.

#### `movimiento_puntos` — acumulación / canje (RF-VEN-01)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_mov_puntos` | SERIAL | **PK** |
| `id_cliente` | INT | NOT NULL, FK→`cliente` |
| `tipo` | VARCHAR(10) | CHECK in ('ACUMULA','CANJE') |
| `puntos` | INT | CHECK > 0 |
| `equivalente_soles` | DECIMAL(10,2) | CHECK >= 0, DEFAULT 0 (soles en CANJE) |
| `id_venta` | INT | FK→`venta`, NULL |
| `fecha_hora` | TIMESTAMP | DEFAULT now() |

#### `meta_venta` — meta por período y alcance (RF-VEN-04)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_meta` | SERIAL | **PK** |
| `periodo` | CHAR(7) | NOT NULL ('YYYY-MM') |
| `alcance` | VARCHAR(12) | CHECK in ('GLOBAL','CATEGORIA','CAJERO') |
| `id_categoria` | INT | FK→`categoria`, NULL (si CATEGORIA) |
| `id_cajero` | INT | FK→`usuario`, NULL (si CAJERO) |
| `monto_objetivo` | DECIMAL(12,2) | CHECK > 0 |
| `id_gerente` | INT | NOT NULL, FK→`usuario` |
| `fecha_registro` | TIMESTAMP | DEFAULT now() |

> CHECK condicional: si `alcance`='CATEGORIA' exige `id_categoria`; si 'CAJERO' exige `id_cajero`.
> El avance (monto/%) se deriva de las ventas COBRADA del período.

### Inventario / Almacén

#### `baja_inventario` — merma/vencimiento/daño (RF-INV-03)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_baja` | SERIAL | **PK** |
| `id_producto` | INT | NOT NULL, FK→`producto` |
| `id_lote` | INT | FK→`lote`, NULL (si perecible) |
| `nombre_producto` | VARCHAR(80) | NOT NULL (snapshot) |
| `cantidad` | INT | CHECK > 0 |
| `motivo` | VARCHAR(10) | CHECK in ('VENCIDO','DANADO','MERMA') |
| `costo_unitario` | DECIMAL(12,4) | CHECK >= 0 (costo prom. al dar de baja) |
| `id_responsable` | INT | NOT NULL, FK→`usuario` |
| `nombre_responsable` | VARCHAR(80) | NOT NULL (snapshot) |
| `fecha_hora` | TIMESTAMP | DEFAULT now() |

> Al confirmar, descuenta stock (y del lote) y escribe un `movimiento_stock` tipo `BAJA`.
> La **valorización de inventario** (RF-INV-02) no es tabla: se calcula `stock × costo_promedio`.

### Compras / Aprovisionamiento

#### `recepcion` + `detalle_recepcion` — recepción contra OC (RF-COM-03)
`recepcion`: `id_recepcion` PK · `id_orden` FK→`orden_compra` · `fecha_hora` · `id_usuario`
FK→`usuario` · `observacion`.
`detalle_recepcion`: `id_detalle_recep` PK · `id_recepcion` FK · `id_producto` FK ·
`id_lote` FK NULL (lote creado si perecible) · `cantidad_recibida` CHECK > 0 · `costo_unitario`.

> Soporta recepciones parciales (actualiza `detalle_orden_compra.cantidad_recibida`,
> recalcula `producto.costo_promedio` y mueve `orden_compra.estado` a `RECIBIDA_PARCIAL/TOTAL`).

#### `cuenta_por_pagar` + `pago` — compras a crédito (RF-COM-04)
`cuenta_por_pagar`: `id_cxp` PK · `id_orden` FK · `id_recepcion` FK NULL · `monto` · `saldo`
(CHECK `saldo <= monto`) · `fecha_emision` · `fecha_vencimiento` · `estado` CHECK in
('PENDIENTE','PARCIAL','PAGADA').
`pago`: `id_pago` PK · `id_cxp` FK · `monto` CHECK > 0 · `metodo` CHECK in
('EFECTIVO','TRANSFERENCIA') · `fecha` · `id_usuario` FK.

### Finanzas / Contabilidad

#### `gasto` — gasto operativo (RF-FIN-02)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_gasto` | SERIAL | **PK** |
| `categoria` | VARCHAR(12) | CHECK in ('ALQUILER','SERVICIOS','PERSONAL','OTROS') |
| `monto` | DECIMAL(12,2) | CHECK > 0 |
| `fecha` | DATE | NOT NULL |
| `descripcion` | VARCHAR(160) | NULL |
| `id_usuario` | INT | NOT NULL, FK→`usuario` |
| `fecha_registro` | TIMESTAMP | DEFAULT now() |

> Alimenta el estado de resultados (FIN-01) y el flujo de caja (FIN-03, derivado).

#### `presupuesto` — presupuesto vs ejecución (RF-FIN-04)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_presupuesto` | SERIAL | **PK** |
| `periodo` | CHAR(7) | NOT NULL ('YYYY-MM') |
| `categoria` | VARCHAR(12) | CHECK in ('ALQUILER','SERVICIOS','PERSONAL','OTROS') |
| `monto` | DECIMAL(12,2) | CHECK >= 0 |
| `id_gerente` | INT | NOT NULL, FK→`usuario` |

> UNIQUE `(periodo, categoria)`. La desviación contra el gasto real es derivada.

### Recursos Humanos

#### `asistencia` — marcas de jornada (RF-RH-02)
| Columna | Tipo | Restricción |
|---|---|---|
| `id_asistencia` | SERIAL | **PK** |
| `id_empleado` | INT | NOT NULL, FK→`empleado` |
| `fecha` | DATE | NOT NULL |
| `hora_entrada` / `hora_salida` | TIME | NULL |
| `estado` | VARCHAR(10) | CHECK in ('PRESENTE','TARDANZA','AUSENTE') |

> UNIQUE `(id_empleado, fecha)`. Independiente del `turno` de caja. Horas/tardanzas derivadas.

#### `planilla` + `detalle_planilla` — planilla del período (RF-RH-03)
`planilla`: `id_planilla` PK · `periodo` CHAR(7) UNIQUE · `fecha_generacion` · `total_neto`
· `estado` CHECK in ('CALCULADA','PAGADA') · `id_usuario` FK.
`detalle_planilla`: `id_detalle_planilla` PK · `id_planilla` FK · `id_empleado` FK ·
`sueldo_base` · `dias_asistidos` · `descuentos` · `adicionales` · `neto` · UNIQUE
`(id_planilla, id_empleado)`.

> Se calcula desde `empleado.remuneracion_base` + `asistencia` (RF-RH-02).

#### `evaluacion` + `detalle_evaluacion` — desempeño (RF-RH-04)
`evaluacion`: `id_evaluacion` PK · `id_empleado` FK · `periodo` · `puntaje` DECIMAL(3,2)
CHECK 1–5 (promedio) · `comentarios` · `estado` CHECK in ('PENDIENTE','APROBADA','DEVUELTA')
· `id_evaluador` FK (Admin) · `id_gerente_aprueba` FK NULL · `fecha_registro` ·
`fecha_aprobacion`.
`detalle_evaluacion`: `id_detalle_eval` PK · `id_evaluacion` FK · `criterio` VARCHAR(40)
· `puntaje` INT CHECK 1–5 · UNIQUE `(id_evaluacion, criterio)`.

> 6 criterios transversales + `EXACTITUD_CAJA` solo para cajeros. CHECK: una evaluación
> `APROBADA` exige `id_gerente_aprueba` + `fecha_aprobacion` (inmutable al aprobar).

---

## Notas de normalización (3FN)

- Todas las tablas están en **3ª Forma Normal**: cada atributo no clave depende de
  la PK completa y de nada más.
- **Excepción justificada:** los campos snapshot (`nombre_producto`, `nombre_usuario`,
  `nombre_admin` en `item_venta`, `devolucion`, `movimiento_stock`, `historial_precio`)
  y los cache de totales (`producto.stock` / `lote.stock_lote`) son denormalizaciones
  deliberadas, por integridad histórica (el documento conserva el dato del momento) y
  rendimiento. Los documentos de auditoría son inmutables.
- Las cantidades calculables (subtotal de ítem, margen, valor de inventario) **no se
  almacenan**: se obtienen por consulta o vista.

## Lo que el modelo arregla del AS-IS

| Dolor (AS-IS) | Cómo se resuelve |
|---|---|
| PD-5 / D-7 — float en montos | `DECIMAL` en todos los montos |
| PD-7 — DNI validado solo en vista | `CHECK` de DNI en `cliente` y `empleado` |
| PD-10 — búsqueda O(N) | Índices + PK (B-tree) |
| PD-12 — borrado físico de productos | Borrado lógico vía `estado` |
| PD-13 — `motivo` con `\|` corrompe el CSV | En SQL el texto se almacena seguro |
| D-6 — sin rollback en el cobro | Transacciones ACID (en el DDL/lógica) |

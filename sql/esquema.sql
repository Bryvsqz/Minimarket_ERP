-- =====================================================================
--  ERP Galax — Esquema físico (PostgreSQL)
--  Alcance: base COMPLETA del TPS (10 tablas migradas) + los 20 RF
--           (5 Must + 9 Should + 6 Could). 34 tablas + 1 vista.
--  Convención: español, snake_case. Montos en DECIMAL. Borrado lógico (estado).
--  Generado en fase de diseño. Ver docs/Modelo_Datos_ERP.md para el diccionario.
--  Las extensiones Should/Could (sección 2c) fueron reveladas por los mockups
--  de interfaz (docs/mockups/) y cotejadas contra los criterios de cada RF.
-- =====================================================================

-- Silencia los NOTICE inofensivos (p. ej. "table ... does not exist, skipping"
-- en la 1ª ejecución, o "drop cascades to view ..." en las siguientes).
-- Los ERROR de verdad SÍ se siguen mostrando.
SET client_min_messages = WARNING;

-- ---------------------------------------------------------------------
-- 0) Reconstrucción limpia (orden inverso por dependencias de FK)
--    Útil en desarrollo para re-ejecutar el script desde cero.
-- ---------------------------------------------------------------------
-- Extensiones RF Should/Could (dependientes primero)
DROP TABLE IF EXISTS detalle_evaluacion    CASCADE;
DROP TABLE IF EXISTS evaluacion            CASCADE;
DROP TABLE IF EXISTS detalle_planilla      CASCADE;
DROP TABLE IF EXISTS planilla              CASCADE;
DROP TABLE IF EXISTS asistencia            CASCADE;
DROP TABLE IF EXISTS pago                  CASCADE;
DROP TABLE IF EXISTS cuenta_por_pagar      CASCADE;
DROP TABLE IF EXISTS presupuesto           CASCADE;
DROP TABLE IF EXISTS gasto                 CASCADE;
DROP TABLE IF EXISTS detalle_recepcion     CASCADE;
DROP TABLE IF EXISTS recepcion             CASCADE;
DROP TABLE IF EXISTS baja_inventario       CASCADE;
DROP TABLE IF EXISTS meta_venta            CASCADE;
DROP TABLE IF EXISTS movimiento_puntos     CASCADE;
DROP TABLE IF EXISTS promocion             CASCADE;
DROP TABLE IF EXISTS segmento              CASCADE;
-- Núcleo TPS + Must
DROP TABLE IF EXISTS historial_precio      CASCADE;
DROP TABLE IF EXISTS movimiento_stock      CASCADE;
DROP TABLE IF EXISTS devolucion            CASCADE;
DROP TABLE IF EXISTS ticket                CASCADE;
DROP TABLE IF EXISTS item_venta            CASCADE;
DROP TABLE IF EXISTS venta                 CASCADE;
DROP TABLE IF EXISTS detalle_orden_compra  CASCADE;
DROP TABLE IF EXISTS orden_compra          CASCADE;
DROP TABLE IF EXISTS lote                  CASCADE;
DROP TABLE IF EXISTS producto_proveedor    CASCADE;
DROP TABLE IF EXISTS producto              CASCADE;
DROP TABLE IF EXISTS turno                 CASCADE;
DROP TABLE IF EXISTS proveedor             CASCADE;
DROP TABLE IF EXISTS cliente               CASCADE;
DROP TABLE IF EXISTS empleado              CASCADE;
DROP TABLE IF EXISTS usuario               CASCADE;
DROP TABLE IF EXISTS categoria             CASCADE;
DROP TABLE IF EXISTS parametro             CASCADE;

-- ---------------------------------------------------------------------
-- 1) Tablas sin dependencias
-- ---------------------------------------------------------------------

-- Configuración clave/valor (umbral de aprobación de OC, tasa de puntos, etc.)
CREATE TABLE parametro (
    clave        VARCHAR(40)  PRIMARY KEY,
    valor        VARCHAR(300) NOT NULL,  -- 300: holgura para tokens largos (JWT de APIs Perú, URL+token de Nubefact)
    descripcion  VARCHAR(160)
);

-- Catálogo de categorías (reemplaza los 8 valores fijos del TPS; usado por FIN-01)
CREATE TABLE categoria (
    id_categoria SERIAL      PRIMARY KEY,
    nombre       VARCHAR(40) NOT NULL UNIQUE,
    estado       VARCHAR(8)  NOT NULL DEFAULT 'ACTIVO'
                 CHECK (estado IN ('ACTIVO','INACTIVO'))
);

-- Cuenta de acceso (login). NO es la persona: eso es 'empleado'.
CREATE TABLE usuario (
    id_usuario       SERIAL      PRIMARY KEY,
    usuario          VARCHAR(20) NOT NULL UNIQUE
                     CHECK (char_length(usuario) BETWEEN 3 AND 20),
    password_hash    CHAR(64)    NOT NULL,             -- SHA-256 en hex
    rol              VARCHAR(15) NOT NULL
                     CHECK (rol IN ('CAJERO','ADMINISTRADOR','GERENTE')),
    estado           VARCHAR(8)  NOT NULL DEFAULT 'ACTIVO'
                     CHECK (estado IN ('ACTIVO','INACTIVO')),
    fecha_creacion   TIMESTAMP   NOT NULL DEFAULT now(),
    id_admin_creador INT         REFERENCES usuario(id_usuario) ON DELETE SET NULL
);

-- Cliente del minimarket (DNI ahora validado en la BD; corrige PD-7 del AS-IS)
CREATE TABLE cliente (
    id_cliente        SERIAL       PRIMARY KEY,
    dni               CHAR(8)      UNIQUE
                      CHECK (dni ~ '^[0-9]{8}$'),
    nombres_apellidos VARCHAR(120) NOT NULL,
    fecha_registro    TIMESTAMP    NOT NULL DEFAULT now(),
    saldo_puntos      INT          NOT NULL DEFAULT 0 CHECK (saldo_puntos >= 0),   -- VEN-01 fidelización
    segmento          VARCHAR(12)  NOT NULL DEFAULT 'NUEVO'                         -- VEN-03 segmentación
                      CHECK (segmento IN ('NUEVO','RECURRENTE','PREFERENTE'))
);

-- Proveedor (RF-COM-01). No se elimina si tiene órdenes: se inactiva.
CREATE TABLE proveedor (
    id_proveedor   SERIAL       PRIMARY KEY,
    ruc            CHAR(11)     NOT NULL UNIQUE
                   CHECK (ruc ~ '^[0-9]{11}$'),
    razon_social   VARCHAR(120) NOT NULL,
    contacto       VARCHAR(80),
    telefono       VARCHAR(20),
    condicion_pago VARCHAR(30)  NOT NULL DEFAULT 'CONTADO'
                   CHECK (condicion_pago IN ('CONTADO','CREDITO')),
    estado         VARCHAR(8)   NOT NULL DEFAULT 'ACTIVO'
                   CHECK (estado IN ('ACTIVO','INACTIVO'))
);

-- ---------------------------------------------------------------------
-- 2) Tablas que dependen de las anteriores
-- ---------------------------------------------------------------------

-- Persona / dato laboral (RF-RH-01). Vínculo 1:0..1 con la cuenta de acceso.
CREATE TABLE empleado (
    id_empleado       SERIAL       PRIMARY KEY,
    dni               CHAR(8)      NOT NULL UNIQUE
                      CHECK (dni ~ '^[0-9]{8}$'),
    nombres           VARCHAR(80)  NOT NULL,
    apellidos         VARCHAR(80)  NOT NULL,
    cargo             VARCHAR(40)  NOT NULL,
    tipo_contrato     VARCHAR(30)  NOT NULL,
    fecha_ingreso     DATE         NOT NULL,
    remuneracion_base DECIMAL(10,2) NOT NULL CHECK (remuneracion_base >= 0),
    estado            VARCHAR(8)   NOT NULL DEFAULT 'ACTIVO'
                      CHECK (estado IN ('ACTIVO','INACTIVO')),
    -- UNIQUE + NULL => 1:0..1: un empleado ↔ a lo sumo un usuario
    id_usuario        INT          UNIQUE REFERENCES usuario(id_usuario) ON DELETE SET NULL
);

-- Turno de caja (TPS). Un único turno ABIERTO a la vez (regla del TPS).
-- NOTA (PD-17 del AS-IS): id_usuario_apertura puede contener el id de un CAJERO
-- cuando el turno se crea automáticamente al cobrar sin admin en sesión.
CREATE TABLE turno (
    id_turno               SERIAL        PRIMARY KEY,
    fecha_apertura         TIMESTAMP     NOT NULL DEFAULT now(),
    fecha_cierre           TIMESTAMP,                          -- NULL mientras está ABIERTO
    id_usuario_apertura    INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    id_usuario_cierre      INT           REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    total_efectivo_calc    DECIMAL(12,2) NOT NULL DEFAULT 0,   -- esperado por el sistema
    total_digital_calc     DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_efectivo_contado DECIMAL(12,2),                      -- físico contado al cerrar
    diferencia             DECIMAL(12,2),                      -- contado - neto efectivo
    num_ventas             INT           NOT NULL DEFAULT 0 CHECK (num_ventas >= 0),
    estado                 VARCHAR(15)   NOT NULL DEFAULT 'ABIERTO'
                           CHECK (estado IN ('ABIERTO','CERRADO','CON_DIFERENCIA')),
    observaciones          VARCHAR(200)
);

-- Producto del catálogo
CREATE TABLE producto (
    id_producto    SERIAL        PRIMARY KEY,
    codigo_barras  VARCHAR(30)   NOT NULL UNIQUE,
    nombre         VARCHAR(80)   NOT NULL,
    id_categoria   INT           NOT NULL REFERENCES categoria(id_categoria) ON DELETE RESTRICT,
    precio_venta   DECIMAL(10,2) NOT NULL CHECK (precio_venta > 0),
    costo_promedio DECIMAL(12,4) NOT NULL DEFAULT 0 CHECK (costo_promedio >= 0), -- FIN-01
    stock          INT           NOT NULL DEFAULT 0 CHECK (stock >= 0),
    stock_minimo   INT           NOT NULL DEFAULT 0 CHECK (stock_minimo >= 0),
    es_perecible   BOOLEAN       NOT NULL DEFAULT false,                          -- INV-01
    estado         VARCHAR(8)    NOT NULL DEFAULT 'ACTIVO'
                   CHECK (estado IN ('ACTIVO','INACTIVO'))
);

-- Puente N:M producto–proveedor con precio de costo de referencia (RF-COM-01)
CREATE TABLE producto_proveedor (
    id_producto      INT           NOT NULL REFERENCES producto(id_producto)  ON DELETE CASCADE,
    id_proveedor     INT           NOT NULL REFERENCES proveedor(id_proveedor) ON DELETE CASCADE,
    precio_costo_ref DECIMAL(12,4) NOT NULL CHECK (precio_costo_ref >= 0),
    PRIMARY KEY (id_producto, id_proveedor)
);

-- Lote con vencimiento para perecibles (RF-INV-01, base de FEFO)
CREATE TABLE lote (
    id_lote           SERIAL        PRIMARY KEY,
    id_producto       INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    numero_lote       VARCHAR(40)   NOT NULL,
    fecha_vencimiento DATE          NOT NULL,
    stock_lote        INT           NOT NULL DEFAULT 0 CHECK (stock_lote >= 0),
    costo_unitario    DECIMAL(12,4) NOT NULL CHECK (costo_unitario >= 0),
    fecha_ingreso     DATE          NOT NULL DEFAULT CURRENT_DATE,
    estado            VARCHAR(10)   NOT NULL DEFAULT 'ACTIVO'
                      CHECK (estado IN ('ACTIVO','AGOTADO','VENCIDO')),
    UNIQUE (id_producto, numero_lote)
);

-- Orden de compra (RF-COM-02). Aprobación del Gerente sobre el umbral.
CREATE TABLE orden_compra (
    id_orden           SERIAL        PRIMARY KEY,
    id_proveedor       INT           NOT NULL REFERENCES proveedor(id_proveedor) ON DELETE RESTRICT,
    fecha_emision      TIMESTAMP     NOT NULL DEFAULT now(),
    total              DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (total >= 0),
    estado             VARCHAR(22)   NOT NULL DEFAULT 'BORRADOR'
                       CHECK (estado IN ('BORRADOR','PENDIENTE_APROBACION','APROBADA','RECHAZADA',
                                         'ENVIADA','RECIBIDA_PARCIAL','RECIBIDA_TOTAL','ANULADA')),
    id_usuario_crea    INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    -- Gerente que RESUELVE la orden (aprueba o rechaza) y cuándo. El nombre se
    -- conserva por compatibilidad; aplica a ambas resoluciones (ver CHECK).
    id_gerente_aprueba INT           REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    fecha_aprobacion   TIMESTAMP,
    observacion        VARCHAR(200),                        -- motivo de la decisión (obligatorio al RECHAZAR)
    -- Coherencia: toda resolución del Gerente (aprobar o rechazar) consta quién y cuándo
    CHECK ( (estado NOT IN ('APROBADA','RECHAZADA'))
            OR (id_gerente_aprueba IS NOT NULL AND fecha_aprobacion IS NOT NULL) ),
    -- Un rechazo siempre lleva motivo
    CHECK ( (estado <> 'RECHAZADA') OR (observacion IS NOT NULL) )
);

-- Detalle de la orden de compra (RF-COM-02). Soporta recepción parcial (COM-03).
CREATE TABLE detalle_orden_compra (
    id_detalle        SERIAL        PRIMARY KEY,
    id_orden          INT           NOT NULL REFERENCES orden_compra(id_orden) ON DELETE CASCADE,
    id_producto       INT           NOT NULL REFERENCES producto(id_producto)  ON DELETE RESTRICT,
    cantidad          INT           NOT NULL CHECK (cantidad > 0),
    costo_unitario    DECIMAL(12,4) NOT NULL CHECK (costo_unitario >= 0),
    cantidad_recibida INT           NOT NULL DEFAULT 0 CHECK (cantidad_recibida >= 0),
    UNIQUE (id_orden, id_producto),
    CHECK (cantidad_recibida <= cantidad)
);

-- Venta (cabecera). total en DECIMAL: corrige PD-5/D-7 del AS-IS.
CREATE TABLE venta (
    id_venta    SERIAL        PRIMARY KEY,
    fecha_hora  TIMESTAMP     NOT NULL DEFAULT now(),
    id_cajero   INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    id_turno    INT           REFERENCES turno(id_turno) ON DELETE RESTRICT,  -- NULL hasta el cobro
    id_cliente  INT           REFERENCES cliente(id_cliente) ON DELETE SET NULL,
    metodo_pago VARCHAR(10)   CHECK (metodo_pago IN ('EFECTIVO','YAPE','PLIN')),
    total       DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (total >= 0),
    estado      VARCHAR(10)   NOT NULL DEFAULT 'PENDIENTE'
                CHECK (estado IN ('PENDIENTE','COBRADA','ANULADA'))
);

-- Detalle de la venta. id_lote habilita FEFO. nombre_producto = snapshot histórico.
CREATE TABLE item_venta (
    id_item         SERIAL        PRIMARY KEY,
    id_venta        INT           NOT NULL REFERENCES venta(id_venta)       ON DELETE CASCADE,
    id_producto     INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    id_lote         INT           REFERENCES lote(id_lote) ON DELETE RESTRICT,   -- sólo perecibles
    nombre_producto VARCHAR(80)   NOT NULL,                                       -- snapshot deliberado
    cantidad        INT           NOT NULL CHECK (cantidad > 0),
    precio_unitario DECIMAL(10,2) NOT NULL CHECK (precio_unitario > 0),
    descuento       DECIMAL(5,2)  NOT NULL DEFAULT 0 CHECK (descuento BETWEEN 0 AND 100)
    -- subtotal NO se almacena: se deriva = cantidad * precio_unitario * (1 - descuento/100)
);

-- ---------------------------------------------------------------------
-- 2b) Tablas operativas del TPS (documentos / auditoría, en su mayoría inmutables)
-- ---------------------------------------------------------------------

-- Ticket emitido por cada venta cobrada. Correlativo GLX-000001. Relación 1:1 con venta.
CREATE TABLE ticket (
    id_ticket     SERIAL        PRIMARY KEY,
    correlativo   VARCHAR(14)   NOT NULL UNIQUE,        -- formato 'GLX-000001'
    id_venta      INT           NOT NULL UNIQUE REFERENCES venta(id_venta) ON DELETE CASCADE,
    fecha_hora    TIMESTAMP     NOT NULL DEFAULT now(),
    total_cobrado DECIMAL(10,2) NOT NULL CHECK (total_cobrado >= 0),
    monto_pagado  DECIMAL(10,2) NOT NULL CHECK (monto_pagado >= 0),
    vuelto        DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (vuelto >= 0),
    impreso       BOOLEAN       NOT NULL DEFAULT false
);

-- Comprobante electrónico (boleta/factura ante SUNAT vía Nubefact). Uno por venta.
-- 'modo' distingue REAL (emitido por el proveedor) de SIMULACION (generado local para
-- la demo). Los enlaces y el hash los devuelve el proveedor; en simulación quedan nulos.
CREATE TABLE comprobante_electronico (
    id_comprobante SERIAL        PRIMARY KEY,
    id_venta       INT           NOT NULL UNIQUE REFERENCES venta(id_venta) ON DELETE CASCADE,
    tipo           VARCHAR(10)   NOT NULL DEFAULT 'BOLETA' CHECK (tipo IN ('BOLETA','FACTURA')),
    serie          VARCHAR(6)    NOT NULL,
    numero         INT           NOT NULL CHECK (numero > 0),
    total_gravado  DECIMAL(12,2) NOT NULL CHECK (total_gravado >= 0),
    total_igv      DECIMAL(12,2) NOT NULL CHECK (total_igv >= 0),
    total          DECIMAL(12,2) NOT NULL CHECK (total >= 0),
    estado         VARCHAR(12)   NOT NULL DEFAULT 'PENDIENTE'
                   CHECK (estado IN ('PENDIENTE','ACEPTADO','RECHAZADO','SIMULADO')),
    modo           VARCHAR(12)   NOT NULL DEFAULT 'SIMULACION' CHECK (modo IN ('REAL','SIMULACION')),
    hash           VARCHAR(64),
    enlace_pdf     VARCHAR(300),
    enlace_xml     VARCHAR(300),
    mensaje        VARCHAR(300),
    fecha_emision  TIMESTAMP     NOT NULL DEFAULT now(),
    UNIQUE (serie, numero)
);

-- Devolución: REEMBOLSO (devuelve dinero) o CAMBIO (entrega unidades, descuenta stock).
-- Documento inmutable. En SQL el 'motivo' ya no corrompe nada (corrige PD-13 del AS-IS).
CREATE TABLE devolucion (
    id_devolucion      SERIAL        PRIMARY KEY,
    id_venta_original  INT           NOT NULL REFERENCES venta(id_venta)       ON DELETE RESTRICT,
    correlativo_ticket VARCHAR(14)   NOT NULL,                                  -- snapshot del ticket
    id_producto        INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    nombre_producto    VARCHAR(80)   NOT NULL,                                  -- snapshot
    cantidad           INT           NOT NULL CHECK (cantidad > 0),
    monto_devolver     DECIMAL(10,2) NOT NULL CHECK (monto_devolver >= 0),
    tipo_resolucion    VARCHAR(10)   NOT NULL CHECK (tipo_resolucion IN ('REEMBOLSO','CAMBIO')),
    motivo             VARCHAR(200),
    id_admin           INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    nombre_admin       VARCHAR(80)   NOT NULL,                                  -- snapshot
    fecha_hora         TIMESTAMP     NOT NULL DEFAULT now()
);

-- Movimiento de stock: AJUSTE_MANUAL, INGRESO, VENTA o DEVOLUCION. Registro inmutable.
CREATE TABLE movimiento_stock (
    id_movimiento      SERIAL        PRIMARY KEY,
    id_producto        INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    nombre_producto    VARCHAR(80)   NOT NULL,                                  -- snapshot
    tipo               VARCHAR(15)   NOT NULL
                       CHECK (tipo IN ('AJUSTE_MANUAL','INGRESO','VENTA','DEVOLUCION','BAJA')),
    stock_anterior     INT           NOT NULL CHECK (stock_anterior >= 0),
    stock_nuevo        INT           NOT NULL CHECK (stock_nuevo >= 0),
    precio_compra_unit DECIMAL(12,4) CHECK (precio_compra_unit >= 0),           -- sólo en INGRESO
    id_usuario         INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    nombre_usuario     VARCHAR(80)   NOT NULL,                                  -- snapshot
    fecha_hora         TIMESTAMP     NOT NULL DEFAULT now(),
    referencia         VARCHAR(120)
);

-- Historial de cambios de precio (venta y compra por separado). Registro inmutable.
CREATE TABLE historial_precio (
    id_historial    SERIAL        PRIMARY KEY,
    id_producto     INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    nombre_producto VARCHAR(80)   NOT NULL,                                     -- snapshot
    pv_anterior     DECIMAL(10,2) NOT NULL CHECK (pv_anterior >= 0),
    pv_nuevo        DECIMAL(10,2) NOT NULL CHECK (pv_nuevo >= 0),
    pc_anterior     DECIMAL(12,4) NOT NULL CHECK (pc_anterior >= 0),
    pc_nuevo        DECIMAL(12,4) NOT NULL CHECK (pc_nuevo >= 0),
    id_admin        INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    nombre_admin    VARCHAR(80)   NOT NULL,                                     -- snapshot
    fecha_hora      TIMESTAMP     NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------
-- 2c) Extensiones de los RF Should/Could (diseño revelado por los mockups)
--     Convenciones idénticas: snake_case, DECIMAL, estado/borrado, snapshots.
-- ---------------------------------------------------------------------

-- Segmentación de clientes (RF-VEN-03). Reglas evaluadas de mayor a menor prioridad.
CREATE TABLE segmento (
    id_segmento     SERIAL        PRIMARY KEY,
    nombre          VARCHAR(12)   NOT NULL UNIQUE
                    CHECK (nombre IN ('NUEVO','RECURRENTE','PREFERENTE')),
    min_compras     INT           NOT NULL DEFAULT 0 CHECK (min_compras >= 0),
    min_monto       DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (min_monto >= 0),
    orden_prioridad INT           NOT NULL                       -- mayor = se evalúa primero
);

-- Promoción aplicable en el POS (RF-VEN-02). El estado se deriva de las fechas,
-- pero se persiste para permitir desactivación manual (INACTIVA).
CREATE TABLE promocion (
    id_promocion  SERIAL       PRIMARY KEY,
    nombre        VARCHAR(80)  NOT NULL,
    tipo          VARCHAR(12)  NOT NULL CHECK (tipo IN ('CATEGORIA','COMBO','VOLUMEN')),
    id_categoria  INT          REFERENCES categoria(id_categoria) ON DELETE RESTRICT, -- ámbito
    cantidad_min  INT          CHECK (cantidad_min >= 0),     -- VOLUMEN: u. mínimas; COMBO: "lleva"
    cantidad_paga INT          CHECK (cantidad_paga >= 0),    -- COMBO: "paga" (2x1 => lleva 2 paga 1)
    porcentaje    DECIMAL(5,2) CHECK (porcentaje BETWEEN 0 AND 100), -- CATEGORIA/VOLUMEN: % descuento
    fecha_inicio  DATE         NOT NULL,
    fecha_fin     DATE         NOT NULL,
    estado        VARCHAR(12)  NOT NULL DEFAULT 'PROGRAMADA'
                  CHECK (estado IN ('PROGRAMADA','VIGENTE','VENCIDA','INACTIVA')),
    CHECK (fecha_fin >= fecha_inicio)
);

-- La promo aplicada queda registrada en el detalle de la venta (auditoría RF-VEN-02).
ALTER TABLE item_venta
    ADD COLUMN id_promocion INT REFERENCES promocion(id_promocion) ON DELETE SET NULL;

-- Movimiento de puntos de fidelización (RF-VEN-01). Acumula al cobrar; canjea en caja.
CREATE TABLE movimiento_puntos (
    id_mov_puntos     SERIAL        PRIMARY KEY,
    id_cliente        INT           NOT NULL REFERENCES cliente(id_cliente) ON DELETE RESTRICT,
    tipo              VARCHAR(10)   NOT NULL CHECK (tipo IN ('ACUMULA','CANJE')),
    puntos            INT           NOT NULL CHECK (puntos > 0),
    equivalente_soles DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (equivalente_soles >= 0), -- soles en CANJE
    id_venta          INT           REFERENCES venta(id_venta) ON DELETE SET NULL,
    fecha_hora        TIMESTAMP     NOT NULL DEFAULT now()
);

-- Meta de venta por período y alcance (RF-VEN-04). El avance se deriva de las ventas.
CREATE TABLE meta_venta (
    id_meta        SERIAL        PRIMARY KEY,
    periodo        CHAR(7)       NOT NULL,                    -- 'YYYY-MM'
    alcance        VARCHAR(12)   NOT NULL CHECK (alcance IN ('GLOBAL','CATEGORIA','CAJERO')),
    id_categoria   INT           REFERENCES categoria(id_categoria) ON DELETE RESTRICT,
    id_cajero      INT           REFERENCES usuario(id_usuario)     ON DELETE RESTRICT,
    monto_objetivo DECIMAL(12,2) NOT NULL CHECK (monto_objetivo > 0),
    id_gerente     INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    fecha_registro TIMESTAMP     NOT NULL DEFAULT now(),
    CHECK ( (alcance <> 'CATEGORIA') OR (id_categoria IS NOT NULL) ),
    CHECK ( (alcance <> 'CAJERO')    OR (id_cajero    IS NOT NULL) )
);

-- Baja de inventario por merma/vencimiento/daño (RF-INV-03). Afecta stock y valoriza la pérdida.
CREATE TABLE baja_inventario (
    id_baja            SERIAL        PRIMARY KEY,
    id_producto        INT           NOT NULL REFERENCES producto(id_producto) ON DELETE RESTRICT,
    id_lote            INT           REFERENCES lote(id_lote) ON DELETE RESTRICT,    -- si perecible
    nombre_producto    VARCHAR(80)   NOT NULL,                                       -- snapshot
    cantidad           INT           NOT NULL CHECK (cantidad > 0),
    motivo             VARCHAR(10)   NOT NULL CHECK (motivo IN ('VENCIDO','DANADO','MERMA')),
    costo_unitario     DECIMAL(12,4) NOT NULL CHECK (costo_unitario >= 0),           -- costo prom. al dar de baja
    id_responsable     INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    nombre_responsable VARCHAR(80)   NOT NULL,                                       -- snapshot
    fecha_hora         TIMESTAMP     NOT NULL DEFAULT now()
);

-- Recepción de mercadería contra una OC (RF-COM-03). Soporta recepciones parciales.
CREATE TABLE recepcion (
    id_recepcion SERIAL      PRIMARY KEY,
    id_orden     INT         NOT NULL REFERENCES orden_compra(id_orden) ON DELETE RESTRICT,
    fecha_hora   TIMESTAMP   NOT NULL DEFAULT now(),
    id_usuario   INT         NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    observacion  VARCHAR(200)
);

CREATE TABLE detalle_recepcion (
    id_detalle_recep  SERIAL        PRIMARY KEY,
    id_recepcion      INT           NOT NULL REFERENCES recepcion(id_recepcion) ON DELETE CASCADE,
    id_producto       INT           NOT NULL REFERENCES producto(id_producto)   ON DELETE RESTRICT,
    id_lote           INT           REFERENCES lote(id_lote) ON DELETE RESTRICT,   -- lote creado si perecible
    cantidad_recibida INT           NOT NULL CHECK (cantidad_recibida > 0),
    costo_unitario    DECIMAL(12,4) NOT NULL CHECK (costo_unitario >= 0)
);

-- Gasto operativo (RF-FIN-02). Alimenta el estado de resultados y el flujo de caja.
CREATE TABLE gasto (
    id_gasto       SERIAL        PRIMARY KEY,
    categoria      VARCHAR(12)   NOT NULL CHECK (categoria IN ('ALQUILER','SERVICIOS','PERSONAL','OTROS')),
    monto          DECIMAL(12,2) NOT NULL CHECK (monto > 0),
    fecha          DATE          NOT NULL,
    descripcion    VARCHAR(160),
    medio_pago     VARCHAR(15)   NOT NULL DEFAULT 'EFECTIVO'                  -- FIN-03 flujo de caja
                   CHECK (medio_pago IN ('EFECTIVO','DIGITAL')),
    id_usuario     INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    fecha_registro TIMESTAMP     NOT NULL DEFAULT now()
);

-- Cuenta por pagar generada por compras a crédito (RF-COM-04).
CREATE TABLE cuenta_por_pagar (
    id_cxp            SERIAL        PRIMARY KEY,
    id_orden          INT           NOT NULL REFERENCES orden_compra(id_orden) ON DELETE RESTRICT,
    id_recepcion      INT           REFERENCES recepcion(id_recepcion) ON DELETE SET NULL,
    monto             DECIMAL(12,2) NOT NULL CHECK (monto > 0),
    saldo             DECIMAL(12,2) NOT NULL CHECK (saldo >= 0),
    fecha_emision     DATE          NOT NULL DEFAULT CURRENT_DATE,
    fecha_vencimiento DATE          NOT NULL,
    estado            VARCHAR(10)   NOT NULL DEFAULT 'PENDIENTE'
                      CHECK (estado IN ('PENDIENTE','PARCIAL','PAGADA')),
    CHECK (saldo <= monto)
);

-- Pago (total o parcial) de una cuenta por pagar (RF-COM-04). Egreso del flujo de caja.
CREATE TABLE pago (
    id_pago    SERIAL        PRIMARY KEY,
    id_cxp     INT           NOT NULL REFERENCES cuenta_por_pagar(id_cxp) ON DELETE RESTRICT,
    monto      DECIMAL(12,2) NOT NULL CHECK (monto > 0),
    metodo     VARCHAR(15)   NOT NULL CHECK (metodo IN ('EFECTIVO','TRANSFERENCIA')),
    fecha      DATE          NOT NULL DEFAULT CURRENT_DATE,
    id_usuario INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT
);

-- Presupuesto por categoría de gasto y período (RF-FIN-04). Se compara contra el gasto real.
CREATE TABLE presupuesto (
    id_presupuesto SERIAL        PRIMARY KEY,
    periodo        CHAR(7)       NOT NULL,                    -- 'YYYY-MM'
    categoria      VARCHAR(12)   NOT NULL CHECK (categoria IN ('ALQUILER','SERVICIOS','PERSONAL','OTROS')),
    monto          DECIMAL(12,2) NOT NULL CHECK (monto >= 0),
    id_gerente     INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    UNIQUE (periodo, categoria)
);

-- Asistencia: marcas de entrada/salida por empleado y día (RF-RH-02). Independiente del turno de caja.
CREATE TABLE asistencia (
    id_asistencia SERIAL      PRIMARY KEY,
    id_empleado   INT         NOT NULL REFERENCES empleado(id_empleado) ON DELETE RESTRICT,
    fecha         DATE        NOT NULL,
    hora_entrada  TIME,
    hora_salida   TIME,
    estado        VARCHAR(10) NOT NULL DEFAULT 'PRESENTE'
                  CHECK (estado IN ('PRESENTE','TARDANZA','AUSENTE')),
    UNIQUE (id_empleado, fecha)
);

-- Planilla del período (RF-RH-03). Se calcula desde remuneración + asistencia.
CREATE TABLE planilla (
    id_planilla      SERIAL        PRIMARY KEY,
    periodo          CHAR(7)       NOT NULL UNIQUE,           -- 'YYYY-MM'
    fecha_generacion TIMESTAMP     NOT NULL DEFAULT now(),
    total_neto       DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (total_neto >= 0),
    estado           VARCHAR(10)   NOT NULL DEFAULT 'CALCULADA'
                     CHECK (estado IN ('CALCULADA','PAGADA')),
    id_usuario       INT           NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT
);

CREATE TABLE detalle_planilla (
    id_detalle_planilla SERIAL        PRIMARY KEY,
    id_planilla         INT           NOT NULL REFERENCES planilla(id_planilla) ON DELETE CASCADE,
    id_empleado         INT           NOT NULL REFERENCES empleado(id_empleado) ON DELETE RESTRICT,
    sueldo_base         DECIMAL(10,2) NOT NULL CHECK (sueldo_base >= 0),
    dias_asistidos      INT           NOT NULL DEFAULT 0 CHECK (dias_asistidos >= 0),
    descuentos          DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (descuentos >= 0),
    adicionales         DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (adicionales >= 0),
    neto                DECIMAL(10,2) NOT NULL CHECK (neto >= 0),
    UNIQUE (id_planilla, id_empleado)
);

-- Evaluación de desempeño (RF-RH-04). El Admin registra; el Gerente aprueba (inmutable al aprobar).
CREATE TABLE evaluacion (
    id_evaluacion      SERIAL       PRIMARY KEY,
    id_empleado        INT          NOT NULL REFERENCES empleado(id_empleado) ON DELETE RESTRICT,
    periodo            VARCHAR(20)  NOT NULL,                  -- p. ej. '2026-S1'
    puntaje            DECIMAL(3,2) NOT NULL CHECK (puntaje BETWEEN 1 AND 5), -- promedio de criterios
    comentarios        VARCHAR(400),
    estado             VARCHAR(12)  NOT NULL DEFAULT 'PENDIENTE'
                       CHECK (estado IN ('PENDIENTE','APROBADA','DEVUELTA')),
    id_evaluador       INT          NOT NULL REFERENCES usuario(id_usuario) ON DELETE RESTRICT, -- Admin
    id_gerente_aprueba INT          REFERENCES usuario(id_usuario) ON DELETE RESTRICT,
    fecha_registro     TIMESTAMP    NOT NULL DEFAULT now(),
    fecha_aprobacion   TIMESTAMP,
    -- Una evaluación APROBADA consta quién la aprobó y cuándo
    CHECK ( (estado <> 'APROBADA') OR (id_gerente_aprueba IS NOT NULL AND fecha_aprobacion IS NOT NULL) )
);

CREATE TABLE detalle_evaluacion (
    id_detalle_eval SERIAL      PRIMARY KEY,
    id_evaluacion   INT         NOT NULL REFERENCES evaluacion(id_evaluacion) ON DELETE CASCADE,
    criterio        VARCHAR(40) NOT NULL,        -- PUNTUALIDAD, ATENCION_CLIENTE, ... , EXACTITUD_CAJA (solo cajero)
    puntaje         INT         NOT NULL CHECK (puntaje BETWEEN 1 AND 5),
    UNIQUE (id_evaluacion, criterio)
);

-- ---------------------------------------------------------------------
-- 3) Índices (más allá de los UNIQUE/PK que ya generan índice automático)
-- ---------------------------------------------------------------------

-- FEFO: localizar el lote ACTIVO que vence primero por producto (RF-INV-01)
CREATE INDEX idx_lote_fefo ON lote (id_producto, fecha_vencimiento) WHERE estado = 'ACTIVO';

-- Reportes de ventas por fecha y por cajero (FIN-01, historial)
CREATE INDEX idx_venta_fecha  ON venta (fecha_hora);
CREATE INDEX idx_venta_cajero ON venta (id_cajero);
CREATE INDEX idx_venta_turno  ON venta (id_turno);

-- Joins frecuentes del detalle hacia su venta y producto
CREATE INDEX idx_item_venta_venta    ON item_venta (id_venta);
CREATE INDEX idx_item_venta_producto ON item_venta (id_producto);

-- Bandeja de órdenes por proveedor y por estado (COM-02)
CREATE INDEX idx_orden_proveedor ON orden_compra (id_proveedor);
CREATE INDEX idx_orden_estado    ON orden_compra (estado);

-- Auditoría: devoluciones y movimientos de stock por producto / fecha
CREATE INDEX idx_devolucion_venta    ON devolucion (id_venta_original);
CREATE INDEX idx_mov_stock_producto  ON movimiento_stock (id_producto);
CREATE INDEX idx_mov_stock_fecha     ON movimiento_stock (fecha_hora);
CREATE INDEX idx_hist_precio_producto ON historial_precio (id_producto);

-- Extensiones Should/Could
CREATE INDEX idx_mov_puntos_cliente   ON movimiento_puntos (id_cliente);
CREATE INDEX idx_promocion_vigencia   ON promocion (fecha_inicio, fecha_fin) WHERE estado IN ('PROGRAMADA','VIGENTE');
CREATE INDEX idx_baja_producto        ON baja_inventario (id_producto);
CREATE INDEX idx_baja_fecha           ON baja_inventario (fecha_hora);
CREATE INDEX idx_recepcion_orden      ON recepcion (id_orden);
CREATE INDEX idx_gasto_fecha          ON gasto (fecha);
CREATE INDEX idx_cxp_estado           ON cuenta_por_pagar (estado);
CREATE INDEX idx_cxp_vencimiento      ON cuenta_por_pagar (fecha_vencimiento);
CREATE INDEX idx_asistencia_emp_fecha ON asistencia (id_empleado, fecha);
CREATE INDEX idx_meta_periodo         ON meta_venta (periodo);

-- Un empleado no puede tener dos evaluaciones vigentes del mismo período (RF-RH-04).
-- DEVUELTA queda fuera: una evaluación devuelta libera el período para un nuevo registro.
CREATE UNIQUE INDEX uq_evaluacion_emp_periodo ON evaluacion (id_empleado, periodo)
    WHERE estado <> 'DEVUELTA';

-- ---------------------------------------------------------------------
-- 4) Vista derivada — Margen bruto (RF-FIN-01). No se almacena: se calcula.
--    margen = venta neta del ítem − (cantidad * costo_promedio del producto)
-- ---------------------------------------------------------------------
CREATE OR REPLACE VIEW vw_margen_item AS
SELECT
    iv.id_item,
    v.id_venta,
    v.fecha_hora,
    p.id_producto,
    p.nombre                         AS producto,
    c.nombre                         AS categoria,
    iv.cantidad,
    ROUND(iv.cantidad * iv.precio_unitario * (1 - iv.descuento/100), 2) AS venta_neta,
    ROUND(iv.cantidad * p.costo_promedio, 2)                            AS costo,
    ROUND(iv.cantidad * iv.precio_unitario * (1 - iv.descuento/100)
          - iv.cantidad * p.costo_promedio, 2)                         AS margen_bruto
FROM item_venta iv
    JOIN venta     v ON v.id_venta    = iv.id_venta AND v.estado = 'COBRADA'
    JOIN producto  p ON p.id_producto = iv.id_producto
    JOIN categoria c ON c.id_categoria = p.id_categoria;

-- ---------------------------------------------------------------------
-- 5) Datos semilla (datos maestros mínimos)
-- ---------------------------------------------------------------------

-- Las 8 categorías originales del TPS
INSERT INTO categoria (nombre) VALUES
    ('ABARROTES'), ('SNACKS'), ('BEBIDAS'), ('LICORES'),
    ('LÁCTEOS'), ('HIGIENE'), ('LIMPIEZA'), ('OTROS');

-- Parámetro: umbral (S/) sobre el cual una OC requiere aprobación del Gerente
INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('umbral_aprobacion_oc', '1000.00',
     'Monto total en soles sobre el cual una orden de compra requiere aprobación del Gerente (RF-COM-02)');

-- Reglas de fidelización (RF-VEN-01) y ventana de segmentación (RF-VEN-03)
INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('puntos_por_sol',        '1',   'Puntos otorgados por cada sol de compra (RF-VEN-01)'),
    ('puntos_por_sol_canje',  '100', 'Puntos equivalentes a S/ 1.00 de descuento al canjear (RF-VEN-01)'),
    ('canje_minimo_puntos',   '100', 'Mínimo de puntos para poder canjear (RF-VEN-01)'),
    ('segmento_periodo_dias', '90',  'Ventana en días para evaluar el segmento del cliente (RF-VEN-03)');

-- Consulta de identidad RENIEC (DNI) / SUNAT (RUC): autocompletado opcional. El
-- token lo entrega una web agregadora (APIs Perú, apis.net.pe, decolecta…) al
-- registrarse; se pega en 'api_identidad_token'. Vacío = función deshabilitada
-- (el sistema deja el ingreso manual). Las URLs admiten los placeholders {doc}/{token}.
INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('api_dni_url', 'https://dniruc.apisperu.com/api/v1/dni/',
     'URL base del servicio de consulta de DNI (RENIEC). Se le anexa el número y el token.'),
    ('api_ruc_url', 'https://dniruc.apisperu.com/api/v1/ruc/',
     'URL base del servicio de consulta de RUC (SUNAT). Se le anexa el número y el token.'),
    ('api_identidad_token', '',
     'Token del proveedor de APIs (RENIEC/SUNAT). Vacío = autocompletado deshabilitado.');

-- Facturación electrónica (Nubefact). En SIMULACION el POS genera el comprobante
-- localmente (para la demo); en REAL lo emite Nubefact con la URL+token de tu cuenta.
INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('facturacion_modo', 'SIMULACION',
     'Modo de facturación electrónica: SIMULACION (local) o REAL (emite vía Nubefact).'),
    ('nubefact_url',   '', 'URL (ruta) de la API Nubefact de tu cuenta. Vacío = simulación.'),
    ('nubefact_token', '', 'Token de la API Nubefact. Vacío = simulación.'),
    ('serie_boleta',   'B001', 'Serie de las boletas electrónicas emitidas por el POS.');

-- Umbrales de segmentación (RF-VEN-03): se evalúan de mayor a menor prioridad
INSERT INTO segmento (nombre, min_compras, min_monto, orden_prioridad) VALUES
    ('PREFERENTE', 8, 2000.00, 3),
    ('RECURRENTE', 3,  500.00, 2),
    ('NUEVO',      0,    0.00, 1);

-- NOTA: el primer usuario ADMINISTRADOR se crea desde la aplicación para que el
-- password_hash use el mismo algoritmo (SHA-256 + sal) del módulo de seguridad.
-- No se inserta aquí un hash "a mano" para no fijar una contraseña falsa.

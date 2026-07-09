-- Migración: facturación electrónica (boleta/factura vía Nubefact).
-- Crea la tabla comprobante_electronico y los parámetros de configuración.
-- Idempotente: no falla si ya existe.
--
-- Uso:
--   docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/mig_comprobante_electronico.sql
--
-- Para facturar contra Nubefact real (en vez de simular), configura tu cuenta:
--   UPDATE parametro SET valor = 'REAL'                 WHERE clave = 'facturacion_modo';
--   UPDATE parametro SET valor = 'https://api.nubefact.com/api/v1/XXXX' WHERE clave = 'nubefact_url';
--   UPDATE parametro SET valor = 'TU_TOKEN_NUBEFACT'    WHERE clave = 'nubefact_token';

CREATE TABLE IF NOT EXISTS comprobante_electronico (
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

INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('facturacion_modo', 'SIMULACION',
     'Modo de facturación electrónica: SIMULACION (local) o REAL (emite vía Nubefact).'),
    ('nubefact_url',   '', 'URL (ruta) de la API Nubefact de tu cuenta. Vacío = simulación.'),
    ('nubefact_token', '', 'Token de la API Nubefact. Vacío = simulación.'),
    ('serie_boleta',   'B001', 'Serie de las boletas electrónicas emitidas por el POS.')
ON CONFLICT (clave) DO NOTHING;

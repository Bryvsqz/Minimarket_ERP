-- =====================================================================
--  ERP Galax — RESET total de datos (previo a la semilla histórica)
--
--  Deja la BD como recién instalada, preservando ÚNICAMENTE:
--    · los 3 usuarios de acceso base (admin, cajero01, gerente_test) con sus
--      hashes de contraseña actuales (las claves siguen funcionando),
--    · las 8 categorías canónicas del TPS,
--    · la configuración (parametro, segmento) restaurada a valores canónicos.
--
--  Todo lo demás (ventas, compras, inventario, RRHH, finanzas, clientes,
--  proveedores, productos, empleados) se borra y sus SERIAL se reinician.
--  También se ELIMINA cualquier otra cuenta de usuario (los cajeros de prueba
--  cajero02/cajero03 que crea la semilla, o usuarios sueltos de pruebas): solo
--  sobreviven los 3 base. La semilla vuelve a crear los cajeros de la rotación.
--
--  Uso:  docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/reset_erp.sql
--  (o el nombre real del contenedor: docker ps)
-- =====================================================================

\set ON_ERROR_STOP on
SET client_min_messages = WARNING;

BEGIN;

-- ---------------------------------------------------------------------
-- 1) Vaciar todas las tablas de datos (transaccionales + maestras),
--    reiniciando secuencias. CASCADE resuelve el orden de las FKs.
--    NO se tocan: usuario, categoria, parametro, segmento.
-- ---------------------------------------------------------------------
TRUNCATE TABLE
    detalle_evaluacion, evaluacion,
    detalle_planilla, planilla,
    asistencia,
    pago, cuenta_por_pagar,
    presupuesto, gasto,
    detalle_recepcion, recepcion,
    baja_inventario, meta_venta,
    movimiento_puntos, promocion,
    historial_precio, movimiento_stock,
    devolucion, ticket, item_venta, venta,
    detalle_orden_compra, orden_compra,
    lote, producto_proveedor, producto,
    turno, proveedor, cliente, empleado
RESTART IDENTITY CASCADE;

-- ---------------------------------------------------------------------
-- 2) Usuarios: conservar SOLO admin / cajero01 / gerente_test.
--    (empleado ya está vacío; id_admin_creador es ON DELETE SET NULL)
-- ---------------------------------------------------------------------
DELETE FROM usuario
 WHERE usuario NOT IN ('admin', 'cajero01', 'gerente_test');

-- Verificación dura: los 3 deben existir y quedar ACTIVOS.
DO $$
DECLARE v_n int;
BEGIN
    SELECT count(*) INTO v_n FROM usuario
     WHERE usuario IN ('admin', 'cajero01', 'gerente_test');
    IF v_n <> 3 THEN
        RAISE EXCEPTION 'Se esperaban los 3 usuarios base (admin, cajero01, gerente_test); hay %.', v_n;
    END IF;
    UPDATE usuario SET estado = 'ACTIVO';
END $$;

-- Fechas de creación coherentes con el año de historia que sembrará la
-- semilla (como si las cuentas existieran desde antes del primer día).
UPDATE usuario SET fecha_creacion = TIMESTAMP '2025-06-20 09:00:00'
 WHERE usuario IN ('admin', 'cajero01');
UPDATE usuario SET fecha_creacion = TIMESTAMP '2025-06-25 09:30:00'
 WHERE usuario = 'gerente_test';

-- La secuencia de usuario continúa después del id más alto conservado.
SELECT setval(pg_get_serial_sequence('usuario', 'id_usuario'),
              (SELECT max(id_usuario) FROM usuario));

-- ---------------------------------------------------------------------
-- 3) Categorías: exactamente las 8 canónicas del TPS, todas ACTIVAS.
--    (se eliminan categorías de prueba; producto ya está vacío)
-- ---------------------------------------------------------------------
DELETE FROM categoria
 WHERE nombre NOT IN ('ABARROTES','SNACKS','BEBIDAS','LICORES',
                      'LÁCTEOS','HIGIENE','LIMPIEZA','OTROS');
UPDATE categoria SET estado = 'ACTIVO';
INSERT INTO categoria (nombre)
SELECT n FROM unnest(ARRAY['ABARROTES','SNACKS','BEBIDAS','LICORES',
                           'LÁCTEOS','HIGIENE','LIMPIEZA','OTROS']) AS n
 WHERE NOT EXISTS (SELECT 1 FROM categoria c WHERE c.nombre = n);

-- ---------------------------------------------------------------------
-- 4) Configuración canónica (idéntica a los seeds de esquema.sql).
-- ---------------------------------------------------------------------
INSERT INTO parametro (clave, valor, descripcion) VALUES
    ('umbral_aprobacion_oc', '1000.00',
     'Monto total en soles sobre el cual una orden de compra requiere aprobación del Gerente (RF-COM-02)'),
    ('puntos_por_sol',        '1',   'Puntos otorgados por cada sol de compra (RF-VEN-01)'),
    ('puntos_por_sol_canje',  '100', 'Puntos equivalentes a S/ 1.00 de descuento al canjear (RF-VEN-01)'),
    ('canje_minimo_puntos',   '100', 'Mínimo de puntos para poder canjear (RF-VEN-01)'),
    ('segmento_periodo_dias', '90',  'Ventana en días para evaluar el segmento del cliente (RF-VEN-03)')
ON CONFLICT (clave) DO UPDATE SET valor = EXCLUDED.valor;

UPDATE segmento SET min_compras = 8, min_monto = 2000.00, orden_prioridad = 3 WHERE nombre = 'PREFERENTE';
UPDATE segmento SET min_compras = 3, min_monto =  500.00, orden_prioridad = 2 WHERE nombre = 'RECURRENTE';
UPDATE segmento SET min_compras = 0, min_monto =    0.00, orden_prioridad = 1 WHERE nombre = 'NUEVO';

COMMIT;

-- Resumen
SELECT u.id_usuario, u.usuario, u.rol, u.estado FROM usuario u ORDER BY u.id_usuario;
SELECT count(*) AS categorias FROM categoria;

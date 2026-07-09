-- =====================================================================
-- lotes_vencidos_demo.sql — datos SOLO para pruebas/presentación
-- ---------------------------------------------------------------------
-- Inserta 5 lotes YA VENCIDOS de 5 productos distintos. La app impide
-- registrar lotes con vencimiento pasado (validación deliberada), así que
-- aquí se insertan por SQL directo para poder demostrar el flujo FEFO,
-- las alertas de vencimiento y las bajas por "Vencido" en la presentación.
--
-- Uso:  docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/lotes_vencidos_demo.sql
--
-- Es IDEMPOTENTE: al re-ejecutarse revierte la corrida anterior (por el
-- prefijo de numero_lote 'L-2023-90x') antes de volver a insertar.
-- Para revertirlo por completo:
--   BEGIN;
--   UPDATE producto p SET stock = GREATEST(p.stock - l.stock_lote, 0)
--     FROM lote l WHERE l.id_producto = p.id_producto AND l.numero_lote LIKE 'L-2023-90%';
--   DELETE FROM lote WHERE numero_lote LIKE 'L-2023-90%';
--   COMMIT;
-- =====================================================================

BEGIN;

-- 1) Revertir cualquier corrida previa (idempotencia): descuenta el stock que
--    estos lotes de prueba habían sumado y borra los lotes.
UPDATE producto p
SET stock = GREATEST(p.stock - l.stock_lote, 0)
FROM lote l
WHERE l.id_producto = p.id_producto
  AND l.numero_lote LIKE 'L-2023-90%';

DELETE FROM lote WHERE numero_lote LIKE 'L-2023-90%';

-- 2) Elegir 5 productos activos (prioriza los perecibles) e insertar un lote
--    vencido para cada uno, con vencimientos escalonados en el pasado.
WITH elegidos AS (
    SELECT id_producto,
           GREATEST(costo_promedio, 1.00) AS costo,
           row_number() OVER (ORDER BY es_perecible DESC, id_producto) AS rn
    FROM producto
    WHERE estado = 'ACTIVO'
    ORDER BY es_perecible DESC, id_producto
    LIMIT 5
),
ins AS (
    INSERT INTO lote (id_producto, numero_lote, fecha_vencimiento,
                      stock_lote, costo_unitario, fecha_ingreso, estado)
    SELECT id_producto,
           'L-2023-' || to_char(900 + rn, 'FM000'),   -- L-2023-901 … L-2023-905
           CURRENT_DATE - ((rn * 15) + 10),            -- vencidos ~25 a ~85 días atrás
           10,                                         -- stock del lote
           costo,
           CURRENT_DATE - ((rn * 15) + 100),           -- fecha de ingreso coherente (anterior al vencimiento)
           'VENCIDO'
    FROM elegidos
    RETURNING id_producto, stock_lote
)
-- 3) Sumar el stock de esos lotes al stock del catálogo (como haría una recepción).
UPDATE producto p
SET stock = p.stock + i.stock_lote
FROM ins i
WHERE p.id_producto = i.id_producto;

COMMIT;

-- Verificación rápida:
--   SELECT l.numero_lote, pr.nombre, l.fecha_vencimiento, l.stock_lote, l.estado
--   FROM lote l JOIN producto pr ON pr.id_producto = l.id_producto
--   WHERE l.numero_lote LIKE 'L-2023-90%' ORDER BY l.numero_lote;

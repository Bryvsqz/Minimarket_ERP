-- =====================================================================
-- mig_gasto_medio_pago.sql — migración incremental (G-4)
-- ---------------------------------------------------------------------
-- Agrega la columna 'medio_pago' a la tabla 'gasto' para poder desglosar
-- los gastos operativos por efectivo/digital en el flujo de caja (RF-FIN-03).
-- Antes, el flujo de caja mostraba los gastos solo en el total (columnas
-- Efectivo/Digital vacías) porque el gasto no guardaba el medio de pago.
--
-- Ejecutar UNA vez sobre la BD ya poblada (es idempotente: usa IF NOT EXISTS):
--   docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/mig_gasto_medio_pago.sql
--
-- En un clon nuevo NO hace falta: sql/esquema.sql ya crea la columna.
-- =====================================================================

ALTER TABLE gasto
    ADD COLUMN IF NOT EXISTS medio_pago VARCHAR(15) NOT NULL DEFAULT 'EFECTIVO';

-- El CHECK se agrega por separado para poder tolerar reejecuciones.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'gasto_medio_pago_check'
    ) THEN
        ALTER TABLE gasto
            ADD CONSTRAINT gasto_medio_pago_check CHECK (medio_pago IN ('EFECTIVO','DIGITAL'));
    END IF;
END $$;

-- =====================================================================
--  ERP Galax — VERIFICACIÓN de la semilla histórica
--  Invariantes de coherencia entre módulos. Toda fila debe decir OK;
--  'fallas' > 0 indica el número de registros que rompen la regla.
--
--  Uso:  docker exec -i galax_erp_db psql -U galax -d galax_erp < sql/verificacion_semilla.sql
-- =====================================================================

\set ON_ERROR_STOP on

-- ---------------------------------------------------------------------
-- 1) Invariantes (todas deben dar OK / 0 fallas)
-- ---------------------------------------------------------------------
-- Nota: el POS redondea el subtotal de la LÍNEA consolidada por producto;
-- una línea de perecible partida por FEFO en sublíneas se reagrupa antes
-- de redondear (mismo cálculo que VentaController.calcularTotal).
SELECT '01 venta.total = Σ ítems − canje' AS invariante,
       count(*) AS fallas,
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END AS resultado
FROM (
    SELECT v.id_venta
    FROM venta v
    JOIN (SELECT g.id_venta,
                 sum(round(g.precio_unitario * g.cantidad
                           * (1 - round(g.descuento / 100.0, 4)), 2)) AS bruto
          FROM (SELECT iv.id_venta, iv.id_producto, iv.precio_unitario, iv.descuento,
                       sum(iv.cantidad) AS cantidad
                FROM item_venta iv
                GROUP BY iv.id_venta, iv.id_producto, iv.precio_unitario, iv.descuento) g
          GROUP BY g.id_venta) s ON s.id_venta = v.id_venta
    LEFT JOIN (SELECT mp.id_venta, sum(mp.equivalente_soles) AS canje
               FROM movimiento_puntos mp WHERE mp.tipo = 'CANJE'
               GROUP BY mp.id_venta) c ON c.id_venta = v.id_venta
    WHERE v.estado = 'COBRADA'
      AND v.total <> round(s.bruto - COALESCE(c.canje, 0), 2)
) f

UNION ALL
SELECT '02 ticket 1:1 con venta COBRADA', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM venta v LEFT JOIN ticket t ON t.id_venta = v.id_venta
WHERE v.estado = 'COBRADA' AND t.id_ticket IS NULL

UNION ALL
SELECT '03 correlativo = GLX-<id_ticket>', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM ticket WHERE correlativo <> 'GLX-' || lpad(id_ticket::text, 6, '0')

UNION ALL
SELECT '04 kardex encadenado (lag.stock_nuevo = stock_anterior)', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM (
    SELECT id_movimiento,
           lag(stock_nuevo) OVER (PARTITION BY id_producto
                                  ORDER BY fecha_hora, id_movimiento) AS prev,
           stock_anterior
    FROM movimiento_stock
) k WHERE k.prev IS NOT NULL AND k.prev <> k.stock_anterior

UNION ALL
SELECT '05 stock actual = último stock_nuevo del kardex', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM producto p
JOIN LATERAL (
    SELECT m.stock_nuevo FROM movimiento_stock m
    WHERE m.id_producto = p.id_producto
    ORDER BY m.fecha_hora DESC, m.id_movimiento DESC LIMIT 1
) u ON true
WHERE p.stock <> u.stock_nuevo

UNION ALL
SELECT '06 stock del perecible = Σ stock de sus lotes', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM producto p
LEFT JOIN (SELECT id_producto, sum(stock_lote) AS s FROM lote GROUP BY id_producto) l
       ON l.id_producto = p.id_producto
WHERE p.es_perecible AND p.stock <> COALESCE(l.s, 0)

UNION ALL
SELECT '07 saldo_puntos = Σ ACUMULA − Σ CANJE', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM cliente c
LEFT JOIN (SELECT id_cliente,
                  sum(CASE WHEN tipo = 'ACUMULA' THEN puntos ELSE -puntos END) AS s
           FROM movimiento_puntos GROUP BY id_cliente) m ON m.id_cliente = c.id_cliente
WHERE c.saldo_puntos <> COALESCE(m.s, 0)

UNION ALL
SELECT '08 CxP: saldo = monto − Σ pagos y estado coherente', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM cuenta_por_pagar cx
LEFT JOIN (SELECT id_cxp, sum(monto) AS pagado FROM pago GROUP BY id_cxp) p
       ON p.id_cxp = cx.id_cxp
WHERE cx.saldo <> round(cx.monto - COALESCE(p.pagado, 0), 2)
   OR cx.estado <> CASE WHEN cx.saldo = 0 THEN 'PAGADA'
                        WHEN cx.saldo < cx.monto THEN 'PARCIAL'
                        ELSE 'PENDIENTE' END

UNION ALL
SELECT '09 OC: cantidad_recibida = Σ detalle_recepcion (y ≤ pedida)', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM detalle_orden_compra doc
LEFT JOIN (SELECT r.id_orden, dr.id_producto, sum(dr.cantidad_recibida) AS s
           FROM detalle_recepcion dr JOIN recepcion r USING (id_recepcion)
           GROUP BY r.id_orden, dr.id_producto) rx
       ON rx.id_orden = doc.id_orden AND rx.id_producto = doc.id_producto
WHERE doc.cantidad_recibida <> COALESCE(rx.s, 0)
   OR doc.cantidad_recibida > doc.cantidad

UNION ALL
SELECT '10 turnos: ninguno abierto y num_ventas correcto', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM turno t
LEFT JOIN (SELECT id_turno, count(*) AS n FROM venta
           WHERE estado = 'COBRADA' GROUP BY id_turno) v ON v.id_turno = t.id_turno
WHERE t.estado = 'ABIERTO' OR t.num_ventas <> COALESCE(v.n, 0)

UNION ALL
SELECT '11 arqueo: efectivo_calc = ventas efectivo − reembolsos de la ventana', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM turno t
LEFT JOIN (SELECT id_turno, sum(total) AS efec FROM venta
           WHERE estado = 'COBRADA' AND metodo_pago = 'EFECTIVO'
           GROUP BY id_turno) ve ON ve.id_turno = t.id_turno
LEFT JOIN (SELECT tt.id_turno, sum(d.monto_devolver) AS reemb
           FROM devolucion d
           JOIN venta vo ON vo.id_venta = d.id_venta_original
           JOIN turno tt ON d.fecha_hora >= tt.fecha_apertura
                        AND d.fecha_hora <  tt.fecha_cierre
           WHERE d.tipo_resolucion = 'REEMBOLSO' AND vo.metodo_pago = 'EFECTIVO'
           GROUP BY tt.id_turno) re ON re.id_turno = t.id_turno
WHERE t.total_efectivo_calc <> round(COALESCE(ve.efec, 0) - COALESCE(re.reemb, 0), 2)

UNION ALL
SELECT '12 planilla: total_neto = Σ detalle y PAGADA ⇔ gasto PERSONAL', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM planilla pl
LEFT JOIN (SELECT id_planilla, sum(neto) AS s FROM detalle_planilla
           GROUP BY id_planilla) dp ON dp.id_planilla = pl.id_planilla
LEFT JOIN gasto g ON g.categoria = 'PERSONAL'
                 AND g.descripcion = 'Planilla ' || pl.periodo
WHERE pl.total_neto <> COALESCE(dp.s, 0)
   OR (pl.estado = 'PAGADA') <> (g.id_gasto IS NOT NULL)

UNION ALL
SELECT '13 evaluación: puntaje = promedio de sus criterios', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM evaluacion ev
JOIN (SELECT id_evaluacion, round(avg(puntaje), 2) AS prom
      FROM detalle_evaluacion GROUP BY id_evaluacion) de USING (id_evaluacion)
WHERE ev.puntaje <> de.prom

UNION ALL
SELECT '14 sin stocks negativos ni lotes negativos', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM (SELECT id_producto FROM producto WHERE stock < 0
      UNION ALL SELECT id_producto FROM lote WHERE stock_lote < 0) x

UNION ALL
SELECT '15 ítems FEFO: todo ítem de perecible referencia un lote', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM item_venta iv JOIN producto p USING (id_producto)
WHERE p.es_perecible AND iv.id_lote IS NULL

UNION ALL
-- Rotación de personal: ninguna venta antes de que exista la cuenta del cajero
-- (p. ej. el cajero contratado a mitad de año no vende antes de su ingreso).
SELECT '16 ninguna venta previa a la creación de la cuenta del cajero', count(*),
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END
FROM venta v JOIN usuario u ON u.id_usuario = v.id_cajero
WHERE v.estado = 'COBRADA' AND v.fecha_hora < u.fecha_creacion

ORDER BY invariante;

-- ---------------------------------------------------------------------
-- 2) Panorama del año (revisión a ojo)
-- ---------------------------------------------------------------------
SELECT to_char(fecha_hora, 'YYYY-MM') AS mes,
       count(*)                        AS ventas,
       round(sum(total), 2)            AS venta_total,
       round(avg(total), 2)            AS ticket_promedio
FROM venta WHERE estado = 'COBRADA'
GROUP BY 1 ORDER BY 1;

SELECT 'ventas' AS tabla, count(*) FROM venta          UNION ALL
SELECT 'item_venta',      count(*) FROM item_venta     UNION ALL
SELECT 'tickets',         count(*) FROM ticket         UNION ALL
SELECT 'turnos',          count(*) FROM turno          UNION ALL
SELECT 'ordenes_compra',  count(*) FROM orden_compra   UNION ALL
SELECT 'recepciones',     count(*) FROM recepcion      UNION ALL
SELECT 'lotes',           count(*) FROM lote           UNION ALL
SELECT 'cxp',             count(*) FROM cuenta_por_pagar UNION ALL
SELECT 'pagos',           count(*) FROM pago           UNION ALL
SELECT 'mov_stock',       count(*) FROM movimiento_stock UNION ALL
SELECT 'bajas',           count(*) FROM baja_inventario UNION ALL
SELECT 'devoluciones',    count(*) FROM devolucion     UNION ALL
SELECT 'gastos',          count(*) FROM gasto          UNION ALL
SELECT 'planillas',       count(*) FROM planilla       UNION ALL
SELECT 'asistencias',     count(*) FROM asistencia     UNION ALL
SELECT 'evaluaciones',    count(*) FROM evaluacion     UNION ALL
SELECT 'clientes',        count(*) FROM cliente        UNION ALL
SELECT 'mov_puntos',      count(*) FROM movimiento_puntos UNION ALL
SELECT 'promociones',     count(*) FROM promocion      UNION ALL
SELECT 'metas',           count(*) FROM meta_venta     UNION ALL
SELECT 'presupuestos',    count(*) FROM presupuesto;

-- Plantel de caja: ventana operativa de cada cajero (debe verse la rotación:
-- uno cubre todo el año, otro solo los primeros meses, otro solo los últimos).
SELECT u.usuario                              AS cajero,
       count(*)                               AS ventas,
       min(v.fecha_hora)::date                AS primera_venta,
       max(v.fecha_hora)::date                AS ultima_venta,
       round(sum(v.total), 2)                 AS venta_total
FROM venta v JOIN usuario u ON u.id_usuario = v.id_cajero
WHERE v.estado = 'COBRADA'
GROUP BY u.usuario ORDER BY primera_venta;

-- Empleados y su estado (Rosa debe quedar INACTIVO tras renunciar)
SELECT nombres || ' ' || apellidos AS empleado, cargo, estado, fecha_ingreso
FROM empleado ORDER BY id_empleado;

-- Estados con "vida" para las bandejas de la app
SELECT estado, count(*) FROM orden_compra GROUP BY estado ORDER BY estado;
SELECT estado, count(*) FROM cuenta_por_pagar GROUP BY estado ORDER BY estado;
SELECT estado, count(*) FROM evaluacion GROUP BY estado ORDER BY estado;
SELECT estado, count(*) FROM lote GROUP BY estado ORDER BY estado;
SELECT segmento, count(*) FROM cliente GROUP BY segmento ORDER BY segmento;

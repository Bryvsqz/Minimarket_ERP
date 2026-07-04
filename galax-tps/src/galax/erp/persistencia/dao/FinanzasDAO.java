package galax.erp.persistencia.dao;

import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * FinanzasDAO — consultas de solo lectura para el módulo Finanzas (M4).
 * Alimenta: estado de resultados (RF-FIN-01), flujo de caja (RF-FIN-03), el
 * dashboard del módulo (serie de ingresos vs. egresos) y los reportes derivados
 * (libro de ventas, libro de compras). No modifica datos: todos los
 * INSERT/UPDATE van por GastoDAO/PresupuestoDAO.
 */
public class FinanzasDAO extends BaseDAO {

    // ── Estado de resultados (RF-FIN-01) ─────────────────────────────────────

    /**
     * Agrega vw_margen_item por período 'YYYY-MM'.
     * Devuelve filas: [categoria(String), venta_neta(BigDecimal), costo(BigDecimal), margen_bruto(BigDecimal)]
     */
    public List<Object[]> margenPorCategoria(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT categoria, " +
                     "  COALESCE(SUM(venta_neta), 0)    AS venta_neta, " +
                     "  COALESCE(SUM(costo), 0)         AS costo, " +
                     "  COALESCE(SUM(margen_bruto), 0)  AS margen_bruto " +
                     "FROM vw_margen_item " +
                     "WHERE TO_CHAR(fecha_hora, 'YYYY-MM') = ? " +
                     "GROUP BY categoria " +
                     "ORDER BY venta_neta DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{
                        rs.getString("categoria"),
                        rs.getBigDecimal("venta_neta"),
                        rs.getBigDecimal("costo"),
                        rs.getBigDecimal("margen_bruto")
                    });
                return lista;
            }
        }
    }

    /** Detalle por producto de una categoría (fila expandida de "Margen por categoría"). */
    public List<Object[]> margenPorProducto(Connection conn, String periodo, String categoria) throws SQLException {
        String sql = "SELECT producto, " +
                     "  COALESCE(SUM(venta_neta), 0)    AS venta_neta, " +
                     "  COALESCE(SUM(costo), 0)         AS costo, " +
                     "  COALESCE(SUM(margen_bruto), 0)  AS margen_bruto " +
                     "FROM vw_margen_item " +
                     "WHERE TO_CHAR(fecha_hora, 'YYYY-MM') = ? AND categoria = ? " +
                     "GROUP BY producto " +
                     "ORDER BY venta_neta DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            ps.setString(2, categoria);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{
                        rs.getString("producto"),
                        rs.getBigDecimal("venta_neta"),
                        rs.getBigDecimal("costo"),
                        rs.getBigDecimal("margen_bruto")
                    });
                return lista;
            }
        }
    }

    /**
     * Totales globales del período: [venta_neta_total, costo_total, margen_bruto_total].
     */
    public BigDecimal[] totalesEstadoResultados(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " +
                     "  COALESCE(SUM(venta_neta), 0)   AS venta_neta, " +
                     "  COALESCE(SUM(costo), 0)        AS costo, " +
                     "  COALESCE(SUM(margen_bruto), 0) AS margen " +
                     "FROM vw_margen_item " +
                     "WHERE TO_CHAR(fecha_hora, 'YYYY-MM') = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next())
                    return new BigDecimal[]{
                        rs.getBigDecimal("venta_neta"),
                        rs.getBigDecimal("costo"),
                        rs.getBigDecimal("margen")
                    };
                return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO};
            }
        }
    }

    // ── Flujo de caja (RF-FIN-03) ─────────────────────────────────────────────

    /**
     * Ingresos NETOS por ventas del período, desglosados por método de pago.
     * Agrupa EFECTIVO vs. YAPE/PLIN (tratados como transferencia digital) y RESTA
     * las devoluciones tipo REEMBOLSO (dinero que salió de caja), atribuidas por
     * la fecha de la devolución y al método de pago de la venta original — así
     * Finanzas cuadra con el arqueo del cierre de caja.
     * Devuelve filas: [metodo_normalizado(String), total(BigDecimal)]
     *   metodo_normalizado: 'EFECTIVO' o 'DIGITAL'
     */
    public List<Object[]> ingresosPorMetodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT metodo, COALESCE(SUM(total), 0) AS total FROM ( " +
                     "  SELECT CASE WHEN metodo_pago = 'EFECTIVO' THEN 'EFECTIVO' ELSE 'DIGITAL' END AS metodo, " +
                     "         total " +
                     "  FROM venta WHERE estado = 'COBRADA' AND TO_CHAR(fecha_hora, 'YYYY-MM') = ? " +
                     "  UNION ALL " +
                     "  SELECT CASE WHEN v.metodo_pago = 'EFECTIVO' THEN 'EFECTIVO' ELSE 'DIGITAL' END, " +
                     "         -d.monto_devolver " +
                     "  FROM devolucion d JOIN venta v ON v.id_venta = d.id_venta_original " +
                     "  WHERE d.tipo_resolucion = 'REEMBOLSO' AND TO_CHAR(d.fecha_hora, 'YYYY-MM') = ? " +
                     ") t GROUP BY metodo ORDER BY metodo";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            ps.setString(2, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("metodo"), rs.getBigDecimal("total")});
                return lista;
            }
        }
    }

    /**
     * Ingresos NETOS por ventas de UN DÍA, desglosados por método (EFECTIVO/DIGITAL),
     * restando los REEMBOLSOS del día (mismo criterio que ingresosPorMetodo).
     * Para el KPI "Caja del día" del dashboard del Gerente.
     */
    public List<Object[]> ingresosPorMetodoDia(Connection conn, java.time.LocalDate fecha) throws SQLException {
        String sql = "SELECT metodo, COALESCE(SUM(total), 0) AS total FROM ( " +
                     "  SELECT CASE WHEN metodo_pago = 'EFECTIVO' THEN 'EFECTIVO' ELSE 'DIGITAL' END AS metodo, " +
                     "         total " +
                     "  FROM venta WHERE estado = 'COBRADA' AND fecha_hora::date = ? " +
                     "  UNION ALL " +
                     "  SELECT CASE WHEN v.metodo_pago = 'EFECTIVO' THEN 'EFECTIVO' ELSE 'DIGITAL' END, " +
                     "         -d.monto_devolver " +
                     "  FROM devolucion d JOIN venta v ON v.id_venta = d.id_venta_original " +
                     "  WHERE d.tipo_resolucion = 'REEMBOLSO' AND d.fecha_hora::date = ? " +
                     ") t GROUP BY metodo ORDER BY metodo";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(fecha));
            ps.setDate(2, java.sql.Date.valueOf(fecha));
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("metodo"), rs.getBigDecimal("total")});
                return lista;
            }
        }
    }

    /**
     * Egresos por pagos de cuentas por pagar del período.
     * Devuelve filas: [metodo(String), total(BigDecimal)]
     */
    public List<Object[]> egresosPagosPorMetodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT metodo, COALESCE(SUM(monto), 0) AS total " +
                     "FROM pago " +
                     "WHERE TO_CHAR(fecha, 'YYYY-MM') = ? " +
                     "GROUP BY metodo " +
                     "ORDER BY metodo";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("metodo"), rs.getBigDecimal("total")});
                return lista;
            }
        }
    }

    /** Total de ingresos NETOS del período: ventas COBRADAS − reembolsos del período. */
    public BigDecimal totalIngresos(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " +
                     "  COALESCE((SELECT SUM(total) FROM venta " +
                     "            WHERE estado = 'COBRADA' AND TO_CHAR(fecha_hora, 'YYYY-MM') = ?), 0) " +
                     "- COALESCE((SELECT SUM(monto_devolver) FROM devolucion " +
                     "            WHERE tipo_resolucion = 'REEMBOLSO' AND TO_CHAR(fecha_hora, 'YYYY-MM') = ?), 0)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            ps.setString(2, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    /** Total de egresos por pagos CxP del período. */
    public BigDecimal totalEgresosCompras(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM pago WHERE TO_CHAR(fecha, 'YYYY-MM') = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    // ── Dashboard: serie ingresos vs. egresos por rango ──────────────────────

    /** Punto (fecha, monto) de un flujo de caja, para la serie del dashboard. */
    public static class PuntoFlujo {
        public final java.time.LocalDateTime fecha;
        public final BigDecimal monto;
        public PuntoFlujo(java.time.LocalDateTime fecha, BigDecimal monto) {
            this.fecha = fecha; this.monto = monto;
        }
    }

    /**
     * Ingresos NETOS en el rango [desde, hasta): ventas COBRADAS más los REEMBOLSOS
     * como montos negativos (en la fecha de la devolución), para que la serie del
     * dashboard refleje lo que realmente entró a caja.
     */
    public List<PuntoFlujo> puntosIngresos(Connection conn, java.time.LocalDateTime desde,
                                           java.time.LocalDateTime hasta) throws SQLException {
        String sql = "SELECT fecha_hora, total FROM venta " +
                     "WHERE estado = 'COBRADA' AND fecha_hora >= ? AND fecha_hora < ? " +
                     "UNION ALL " +
                     "SELECT fecha_hora, -monto_devolver FROM devolucion " +
                     "WHERE tipo_resolucion = 'REEMBOLSO' AND fecha_hora >= ? AND fecha_hora < ? " +
                     "ORDER BY 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, java.sql.Timestamp.valueOf(desde));
            ps.setTimestamp(2, java.sql.Timestamp.valueOf(hasta));
            ps.setTimestamp(3, java.sql.Timestamp.valueOf(desde));
            ps.setTimestamp(4, java.sql.Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                List<PuntoFlujo> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new PuntoFlujo(rs.getTimestamp(1).toLocalDateTime(), rs.getBigDecimal(2)));
                return lista;
            }
        }
    }

    /**
     * Egresos de caja en el rango: pagos de CxP + gastos operativos (ambas tablas
     * guardan la fecha como DATE; se llevan a las 00:00 para agrupar por período).
     */
    public List<PuntoFlujo> puntosEgresos(Connection conn, java.time.LocalDateTime desde,
                                          java.time.LocalDateTime hasta) throws SQLException {
        String sql = "SELECT fecha, monto FROM pago WHERE fecha >= ? AND fecha < ? " +
                     "UNION ALL " +
                     "SELECT fecha, monto FROM gasto WHERE fecha >= ? AND fecha < ? " +
                     "ORDER BY 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setDate(1, java.sql.Date.valueOf(desde.toLocalDate()));
            ps.setDate(2, java.sql.Date.valueOf(hasta.toLocalDate()));
            ps.setDate(3, java.sql.Date.valueOf(desde.toLocalDate()));
            ps.setDate(4, java.sql.Date.valueOf(hasta.toLocalDate()));
            try (ResultSet rs = ps.executeQuery()) {
                List<PuntoFlujo> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new PuntoFlujo(rs.getDate(1).toLocalDate().atStartOfDay(),
                                             rs.getBigDecimal(2)));
                return lista;
            }
        }
    }

    // ── Libros contables derivados (agregado de nota) ────────────────────────

    /** Fila del libro de ventas: una venta cobrada con su ticket y cliente. */
    public static class FilaLibroVenta {
        public final java.time.LocalDateTime fecha;
        public final String comprobante;   // correlativo GLX-… (o "—" si no emitió ticket)
        public final String cliente;       // razón/nombre o "Público general"
        public final BigDecimal total;
        public FilaLibroVenta(java.time.LocalDateTime fecha, String comprobante,
                              String cliente, BigDecimal total) {
            this.fecha = fecha; this.comprobante = comprobante;
            this.cliente = cliente; this.total = total;
        }
    }

    public List<FilaLibroVenta> libroVentas(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT v.fecha_hora, t.correlativo, c.nombres_apellidos AS cliente, v.total " +
                     "FROM venta v " +
                     "LEFT JOIN ticket t ON t.id_venta = v.id_venta " +
                     "LEFT JOIN cliente c ON c.id_cliente = v.id_cliente " +
                     "WHERE v.estado = 'COBRADA' AND TO_CHAR(v.fecha_hora, 'YYYY-MM') = ? " +
                     "ORDER BY v.fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<FilaLibroVenta> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new FilaLibroVenta(
                        rs.getTimestamp("fecha_hora").toLocalDateTime(),
                        rs.getString("correlativo") != null ? rs.getString("correlativo") : "—",
                        rs.getString("cliente") != null ? rs.getString("cliente") : "Público general",
                        rs.getBigDecimal("total")));
                return lista;
            }
        }
    }

    /** Fila del libro de compras: una recepción de mercadería con su proveedor. */
    public static class FilaLibroCompra {
        public final java.time.LocalDateTime fecha;
        public final String ruc;
        public final String proveedor;
        public final String referencia;    // "OC-n / REC-m"
        public final BigDecimal total;     // suma de líneas recibidas a costo
        public FilaLibroCompra(java.time.LocalDateTime fecha, String ruc, String proveedor,
                               String referencia, BigDecimal total) {
            this.fecha = fecha; this.ruc = ruc; this.proveedor = proveedor;
            this.referencia = referencia; this.total = total;
        }
    }

    public List<FilaLibroCompra> libroCompras(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT r.fecha_hora, pr.ruc, pr.razon_social, r.id_recepcion, r.id_orden, " +
                     "  COALESCE(SUM(dr.cantidad_recibida * dr.costo_unitario), 0) AS total " +
                     "FROM recepcion r " +
                     "JOIN orden_compra oc ON oc.id_orden = r.id_orden " +
                     "JOIN proveedor pr ON pr.id_proveedor = oc.id_proveedor " +
                     "LEFT JOIN detalle_recepcion dr ON dr.id_recepcion = r.id_recepcion " +
                     "WHERE TO_CHAR(r.fecha_hora, 'YYYY-MM') = ? " +
                     "GROUP BY r.fecha_hora, pr.ruc, pr.razon_social, r.id_recepcion, r.id_orden " +
                     "ORDER BY r.fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<FilaLibroCompra> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new FilaLibroCompra(
                        rs.getTimestamp("fecha_hora").toLocalDateTime(),
                        rs.getString("ruc"),
                        rs.getString("razon_social"),
                        "OC-" + rs.getInt("id_orden") + " / REC-" + rs.getInt("id_recepcion"),
                        rs.getBigDecimal("total")));
                return lista;
            }
        }
    }

    /** Saldo pendiente total de las cuentas por pagar (pasivo del balance simplificado). */
    public BigDecimal saldoTotalCxP(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(SUM(saldo), 0) FROM cuenta_por_pagar WHERE estado <> 'PAGADA'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }
}

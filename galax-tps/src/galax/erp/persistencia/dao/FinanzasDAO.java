package galax.erp.persistencia.dao;

import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * FinanzasDAO — consultas de solo lectura para el módulo Finanzas (M4).
 * Alimenta: estado de resultados (RF-FIN-01), flujo de caja (RF-FIN-03).
 * No modifica datos: todos los INSERT/UPDATE van por GastoDAO/PresupuestoDAO.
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
     * Ingresos por ventas del período, desglosados por método de pago.
     * Agrupa EFECTIVO vs. YAPE/PLIN (tratados como transferencia digital).
     * Devuelve filas: [metodo_normalizado(String), total(BigDecimal)]
     *   metodo_normalizado: 'EFECTIVO' o 'DIGITAL'
     */
    public List<Object[]> ingresosPorMetodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " +
                     "  CASE WHEN metodo_pago = 'EFECTIVO' THEN 'EFECTIVO' ELSE 'DIGITAL' END AS metodo, " +
                     "  COALESCE(SUM(total), 0) AS total " +
                     "FROM venta " +
                     "WHERE estado = 'COBRADA' AND TO_CHAR(fecha_hora, 'YYYY-MM') = ? " +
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

    /** Total de ingresos por ventas COBRADAS del período. */
    public BigDecimal totalIngresos(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT COALESCE(SUM(total), 0) FROM venta " +
                     "WHERE estado = 'COBRADA' AND TO_CHAR(fecha_hora, 'YYYY-MM') = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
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
}

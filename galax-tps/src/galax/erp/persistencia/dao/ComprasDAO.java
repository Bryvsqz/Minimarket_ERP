package galax.erp.persistencia.dao;

import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ComprasDAO — consultas de solo lectura que alimentan el dashboard del módulo
 * Compras / Aprovisionamiento (pestaña Resumen). No modifica datos: los INSERT/
 * UPDATE del módulo van por OrdenCompraDAO/RecepcionDAO/CuentaPorPagarDAO/PagoDAO.
 *
 * Criterio "compra comprometida": toda OC que salió del circuito de edición y no
 * fue rechazada/anulada (excluye BORRADOR, RECHAZADA y ANULADA). Es el monto que
 * el negocio se comprometió a comprar en el período, coherente con el mockup
 * galax_dashboard_modulo_compras.
 */
public class ComprasDAO extends BaseDAO {

    private static final String ESTADOS_COMPROMETIDOS =
        "('PENDIENTE_APROBACION','APROBADA','ENVIADA','RECIBIDA_PARCIAL','RECIBIDA_TOTAL')";

    // ── Serie del gráfico "Compras del período" ──────────────────────────────

    /** Punto (fecha de emisión, total) de una OC comprometida, para la serie del rango. */
    public static class PuntoCompra {
        public final LocalDateTime fecha;
        public final BigDecimal total;
        public PuntoCompra(LocalDateTime fecha, BigDecimal total) { this.fecha = fecha; this.total = total; }
    }

    public List<PuntoCompra> comprasEnRango(Connection conn, LocalDateTime desde,
                                            LocalDateTime hasta) throws SQLException {
        String sql = "SELECT fecha_emision, total FROM orden_compra " +
                     "WHERE estado IN " + ESTADOS_COMPROMETIDOS + " " +
                     "AND fecha_emision >= ? AND fecha_emision < ? ORDER BY fecha_emision";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                List<PuntoCompra> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new PuntoCompra(rs.getTimestamp("fecha_emision").toLocalDateTime(),
                                              rs.getBigDecimal("total")));
                return lista;
            }
        }
    }

    // ── KPIs ─────────────────────────────────────────────────────────────────

    /** Total comprometido en compras del período 'YYYY-MM'. */
    public BigDecimal totalComprasPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT COALESCE(SUM(total), 0) FROM orden_compra " +
                     "WHERE estado IN " + ESTADOS_COMPROMETIDOS + " " +
                     "AND TO_CHAR(fecha_emision, 'YYYY-MM') = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    public int contarPorAprobar(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM orden_compra WHERE estado = 'PENDIENTE_APROBACION'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public int contarProveedoresActivos(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM proveedor WHERE estado = 'ACTIVO'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** Saldo pendiente total de las cuentas por pagar no pagadas. */
    public BigDecimal saldoTotalCxP(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(SUM(saldo), 0) FROM cuenta_por_pagar WHERE estado <> 'PAGADA'";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    // ── Distribuciones (dona de estados + barras de proveedor) ───────────────

    /** OC por estado (todas, orden fijo del ciclo de vida) → estado → cantidad. */
    public Map<String, Integer> conteoPorEstado(Connection conn) throws SQLException {
        String sql = "SELECT estado, COUNT(*) AS n FROM orden_compra GROUP BY estado";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Map<String, Integer> mapa = new LinkedHashMap<>();
            while (rs.next()) mapa.put(rs.getString("estado"), rs.getInt("n"));
            return mapa;
        }
    }

    /** Fila del ranking de gasto por proveedor (compras comprometidas). */
    public static class GastoProveedor {
        public final String razonSocial;
        public final BigDecimal monto;
        public GastoProveedor(String razonSocial, BigDecimal monto) {
            this.razonSocial = razonSocial; this.monto = monto;
        }
    }

    public List<GastoProveedor> gastoPorProveedor(Connection conn, int topN) throws SQLException {
        String sql = "SELECT pr.razon_social, COALESCE(SUM(oc.total), 0) AS monto " +
                     "FROM orden_compra oc JOIN proveedor pr ON pr.id_proveedor = oc.id_proveedor " +
                     "WHERE oc.estado IN " + ESTADOS_COMPROMETIDOS + " " +
                     "GROUP BY pr.razon_social ORDER BY monto DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, topN);
            try (ResultSet rs = ps.executeQuery()) {
                List<GastoProveedor> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new GastoProveedor(rs.getString("razon_social"),
                                                 rs.getBigDecimal("monto")));
                return lista;
            }
        }
    }

    // ── Cuentas por pagar próximas ───────────────────────────────────────────

    /** CxP con saldo pendiente, con el proveedor resuelto, ordenada por vencimiento. */
    public static class CxpProxima {
        public final String proveedor;
        public final LocalDate vencimiento;
        public final BigDecimal saldo;
        public CxpProxima(String proveedor, LocalDate vencimiento, BigDecimal saldo) {
            this.proveedor = proveedor; this.vencimiento = vencimiento; this.saldo = saldo;
        }
    }

    public List<CxpProxima> cxpProximas(Connection conn, int topN) throws SQLException {
        String sql = "SELECT pr.razon_social, c.fecha_vencimiento, c.saldo " +
                     "FROM cuenta_por_pagar c " +
                     "JOIN orden_compra oc ON oc.id_orden = c.id_orden " +
                     "JOIN proveedor pr ON pr.id_proveedor = oc.id_proveedor " +
                     "WHERE c.estado <> 'PAGADA' " +
                     "ORDER BY c.fecha_vencimiento LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, topN);
            try (ResultSet rs = ps.executeQuery()) {
                List<CxpProxima> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new CxpProxima(rs.getString("razon_social"),
                                             rs.getDate("fecha_vencimiento").toLocalDate(),
                                             rs.getBigDecimal("saldo")));
                return lista;
            }
        }
    }
}

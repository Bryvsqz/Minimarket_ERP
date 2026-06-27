package galax.erp.persistencia.dao;

import galax.erp.dominio.CuentaPorPagar;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** CuentaPorPagarDAO — CRUD sobre 'cuenta_por_pagar' (RF-COM-04). */
public class CuentaPorPagarDAO extends BaseDAO {

    private static final String COLS =
        "id_cxp, id_orden, id_recepcion, monto, saldo, fecha_emision, fecha_vencimiento, estado";

    public CuentaPorPagar buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cuenta_por_pagar WHERE id_cxp = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public CuentaPorPagar buscarPorOrden(Connection conn, int idOrden) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cuenta_por_pagar WHERE id_orden = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idOrden);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public List<CuentaPorPagar> listarTodas(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cuenta_por_pagar ORDER BY fecha_vencimiento, estado";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<CuentaPorPagar> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public List<CuentaPorPagar> listarPendientes(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cuenta_por_pagar " +
                     "WHERE estado IN ('PENDIENTE','PARCIAL') ORDER BY fecha_vencimiento";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<CuentaPorPagar> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public int crear(Connection conn, CuentaPorPagar cxp) throws SQLException {
        String sql = "INSERT INTO cuenta_por_pagar " +
                     "(id_orden, id_recepcion, monto, saldo, fecha_emision, fecha_vencimiento, estado) " +
                     "VALUES (?,?,?,?,?,?,?) RETURNING id_cxp";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cxp.getIdOrden());
            setIntOrNull(ps, 2, cxp.getIdRecepcion());
            setDecimal(ps, 3, cxp.getMonto());
            setDecimal(ps, 4, cxp.getSaldo());
            setDate(ps, 5, cxp.getFechaEmision());
            setDate(ps, 6, cxp.getFechaVencimiento());
            ps.setString(7, cxp.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                cxp.setId(id);
                return id;
            }
        }
    }

    /** Descuenta el saldo y recalcula el estado (PARCIAL / PAGADA). */
    public void registrarPago(Connection conn, int idCxp, BigDecimal montoPago) throws SQLException {
        String sql = "UPDATE cuenta_por_pagar " +
                     "SET saldo = saldo - ?, " +
                     "    estado = CASE WHEN saldo - ? <= 0 THEN 'PAGADA' ELSE 'PARCIAL' END " +
                     "WHERE id_cxp = ? AND saldo >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setDecimal(ps, 1, montoPago);
            setDecimal(ps, 2, montoPago);
            ps.setInt(3, idCxp);
            setDecimal(ps, 4, montoPago);
            int filas = ps.executeUpdate();
            if (filas == 0) throw new SQLException(
                "El monto del pago supera el saldo de la cuenta por pagar (id=" + idCxp + ").");
        }
    }

    private CuentaPorPagar mapear(ResultSet rs) throws SQLException {
        CuentaPorPagar c = new CuentaPorPagar();
        c.setId(rs.getInt("id_cxp"));
        c.setIdOrden(rs.getInt("id_orden"));
        int idRec = rs.getInt("id_recepcion");
        if (!rs.wasNull()) c.setIdRecepcion(idRec);
        c.setMonto(rs.getBigDecimal("monto"));
        c.setSaldo(rs.getBigDecimal("saldo"));
        java.sql.Date fe = rs.getDate("fecha_emision");
        if (fe != null) c.setFechaEmision(fe.toLocalDate());
        java.sql.Date fv = rs.getDate("fecha_vencimiento");
        if (fv != null) c.setFechaVencimiento(fv.toLocalDate());
        c.setEstado(rs.getString("estado"));
        return c;
    }
}

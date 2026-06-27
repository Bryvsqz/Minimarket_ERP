package galax.erp.persistencia.dao;

import galax.erp.dominio.Venta;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * VentaDAO — acceso CRUD a la tabla 'venta'.
 * insertar(conn, v) con id explícito: solo migración.
 * crearConIdGenerado: alta desde la app (SERIAL, devuelve el id asignado).
 */
public class VentaDAO extends BaseDAO {

    private static final String COLS =
        "id_venta, fecha_hora, id_cajero, id_turno, id_cliente, metodo_pago, total, estado";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Venta v) throws SQLException {
        String sql = "INSERT INTO venta (" + COLS + ") VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, v.getId());
            setTimestamp(ps, 2, v.getFechaHora());
            ps.setInt(3, v.getIdCajero());
            setIntOrNull(ps, 4, v.getIdTurno());
            setIntOrNull(ps, 5, v.getIdCliente());
            setStringOrNull(ps, 6, v.getMetodoPago());
            setDecimal(ps, 7, v.getTotal());
            ps.setString(8, v.getEstado());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    /** Inserta una venta y devuelve el id asignado por el SERIAL. */
    public int crearConIdGenerado(Connection conn, Venta v) throws SQLException {
        String sql = "INSERT INTO venta (fecha_hora, id_cajero, id_turno, id_cliente, " +
                     "metodo_pago, total, estado) VALUES (?,?,?,?,?,?,?) RETURNING id_venta";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setTimestamp(ps, 1, v.getFechaHora());
            ps.setInt(2, v.getIdCajero());
            setIntOrNull(ps, 3, v.getIdTurno());
            setIntOrNull(ps, 4, v.getIdCliente());
            setStringOrNull(ps, 5, v.getMetodoPago());
            setDecimal(ps, 6, v.getTotal());
            ps.setString(7, v.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                v.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Venta buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE id_venta = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Venta> listarPorTurno(Connection conn, int idTurno) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE id_turno = ? ORDER BY fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTurno);
            try (ResultSet rs = ps.executeQuery()) {
                List<Venta> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Últimas n ventas cobradas, para el dashboard y el módulo de reportes. */
    public List<Venta> listarRecientes(Connection conn, int limite) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE estado = 'COBRADA' " +
                     "ORDER BY fecha_hora DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<Venta> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Total de ventas cobradas del día (para KPI del dashboard). */
    public java.math.BigDecimal totalVentasHoy(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(SUM(total),0) FROM venta " +
                     "WHERE estado='COBRADA' AND fecha_hora::date = CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    /** Número de ventas cobradas del día. */
    public int contarVentasHoy(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM venta WHERE estado='COBRADA' AND fecha_hora::date = CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Venta mapear(ResultSet rs) throws SQLException {
        Venta v = new Venta();
        v.setId(rs.getInt("id_venta"));
        v.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        v.setIdCajero(rs.getInt("id_cajero"));
        int idTurno = rs.getInt("id_turno"); v.setIdTurno(rs.wasNull() ? null : idTurno);
        int idCliente = rs.getInt("id_cliente"); v.setIdCliente(rs.wasNull() ? null : idCliente);
        v.setMetodoPago(rs.getString("metodo_pago"));
        v.setTotal(rs.getBigDecimal("total"));
        v.setEstado(rs.getString("estado"));
        return v;
    }
}

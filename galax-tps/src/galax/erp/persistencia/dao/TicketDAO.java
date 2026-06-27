package galax.erp.persistencia.dao;

import galax.erp.dominio.Ticket;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * TicketDAO — acceso CRUD a la tabla 'ticket'.
 * El correlativo tiene formato GLX-000001 (Ticket.generarCorrelativo).
 */
public class TicketDAO extends BaseDAO {

    private static final String COLS =
        "id_ticket, correlativo, id_venta, fecha_hora, total_cobrado, monto_pagado, vuelto, impreso";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Ticket t) throws SQLException {
        String sql = "INSERT INTO ticket (" + COLS + ") VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.getId());
            ps.setString(2, t.getCorrelativo());
            ps.setInt(3, t.getIdVenta());
            setTimestamp(ps, 4, t.getFechaHora());
            setDecimal(ps, 5, t.getTotalCobrado());
            setDecimal(ps, 6, t.getMontoPagado());
            setDecimal(ps, 7, t.getVuelto());
            ps.setBoolean(8, t.isImpreso());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app (SERIAL) ──────────────────────────────────────────
    public int crearConIdGenerado(Connection conn, Ticket t) throws SQLException {
        String sql = "INSERT INTO ticket (correlativo, id_venta, fecha_hora, total_cobrado, " +
                     "monto_pagado, vuelto, impreso) VALUES (?,?,?,?,?,?,?) RETURNING id_ticket";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, t.getCorrelativo());
            ps.setInt(2, t.getIdVenta());
            setTimestamp(ps, 3, t.getFechaHora());
            setDecimal(ps, 4, t.getTotalCobrado());
            setDecimal(ps, 5, t.getMontoPagado());
            setDecimal(ps, 6, t.getVuelto());
            ps.setBoolean(7, t.isImpreso());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                t.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Ticket buscarPorCorrelativo(Connection conn, String correlativo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM ticket WHERE correlativo = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, correlativo.toUpperCase().trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Ticket buscarPorIdVenta(Connection conn, int idVenta) throws SQLException {
        String sql = "SELECT " + COLS + " FROM ticket WHERE id_venta = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Ticket> listarRecientes(Connection conn, int limite) throws SQLException {
        String sql = "SELECT " + COLS + " FROM ticket ORDER BY fecha_hora DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<Ticket> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /**
     * Obtiene el siguiente número de correlativo (MAX actual + 1).
     * Se ejecuta DENTRO de la transacción de cobro para evitar duplicados.
     */
    public int siguienteNumeroCorrelativo(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(MAX(id_ticket), 0) + 1 FROM ticket";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Ticket mapear(ResultSet rs) throws SQLException {
        Ticket t = new Ticket();
        t.setId(rs.getInt("id_ticket"));
        t.setCorrelativo(rs.getString("correlativo"));
        t.setIdVenta(rs.getInt("id_venta"));
        t.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        t.setTotalCobrado(rs.getBigDecimal("total_cobrado"));
        t.setMontoPagado(rs.getBigDecimal("monto_pagado"));
        t.setVuelto(rs.getBigDecimal("vuelto"));
        t.setImpreso(rs.getBoolean("impreso"));
        return t;
    }
}

package galax.erp.persistencia.dao;

import galax.erp.dominio.Devolucion;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * DevolucionDAO — acceso CRUD a la tabla 'devolucion'.
 */
public class DevolucionDAO extends BaseDAO {

    private static final String COLS =
        "id_devolucion, id_venta_original, correlativo_ticket, id_producto, nombre_producto, " +
        "cantidad, monto_devolver, tipo_resolucion, motivo, id_admin, nombre_admin, fecha_hora";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Devolucion d) throws SQLException {
        String sql = "INSERT INTO devolucion (" + COLS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, d.getId());
            llenarPs(ps, d, 2);
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    public int crearConIdGenerado(Connection conn, Devolucion d) throws SQLException {
        String sql = "INSERT INTO devolucion (id_venta_original, correlativo_ticket, id_producto, " +
                     "nombre_producto, cantidad, monto_devolver, tipo_resolucion, motivo, " +
                     "id_admin, nombre_admin) VALUES (?,?,?,?,?,?,?,?,?,?) RETURNING id_devolucion";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            llenarPs(ps, d, 1);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                d.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public List<Devolucion> listarTodas(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM devolucion ORDER BY fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Devolucion> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public List<Devolucion> listarPorVenta(Connection conn, int idVenta) throws SQLException {
        String sql = "SELECT " + COLS + " FROM devolucion WHERE id_venta_original = ? ORDER BY fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                List<Devolucion> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    // ── Helper interno ──────────────────────────────────────────────────────
    /** Llena el PS desde la posición offset (sin id_devolucion ni fecha_hora). */
    private void llenarPs(PreparedStatement ps, Devolucion d, int offset) throws SQLException {
        ps.setInt(offset,     d.getIdVentaOriginal());
        ps.setString(offset+1, d.getCorrelativoTicket());
        ps.setInt(offset+2,   d.getIdProducto());
        ps.setString(offset+3, d.getNombreProducto());
        ps.setInt(offset+4,   d.getCantidad());
        setDecimal(ps, offset+5, d.getMontoDevolver());
        ps.setString(offset+6, d.getTipoResolucion());
        setStringOrNull(ps, offset+7, d.getMotivo());
        ps.setInt(offset+8,   d.getIdAdmin());
        ps.setString(offset+9, d.getNombreAdmin());
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Devolucion mapear(ResultSet rs) throws SQLException {
        Devolucion d = new Devolucion();
        d.setId(rs.getInt("id_devolucion"));
        d.setIdVentaOriginal(rs.getInt("id_venta_original"));
        d.setCorrelativoTicket(rs.getString("correlativo_ticket"));
        d.setIdProducto(rs.getInt("id_producto"));
        d.setNombreProducto(rs.getString("nombre_producto"));
        d.setCantidad(rs.getInt("cantidad"));
        d.setMontoDevolver(rs.getBigDecimal("monto_devolver"));
        d.setTipoResolucion(rs.getString("tipo_resolucion"));
        d.setMotivo(rs.getString("motivo"));
        d.setIdAdmin(rs.getInt("id_admin"));
        d.setNombreAdmin(rs.getString("nombre_admin"));
        d.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        return d;
    }
}

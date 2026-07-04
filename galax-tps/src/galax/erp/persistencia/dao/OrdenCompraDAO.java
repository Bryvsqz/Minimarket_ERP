package galax.erp.persistencia.dao;

import galax.erp.dominio.OrdenCompra;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** OrdenCompraDAO — CRUD sobre 'orden_compra' (RF-COM-02). */
public class OrdenCompraDAO extends BaseDAO {

    private static final String COLS =
        "id_orden, id_proveedor, fecha_emision, total, estado, " +
        "id_usuario_crea, id_gerente_aprueba, fecha_aprobacion, observacion";

    public OrdenCompra buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM orden_compra WHERE id_orden = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public List<OrdenCompra> listarTodas(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM orden_compra ORDER BY fecha_emision DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<OrdenCompra> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public List<OrdenCompra> listarPorEstado(Connection conn, String estado) throws SQLException {
        String sql = "SELECT " + COLS + " FROM orden_compra WHERE estado = ? ORDER BY fecha_emision DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, estado);
            try (ResultSet rs = ps.executeQuery()) {
                List<OrdenCompra> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public List<OrdenCompra> listarPorProveedor(Connection conn, int idProveedor) throws SQLException {
        String sql = "SELECT " + COLS + " FROM orden_compra WHERE id_proveedor = ? ORDER BY fecha_emision DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProveedor);
            try (ResultSet rs = ps.executeQuery()) {
                List<OrdenCompra> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Nº de órdenes del proveedor: si tiene, no puede eliminarse (solo inactivarse). */
    public int contarPorProveedor(Connection conn, int idProveedor) throws SQLException {
        String sql = "SELECT COUNT(*) FROM orden_compra WHERE id_proveedor = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProveedor);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    /** Crea una OC nueva; la BD asigna id_orden con SERIAL. */
    public int crear(Connection conn, OrdenCompra oc) throws SQLException {
        String sql = "INSERT INTO orden_compra " +
                     "(id_proveedor, fecha_emision, total, estado, id_usuario_crea) " +
                     "VALUES (?,?,?,?,?) RETURNING id_orden";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, oc.getIdProveedor());
            setTimestamp(ps, 2, oc.getFechaEmision());
            setDecimal(ps, 3, oc.getTotal());
            ps.setString(4, oc.getEstado());
            ps.setInt(5, oc.getIdUsuarioCrea());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                oc.setId(id);
                return id;
            }
        }
    }

    /** Actualiza el total recalculado de la OC. */
    public void actualizarTotal(Connection conn, int idOrden, BigDecimal total) throws SQLException {
        String sql = "UPDATE orden_compra SET total=? WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setDecimal(ps, 1, total);
            ps.setInt(2, idOrden);
            ps.executeUpdate();
        }
    }

    /** Actualiza solo el estado (transiciones simples: BORRADOR→ENVIADA, etc.). */
    public void actualizarEstado(Connection conn, int idOrden, String nuevoEstado) throws SQLException {
        String sql = "UPDATE orden_compra SET estado=? WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoEstado);
            ps.setInt(2, idOrden);
            ps.executeUpdate();
        }
    }

    /** Anula la OC dejando el motivo (y quién anuló) en 'observacion'. */
    public void anular(Connection conn, int idOrden, String observacion) throws SQLException {
        String sql = "UPDATE orden_compra SET estado='ANULADA', observacion=? WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, observacion);
            ps.setInt(2, idOrden);
            ps.executeUpdate();
        }
    }

    /** Elimina físicamente un BORRADOR; el detalle cae por ON DELETE CASCADE. */
    public void eliminar(Connection conn, int idOrden) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM orden_compra WHERE id_orden=?")) {
            ps.setInt(1, idOrden);
            ps.executeUpdate();
        }
    }

    /** Registra la resolución del Gerente (aprobación o rechazo). */
    public void registrarResolucion(Connection conn, int idOrden,
            String nuevoEstado, int idGerente, String observacion) throws SQLException {
        String sql = "UPDATE orden_compra " +
                     "SET estado=?, id_gerente_aprueba=?, fecha_aprobacion=now(), observacion=? " +
                     "WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, nuevoEstado);
            ps.setInt(2, idGerente);
            setStringOrNull(ps, 3, observacion);
            ps.setInt(4, idOrden);
            ps.executeUpdate();
        }
    }

    private OrdenCompra mapear(ResultSet rs) throws SQLException {
        OrdenCompra oc = new OrdenCompra();
        oc.setId(rs.getInt("id_orden"));
        oc.setIdProveedor(rs.getInt("id_proveedor"));
        Timestamp ts = rs.getTimestamp("fecha_emision");
        if (ts != null) oc.setFechaEmision(ts.toLocalDateTime());
        oc.setTotal(rs.getBigDecimal("total"));
        oc.setEstado(rs.getString("estado"));
        oc.setIdUsuarioCrea(rs.getInt("id_usuario_crea"));
        int idGer = rs.getInt("id_gerente_aprueba");
        if (!rs.wasNull()) oc.setIdGerenteAprueba(idGer);
        Timestamp tsAp = rs.getTimestamp("fecha_aprobacion");
        if (tsAp != null) oc.setFechaAprobacion(tsAp.toLocalDateTime());
        oc.setObservacion(rs.getString("observacion"));
        return oc;
    }
}

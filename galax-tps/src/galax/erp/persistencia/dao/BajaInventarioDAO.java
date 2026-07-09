package galax.erp.persistencia.dao;

import galax.erp.dominio.BajaInventario;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * BajaInventarioDAO — acceso CRUD a la tabla 'baja_inventario' (RF-INV-03).
 * Las bajas son documentos de auditoría inmutables; solo se crean y se leen.
 */
public class BajaInventarioDAO extends BaseDAO {

    // ── Creación ─────────────────────────────────────────────────────────────

    /** Registra una baja; la BD asigna id_baja (SERIAL) y fecha_hora (DEFAULT now()). */
    public int crearConIdGenerado(Connection conn, BajaInventario b) throws SQLException {
        String sql =
            "INSERT INTO baja_inventario " +
            "(id_producto, id_lote, nombre_producto, cantidad, motivo, " +
            " costo_unitario, id_responsable, nombre_responsable) " +
            "VALUES (?,?,?,?,?,?,?,?) RETURNING id_baja";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, b.getIdProducto());
            if (b.getIdLote() != null) ps.setInt(2, b.getIdLote());
            else                        ps.setNull(2, Types.INTEGER);
            ps.setString(3, b.getNombreProducto());
            ps.setInt(4, b.getCantidad());
            ps.setString(5, b.getMotivo());
            setDecimal(ps, 6, b.getCostoUnitario());
            ps.setInt(7, b.getIdResponsable());
            ps.setString(8, b.getNombreResponsable());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                b.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ─────────────────────────────────────────────────────────────

    public List<BajaInventario> listar(Connection conn) throws SQLException {
        List<BajaInventario> lista = new ArrayList<>();
        String sql =
            "SELECT b.id_baja, b.id_producto, b.id_lote, b.nombre_producto, b.cantidad, b.motivo, " +
            "       b.costo_unitario, b.id_responsable, b.nombre_responsable, b.fecha_hora, " +
            "       l.numero_lote " +
            "FROM baja_inventario b LEFT JOIN lote l ON l.id_lote = b.id_lote " +
            "ORDER BY b.fecha_hora DESC";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) lista.add(mapear(rs));
        }
        return lista;
    }

    public List<BajaInventario> listarPorProducto(Connection conn, int idProducto) throws SQLException {
        List<BajaInventario> lista = new ArrayList<>();
        String sql =
            "SELECT b.id_baja, b.id_producto, b.id_lote, b.nombre_producto, b.cantidad, b.motivo, " +
            "       b.costo_unitario, b.id_responsable, b.nombre_responsable, b.fecha_hora, " +
            "       l.numero_lote " +
            "FROM baja_inventario b LEFT JOIN lote l ON l.id_lote = b.id_lote " +
            "WHERE b.id_producto = ? ORDER BY b.fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private BajaInventario mapear(ResultSet rs) throws SQLException {
        BajaInventario b = new BajaInventario();
        b.setId(rs.getInt("id_baja"));
        b.setIdProducto(rs.getInt("id_producto"));
        int idLote = rs.getInt("id_lote");
        b.setIdLote(rs.wasNull() ? null : idLote);
        b.setNumeroLote(rs.getString("numero_lote"));
        b.setNombreProducto(rs.getString("nombre_producto"));
        b.setCantidad(rs.getInt("cantidad"));
        b.setMotivo(rs.getString("motivo"));
        b.setCostoUnitario(rs.getBigDecimal("costo_unitario"));
        b.setIdResponsable(rs.getInt("id_responsable"));
        b.setNombreResponsable(rs.getString("nombre_responsable"));
        Timestamp ts = rs.getTimestamp("fecha_hora");
        if (ts != null) b.setFechaHora(ts.toLocalDateTime());
        return b;
    }
}

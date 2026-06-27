package galax.erp.persistencia.dao;

import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** DetalleOrdenCompraDAO — líneas de una OC con soporte de recepción parcial. */
public class DetalleOrdenCompraDAO extends BaseDAO {

    private static final String COLS =
        "id_detalle, id_orden, id_producto, cantidad, costo_unitario, cantidad_recibida";

    public List<DetalleOrdenCompra> listarPorOrden(Connection conn, int idOrden) throws SQLException {
        String sql = "SELECT " + COLS + " FROM detalle_orden_compra WHERE id_orden = ? ORDER BY id_detalle";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idOrden);
            try (ResultSet rs = ps.executeQuery()) {
                List<DetalleOrdenCompra> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public int crear(Connection conn, DetalleOrdenCompra d) throws SQLException {
        String sql = "INSERT INTO detalle_orden_compra (id_orden, id_producto, cantidad, costo_unitario) " +
                     "VALUES (?,?,?,?) RETURNING id_detalle";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, d.getIdOrden());
            ps.setInt(2, d.getIdProducto());
            ps.setInt(3, d.getCantidad());
            setDecimal(ps, 4, d.getCostoUnitario());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                d.setId(id);
                return id;
            }
        }
    }

    /** Elimina todas las líneas de una OC (para recrear al editar un BORRADOR). */
    public void eliminarPorOrden(Connection conn, int idOrden) throws SQLException {
        String sql = "DELETE FROM detalle_orden_compra WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idOrden);
            ps.executeUpdate();
        }
    }

    /** Suma cantidad_recibida tras una recepción parcial o total. */
    public void incrementarCantidadRecibida(Connection conn, int idDetalle, int cantidadAdicional) throws SQLException {
        String sql = "UPDATE detalle_orden_compra " +
                     "SET cantidad_recibida = cantidad_recibida + ? " +
                     "WHERE id_detalle = ? AND cantidad_recibida + ? <= cantidad";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cantidadAdicional);
            ps.setInt(2, idDetalle);
            ps.setInt(3, cantidadAdicional);
            int filas = ps.executeUpdate();
            if (filas == 0) throw new SQLException(
                "No se pudo actualizar la cantidad recibida: excede la cantidad pedida (detalle " + idDetalle + ").");
        }
    }

    /** Calcula el total de la OC a partir de sus líneas (cantidad * costo_unitario). */
    public BigDecimal calcularTotal(Connection conn, int idOrden) throws SQLException {
        String sql = "SELECT COALESCE(SUM(cantidad * costo_unitario), 0) FROM detalle_orden_compra WHERE id_orden=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idOrden);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    private DetalleOrdenCompra mapear(ResultSet rs) throws SQLException {
        DetalleOrdenCompra d = new DetalleOrdenCompra();
        d.setId(rs.getInt("id_detalle"));
        d.setIdOrden(rs.getInt("id_orden"));
        d.setIdProducto(rs.getInt("id_producto"));
        d.setCantidad(rs.getInt("cantidad"));
        d.setCostoUnitario(rs.getBigDecimal("costo_unitario"));
        d.setCantidadRecibida(rs.getInt("cantidad_recibida"));
        return d;
    }
}

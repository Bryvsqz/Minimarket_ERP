package galax.erp.persistencia.dao;

import galax.erp.dominio.ProductoProveedor;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** ProductoProveedorDAO — tabla puente N:M producto–proveedor (RF-COM-01). */
public class ProductoProveedorDAO extends BaseDAO {

    public List<ProductoProveedor> listarPorProveedor(Connection conn, int idProveedor) throws SQLException {
        String sql = "SELECT id_producto, id_proveedor, precio_costo_ref " +
                     "FROM producto_proveedor WHERE id_proveedor = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProveedor);
            try (ResultSet rs = ps.executeQuery()) {
                List<ProductoProveedor> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public List<ProductoProveedor> listarPorProducto(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT id_producto, id_proveedor, precio_costo_ref " +
                     "FROM producto_proveedor WHERE id_producto = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                List<ProductoProveedor> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Conteo de productos vinculados por proveedor (columna "Prod." del maestro). */
    public Map<Integer, Integer> contarPorProveedor(Connection conn) throws SQLException {
        String sql = "SELECT id_proveedor, COUNT(*) FROM producto_proveedor GROUP BY id_proveedor";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Map<Integer, Integer> conteos = new HashMap<>();
            while (rs.next()) conteos.put(rs.getInt(1), rs.getInt(2));
            return conteos;
        }
    }

    /** INSERT OR REPLACE (upsert) del vínculo. */
    public void vincular(Connection conn, ProductoProveedor pp) throws SQLException {
        String sql = "INSERT INTO producto_proveedor (id_producto, id_proveedor, precio_costo_ref) " +
                     "VALUES (?,?,?) ON CONFLICT (id_producto, id_proveedor) " +
                     "DO UPDATE SET precio_costo_ref = EXCLUDED.precio_costo_ref";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, pp.getIdProducto());
            ps.setInt(2, pp.getIdProveedor());
            setDecimal(ps, 3, pp.getPrecioCostoRef());
            ps.executeUpdate();
        }
    }

    public void desvincular(Connection conn, int idProducto, int idProveedor) throws SQLException {
        String sql = "DELETE FROM producto_proveedor WHERE id_producto=? AND id_proveedor=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            ps.setInt(2, idProveedor);
            ps.executeUpdate();
        }
    }

    private ProductoProveedor mapear(ResultSet rs) throws SQLException {
        ProductoProveedor pp = new ProductoProveedor();
        pp.setIdProducto(rs.getInt("id_producto"));
        pp.setIdProveedor(rs.getInt("id_proveedor"));
        pp.setPrecioCostoRef(rs.getBigDecimal("precio_costo_ref"));
        return pp;
    }
}

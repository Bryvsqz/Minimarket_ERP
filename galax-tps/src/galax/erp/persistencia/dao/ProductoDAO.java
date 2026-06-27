package galax.erp.persistencia.dao;

import galax.erp.dominio.Producto;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * ProductoDAO — acceso a la tabla 'producto'. Inserción con id explícito (migración).
 */
public class ProductoDAO extends BaseDAO {

    public void insertar(Connection conn, Producto p) throws SQLException {
        String sql = "INSERT INTO producto "
                   + "(id_producto, codigo_barras, nombre, id_categoria, precio_venta, "
                   + " costo_promedio, stock, stock_minimo, es_perecible, estado) "
                   + "VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, p.getId());
            ps.setString(2, p.getCodigoBarras());
            ps.setString(3, p.getNombre());
            ps.setInt(4, p.getIdCategoria());
            setDecimal(ps, 5, p.getPrecioVenta());
            setDecimal(ps, 6, p.getCostoPromedio());
            ps.setInt(7, p.getStock());
            ps.setInt(8, p.getStockMinimo());
            ps.setBoolean(9, p.isEsPerecible());
            ps.setString(10, p.getEstado());
            ps.executeUpdate();
        }
    }
}

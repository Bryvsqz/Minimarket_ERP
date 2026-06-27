package galax.erp.persistencia.dao;

import galax.erp.dominio.ItemVenta;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * ItemVentaDAO — acceso a la tabla 'item_venta'. Inserción con id explícito.
 * id_lote e id_promocion van NULL en la migración (el TPS no los tenía).
 */
public class ItemVentaDAO extends BaseDAO {

    public void insertar(Connection conn, ItemVenta i) throws SQLException {
        String sql = "INSERT INTO item_venta "
                   + "(id_item, id_venta, id_producto, id_lote, nombre_producto, cantidad, "
                   + " precio_unitario, descuento, id_promocion) "
                   + "VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, i.getId());
            ps.setInt(2, i.getIdVenta());
            ps.setInt(3, i.getIdProducto());
            setIntOrNull(ps, 4, i.getIdLote());
            ps.setString(5, i.getNombreProducto());
            ps.setInt(6, i.getCantidad());
            setDecimal(ps, 7, i.getPrecioUnitario());
            setDecimal(ps, 8, i.getDescuento());
            setIntOrNull(ps, 9, i.getIdPromocion());
            ps.executeUpdate();
        }
    }
}

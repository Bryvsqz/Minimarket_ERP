package galax.erp.persistencia.dao;

import galax.erp.dominio.MovimientoStock;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * MovimientoStockDAO — acceso a la tabla 'movimiento_stock'. Inserción con id
 * explícito. precio_compra_unit va NULL cuando el movimiento no es un INGRESO.
 */
public class MovimientoStockDAO extends BaseDAO {

    public void insertar(Connection conn, MovimientoStock m) throws SQLException {
        String sql = "INSERT INTO movimiento_stock "
                   + "(id_movimiento, id_producto, nombre_producto, tipo, stock_anterior, stock_nuevo, "
                   + " precio_compra_unit, id_usuario, nombre_usuario, fecha_hora, referencia) "
                   + "VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, m.getId());
            ps.setInt(2, m.getIdProducto());
            ps.setString(3, m.getNombreProducto());
            ps.setString(4, m.getTipo());
            ps.setInt(5, m.getStockAnterior());
            ps.setInt(6, m.getStockNuevo());
            ps.setBigDecimal(7, m.getPrecioCompraUnit()); // nullable
            ps.setInt(8, m.getIdUsuario());
            ps.setString(9, m.getNombreUsuario());
            setTimestamp(ps, 10, m.getFechaHora());
            setStringOrNull(ps, 11, m.getReferencia());
            ps.executeUpdate();
        }
    }
}

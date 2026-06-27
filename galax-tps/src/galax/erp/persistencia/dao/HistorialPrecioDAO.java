package galax.erp.persistencia.dao;

import galax.erp.dominio.HistorialPrecio;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * HistorialPrecioDAO — acceso a la tabla 'historial_precio'. Inserción con id explícito.
 */
public class HistorialPrecioDAO extends BaseDAO {

    public void insertar(Connection conn, HistorialPrecio h) throws SQLException {
        String sql = "INSERT INTO historial_precio "
                   + "(id_historial, id_producto, nombre_producto, pv_anterior, pv_nuevo, "
                   + " pc_anterior, pc_nuevo, id_admin, nombre_admin, fecha_hora) "
                   + "VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, h.getId());
            ps.setInt(2, h.getIdProducto());
            ps.setString(3, h.getNombreProducto());
            setDecimal(ps, 4, h.getPvAnterior());
            setDecimal(ps, 5, h.getPvNuevo());
            setDecimal(ps, 6, h.getPcAnterior());
            setDecimal(ps, 7, h.getPcNuevo());
            ps.setInt(8, h.getIdAdmin());
            ps.setString(9, h.getNombreAdmin());
            setTimestamp(ps, 10, h.getFechaHora());
            ps.executeUpdate();
        }
    }
}

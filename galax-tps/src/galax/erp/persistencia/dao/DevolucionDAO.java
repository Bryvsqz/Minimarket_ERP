package galax.erp.persistencia.dao;

import galax.erp.dominio.Devolucion;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * DevolucionDAO — acceso a la tabla 'devolucion'. Inserción con id explícito.
 */
public class DevolucionDAO extends BaseDAO {

    public void insertar(Connection conn, Devolucion d) throws SQLException {
        String sql = "INSERT INTO devolucion "
                   + "(id_devolucion, id_venta_original, correlativo_ticket, id_producto, nombre_producto, "
                   + " cantidad, monto_devolver, tipo_resolucion, motivo, id_admin, nombre_admin, fecha_hora) "
                   + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, d.getId());
            ps.setInt(2, d.getIdVentaOriginal());
            ps.setString(3, d.getCorrelativoTicket());
            ps.setInt(4, d.getIdProducto());
            ps.setString(5, d.getNombreProducto());
            ps.setInt(6, d.getCantidad());
            setDecimal(ps, 7, d.getMontoDevolver());
            ps.setString(8, d.getTipoResolucion());
            setStringOrNull(ps, 9, d.getMotivo());
            ps.setInt(10, d.getIdAdmin());
            ps.setString(11, d.getNombreAdmin());
            setTimestamp(ps, 12, d.getFechaHora());
            ps.executeUpdate();
        }
    }
}

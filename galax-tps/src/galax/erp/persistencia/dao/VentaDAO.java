package galax.erp.persistencia.dao;

import galax.erp.dominio.Venta;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * VentaDAO — acceso a la tabla 'venta'. Inserción con id explícito (migración).
 */
public class VentaDAO extends BaseDAO {

    public void insertar(Connection conn, Venta v) throws SQLException {
        String sql = "INSERT INTO venta "
                   + "(id_venta, fecha_hora, id_cajero, id_turno, id_cliente, metodo_pago, total, estado) "
                   + "VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, v.getId());
            setTimestamp(ps, 2, v.getFechaHora());
            ps.setInt(3, v.getIdCajero());
            setIntOrNull(ps, 4, v.getIdTurno());
            setIntOrNull(ps, 5, v.getIdCliente());
            setStringOrNull(ps, 6, v.getMetodoPago());
            setDecimal(ps, 7, v.getTotal());
            ps.setString(8, v.getEstado());
            ps.executeUpdate();
        }
    }
}

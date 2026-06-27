package galax.erp.persistencia.dao;

import galax.erp.dominio.Cliente;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * ClienteDAO — acceso a la tabla 'cliente'. Inserción con id explícito (migración).
 */
public class ClienteDAO extends BaseDAO {

    public void insertar(Connection conn, Cliente c) throws SQLException {
        String sql = "INSERT INTO cliente "
                   + "(id_cliente, dni, nombres_apellidos, fecha_registro, saldo_puntos, segmento) "
                   + "VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getId());
            setStringOrNull(ps, 2, c.getDni());
            ps.setString(3, c.getNombresApellidos());
            setTimestamp(ps, 4, c.getFechaRegistro());
            ps.setInt(5, c.getSaldoPuntos());
            ps.setString(6, c.getSegmento());
            ps.executeUpdate();
        }
    }
}

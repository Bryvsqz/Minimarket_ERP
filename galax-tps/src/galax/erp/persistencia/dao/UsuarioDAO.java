package galax.erp.persistencia.dao;

import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * UsuarioDAO — acceso a la tabla 'usuario'.
 *
 * En Fase A solo se implementa la inserción con id explícito (para preservar las
 * claves del TPS durante la migración). El CRUD completo se añadirá en Fase C.
 */
public class UsuarioDAO extends BaseDAO {

    /**
     * Inserta un usuario conservando su id original. id_admin_creador se inserta
     * como NULL cuando es null (centinela 0 del TPS = "sin creador").
     */
    public void insertar(Connection conn, Usuario u) throws SQLException {
        String sql = "INSERT INTO usuario "
                   + "(id_usuario, usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador) "
                   + "VALUES (?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, u.getId());
            ps.setString(2, u.getUsuario());
            ps.setString(3, u.getPasswordHash());
            ps.setString(4, u.getRol());
            ps.setString(5, u.getEstado());
            setTimestamp(ps, 6, u.getFechaCreacion());
            setIntOrNull(ps, 7, u.getIdAdminCreador());
            ps.executeUpdate();
        }
    }
}

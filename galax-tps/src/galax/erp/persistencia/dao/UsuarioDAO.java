package galax.erp.persistencia.dao;

import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * UsuarioDAO — acceso a la tabla 'usuario'.
 *
 * Este DAO FIJA EL PATRÓN que copian los demás módulos del ERP (M1-M5):
 *   - Cada método recibe la {@link Connection} desde fuera, para poder componerse
 *     dentro de una misma transacción {@link BaseDAO#enTransaccion}. El DAO NO abre
 *     ni cierra conexiones: esa responsabilidad es del controlador.
 *   - Para los parámetros nullable/tipados se usan los helpers de BaseDAO.
 *   - El mapeo fila→POJO se centraliza en un único método privado {@link #mapear}.
 *
 * Convención de altas:
 *   - {@link #insertar} conserva el id explícito (lo usó la migración del TPS).
 *   - {@link #crearConIdGenerado} delega el id al SERIAL de la BD (alta desde la app).
 *
 * Borrado SIEMPRE lógico (estado 'INACTIVO'); nunca se elimina físicamente.
 */
public class UsuarioDAO extends BaseDAO {

    /** Columnas en orden fijo: reutilizadas por los SELECT y por {@link #mapear}. */
    private static final String COLUMNAS =
        "id_usuario, usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador";

    // ==================================================================
    //   Altas
    // ==================================================================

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

    /**
     * Alta desde la aplicación: el id lo asigna el SERIAL de la BD y se recupera con
     * RETURNING. Devuelve el id generado (y lo fija en el POJO recibido).
     */
    public int crearConIdGenerado(Connection conn, Usuario u) throws SQLException {
        String sql = "INSERT INTO usuario "
                   + "(usuario, password_hash, rol, estado, fecha_creacion, id_admin_creador) "
                   + "VALUES (?,?,?,?,?,?) RETURNING id_usuario";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, u.getUsuario());
            ps.setString(2, u.getPasswordHash());
            ps.setString(3, u.getRol());
            ps.setString(4, u.getEstado());
            setTimestamp(ps, 5, u.getFechaCreacion());
            setIntOrNull(ps, 6, u.getIdAdminCreador());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int idGenerado = rs.getInt(1);
                u.setId(idGenerado);
                return idGenerado;
            }
        }
    }

    // ==================================================================
    //   Consultas
    // ==================================================================

    /** Devuelve el usuario por id, o null si no existe. */
    public Usuario obtenerPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE id_usuario = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /** Devuelve el usuario por nombre de usuario, o null si no existe. */
    public Usuario obtenerPorUsuario(Connection conn, String usuario) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM usuario WHERE usuario = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /** Lista todos los usuarios (activos e inactivos), ordenados por id. */
    public List<Usuario> listar(Connection conn) throws SQLException {
        String sql = "SELECT " + COLUMNAS + " FROM usuario ORDER BY id_usuario";
        List<Usuario> usuarios = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) usuarios.add(mapear(rs));
        }
        return usuarios;
    }

    /** True si ya existe un usuario con ese nombre (para validar unicidad). */
    public boolean existeUsuario(Connection conn, String usuario) throws SQLException {
        String sql = "SELECT 1 FROM usuario WHERE usuario = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, usuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /**
     * Cuenta administradores ACTIVOS, excluyendo opcionalmente un id (pásalo en 0
     * para no excluir a nadie). Sostiene la regla "no dejar el sistema sin admin".
     */
    public int contarAdminsActivos(Connection conn, int idExcluir) throws SQLException {
        String sql = "SELECT COUNT(*) FROM usuario "
                   + "WHERE rol = ? AND estado = ? AND id_usuario <> ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, Usuario.ROL_ADMINISTRADOR);
            ps.setString(2, Usuario.ESTADO_ACTIVO);
            ps.setInt(3, idExcluir);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    // ==================================================================
    //   Modificaciones
    // ==================================================================

    /** Actualiza nombre, hash, rol y estado del usuario (la fecha_creacion no se toca). */
    public void actualizar(Connection conn, Usuario u) throws SQLException {
        String sql = "UPDATE usuario SET usuario = ?, password_hash = ?, rol = ?, estado = ? "
                   + "WHERE id_usuario = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, u.getUsuario());
            ps.setString(2, u.getPasswordHash());
            ps.setString(3, u.getRol());
            ps.setString(4, u.getEstado());
            ps.setInt(5, u.getId());
            ps.executeUpdate();
        }
    }

    /** Borrado lógico / reactivación: solo cambia el estado (ACTIVO/INACTIVO). */
    public void cambiarEstado(Connection conn, int id, String estado) throws SQLException {
        String sql = "UPDATE usuario SET estado = ? WHERE id_usuario = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    // ==================================================================
    //   Mapeo fila → POJO
    // ==================================================================

    /** Construye un Usuario a partir de la fila actual del ResultSet. */
    private Usuario mapear(ResultSet rs) throws SQLException {
        Usuario u = new Usuario();
        u.setId(rs.getInt("id_usuario"));
        u.setUsuario(rs.getString("usuario"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setRol(rs.getString("rol"));
        u.setEstado(rs.getString("estado"));
        u.setFechaCreacion(rs.getTimestamp("fecha_creacion").toLocalDateTime());
        int idAdmin = rs.getInt("id_admin_creador");
        u.setIdAdminCreador(rs.wasNull() ? null : idAdmin);
        return u;
    }
}

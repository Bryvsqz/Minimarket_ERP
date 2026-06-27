package galax.erp.controlador;

import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.UsuarioDAO;
import galax.erp.seguridad.GestorSesion;
import galax.util.PasswordHasher;
import galax.util.Validator;

import java.util.ArrayList;
import java.util.List;

/**
 * UsuarioController (ERP) — gestión de cuentas de acceso contra la base de datos.
 *
 * Porta las reglas de negocio del UsuarioController del TPS (RBAC, unicidad,
 * protección del último administrador, no auto-desactivarse) pero reconectadas a
 * PostgreSQL vía {@link UsuarioDAO}. Cada operación de escritura se ejecuta dentro
 * de una transacción {@link BaseDAO#enTransaccion} para que valide y persista de
 * forma atómica.
 *
 * Diferencias con el TPS:
 *   - El sistema admite 3 roles: CAJERO, ADMINISTRADOR y GERENTE.
 *   - El "borrado" es lógico (estado INACTIVO); no hay eliminación física, acorde
 *     con la convención del esquema del ERP (preserva integridad referencial).
 */
public class UsuarioController {

    private static final UsuarioDAO usuarioDAO = new UsuarioDAO();

    public static class ResultadoUsuario {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, DUPLICADO, NO_ENCONTRADO, ERROR_SISTEMA }

        private final Estado estado;
        private final String mensaje;
        private final Usuario usuario;

        public ResultadoUsuario(Estado estado, String mensaje, Usuario usuario) {
            this.estado = estado;
            this.mensaje = mensaje;
            this.usuario = usuario;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Usuario getUsuario() { return usuario; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    // ====================================================================
    //   Listar
    // ====================================================================

    /** Lista todos los usuarios (solo accesible para administrador). */
    public static List<Usuario> listar(String token) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ArrayList<>();
        }
        try {
            return BaseDAO.enTransaccion(usuarioDAO::listar);
        } catch (Exception e) {
            System.err.println("[UsuarioController ERP] Error al listar: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    // ====================================================================
    //   Crear
    // ====================================================================

    /**
     * Crea un nuevo usuario. Valida formato y unicidad; el id lo asigna el SERIAL.
     * El creador queda registrado en id_admin_creador.
     */
    public static ResultadoUsuario crear(String token, String nombreUsuario,
                                         String passwordPlano, String rol) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return noAutorizado();
        }
        try {
            Validator.exigirUsuarioValido(nombreUsuario);
            Validator.exigirPasswordValido(passwordPlano);

            Usuario admin = GestorSesion.getUsuario(token);
            final String nombre = nombreUsuario.trim();

            // Construir y validar el POJO ANTES de tocar la BD (rol inválido falla aquí).
            Usuario nuevo = new Usuario();
            nuevo.setUsuario(nombre);
            nuevo.setPasswordHash(PasswordHasher.hashear(passwordPlano));
            nuevo.setRol(rol);
            nuevo.setEstado(Usuario.ESTADO_ACTIVO);
            nuevo.setIdAdminCreador(admin != null ? admin.getId() : null);

            return BaseDAO.enTransaccion(conn -> {
                if (usuarioDAO.existeUsuario(conn, nombre)) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DUPLICADO,
                        "El nombre de usuario ya está en uso. Elija uno diferente.", null);
                }
                usuarioDAO.crearConIdGenerado(conn, nuevo);
                return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                    "Usuario '" + nombre + "' creado correctamente.", nuevo);
            });
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[UsuarioController ERP] Error al crear: " + e.getMessage());
            return errorSistema("Error al crear el usuario. Intente nuevamente.");
        }
    }

    // ====================================================================
    //   Cambiar estado (activar / desactivar = borrado lógico)
    // ====================================================================

    /**
     * Cambia el estado de un usuario (ACTIVO ↔ INACTIVO). Protege: no desactivar al
     * último admin activo, ni la propia cuenta en sesión.
     */
    public static ResultadoUsuario cambiarEstado(String token, int idUsuario, String nuevoEstado) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return noAutorizado();
        }
        try {
            final boolean desactivando = Usuario.ESTADO_INACTIVO.equalsIgnoreCase(nuevoEstado);
            Usuario sesion = GestorSesion.getUsuario(token);
            if (desactivando && sesion != null && sesion.getId() == idUsuario) {
                return invalido("No puede desactivar su propia cuenta mientras está en sesión.");
            }
            return BaseDAO.enTransaccion(conn -> {
                Usuario u = usuarioDAO.obtenerPorId(conn, idUsuario);
                if (u == null) return noEncontrado();

                if (desactivando && u.esAdministrador()
                        && usuarioDAO.contarAdminsActivos(conn, idUsuario) == 0) {
                    return invalido("No se puede desactivar al último administrador activo del sistema.");
                }

                u.setEstado(nuevoEstado); // valida ACTIVO/INACTIVO
                usuarioDAO.cambiarEstado(conn, idUsuario, u.getEstado());
                return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                    "Usuario " + u.getUsuario() + " >> " + u.getEstado(), u);
            });
        } catch (IllegalArgumentException ex) {
            return invalido(ex.getMessage());
        } catch (Exception e) {
            return errorSistema("Error al cambiar el estado.");
        }
    }

    // ====================================================================
    //   Restablecer contraseña
    // ====================================================================

    /** Restablece la contraseña de un usuario (acción administrativa). */
    public static ResultadoUsuario restablecerPassword(String token, int idUsuario, String nuevaPassword) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return noAutorizado();
        }
        try {
            Validator.exigirPasswordValido(nuevaPassword);
            final String hash = PasswordHasher.hashear(nuevaPassword);
            return BaseDAO.enTransaccion(conn -> {
                Usuario u = usuarioDAO.obtenerPorId(conn, idUsuario);
                if (u == null) return noEncontrado();
                u.setPasswordHash(hash);
                usuarioDAO.actualizar(conn, u);
                return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                    "Contraseña restablecida para " + u.getUsuario(), u);
            });
        } catch (IllegalArgumentException ex) {
            return invalido(ex.getMessage());
        } catch (Exception e) {
            return errorSistema("Error al restablecer la contraseña.");
        }
    }

    // ====================================================================
    //   Editar nombre de usuario
    // ====================================================================

    /**
     * Cambia el nombre de usuario. Requiere la contraseña actual del usuario
     * afectado para autorizar el cambio (igual que el TPS).
     */
    public static ResultadoUsuario editarNombre(String token, int idUsuario,
                                                String nuevoNombre, String passwordUsuario) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return noAutorizado();
        }
        try {
            Validator.exigirUsuarioValido(nuevoNombre);
            final String nombre = nuevoNombre.trim();
            return BaseDAO.enTransaccion(conn -> {
                Usuario u = usuarioDAO.obtenerPorId(conn, idUsuario);
                if (u == null) return noEncontrado();
                if (!PasswordHasher.verificar(passwordUsuario, u.getPasswordHash())) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                        "Contraseña del usuario incorrecta. Cambio rechazado.", null);
                }
                if (!nombre.equalsIgnoreCase(u.getUsuario()) && usuarioDAO.existeUsuario(conn, nombre)) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DUPLICADO,
                        "El nombre de usuario '" + nombre + "' ya está en uso.", null);
                }
                String anterior = u.getUsuario();
                u.setUsuario(nombre);
                usuarioDAO.actualizar(conn, u);
                return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                    "Nombre cambiado: " + anterior + " → " + nombre, u);
            });
        } catch (IllegalArgumentException ex) {
            return invalido(ex.getMessage());
        } catch (Exception e) {
            return errorSistema("Error al editar el usuario.");
        }
    }

    // ====================================================================
    //   Editar rol
    // ====================================================================

    /**
     * Cambia el rol de un usuario (CAJERO/ADMINISTRADOR/GERENTE). Requiere la
     * contraseña del usuario afectado. Protege: no cambiar el propio rol en sesión,
     * no degradar al último admin activo.
     */
    public static ResultadoUsuario editarRol(String token, int idUsuario,
                                             String nuevoRol, String passwordUsuario) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return noAutorizado();
        }
        try {
            Usuario sesion = GestorSesion.getUsuario(token);
            if (sesion != null && sesion.getId() == idUsuario) {
                return invalido("No puede cambiar su propio rol mientras está en sesión.");
            }
            final String rolNorm = nuevoRol == null ? "" : nuevoRol.toUpperCase().trim();
            return BaseDAO.enTransaccion(conn -> {
                Usuario u = usuarioDAO.obtenerPorId(conn, idUsuario);
                if (u == null) return noEncontrado();
                if (!PasswordHasher.verificar(passwordUsuario, u.getPasswordHash())) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                        "Contraseña del usuario incorrecta. Cambio rechazado.", null);
                }
                // Degradar al último admin activo dejaría el sistema sin administración.
                boolean dejaDeSerAdmin = u.esAdministrador() && !Usuario.ROL_ADMINISTRADOR.equals(rolNorm);
                if (dejaDeSerAdmin && usuarioDAO.contarAdminsActivos(conn, idUsuario) == 0) {
                    return invalido("No se puede degradar al último administrador activo.");
                }
                String anterior = u.getRol();
                u.setRol(rolNorm); // valida CAJERO/ADMINISTRADOR/GERENTE
                usuarioDAO.actualizar(conn, u);
                return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                    "Rol de " + u.getUsuario() + " cambiado: " + anterior + " → " + u.getRol(), u);
            });
        } catch (IllegalArgumentException ex) {
            return invalido(ex.getMessage());
        } catch (Exception e) {
            return errorSistema("Error al editar el usuario.");
        }
    }

    // ---------- fábricas de resultados comunes ----------
    private static ResultadoUsuario noAutorizado() {
        return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
            "Operación no autorizada. Se requiere rol administrador.", null);
    }
    private static ResultadoUsuario noEncontrado() {
        return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO, "Usuario no encontrado.", null);
    }
    private static ResultadoUsuario invalido(String msg) {
        return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, msg, null);
    }
    private static ResultadoUsuario errorSistema(String msg) {
        return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA, msg, null);
    }
}

package galax.controller;

import galax.model.dao.UsuarioDAO;
import galax.model.entities.Usuario;
import galax.util.PasswordHasher;
import galax.util.TokenManager;
import galax.util.Validator;

import java.util.ArrayList;
import java.util.List;

/**
 * UsuarioController - Gestión de cajeros y administradores (HU-GALAX-15).
 *
 * Operaciones disponibles:
 *   - Crear nuevo cajero / administrador
 *   - Activar / desactivar cuenta
 *   - Restablecer contraseña
 *
 * Reglas de seguridad:
 *   - Solo administradores pueden ejecutar estas operaciones
 *   - Nombres de usuario únicos (HU-15 esc.2)
 *   - No se puede desactivar al último administrador activo
 *     (regla de protección operativa, no exigida explícitamente pero
 *     necesaria para evitar quedar fuera del sistema)
 *
 * Cubre los 3 escenarios de HU-15.
 */
public class UsuarioController {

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
    //   Listar usuarios
    // ====================================================================

    /**
     * Lista todos los usuarios del sistema (solo accesible para admin).
     */
    public static List<Usuario> listar(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ArrayList<>();
        }
        return UsuarioDAO.listarTodos();
    }

    // ====================================================================
    //   HU-15 esc.1 - Crear nuevo usuario
    // ====================================================================

    /**
     * Crea un nuevo usuario en el sistema.
     *
     * Validaciones aplicadas:
     *   - Usuario válido y único (HU-15 esc.2)
     *   - Contraseña con mínimo 4 caracteres
     *   - Rol válido (CAJERO o ADMINISTRADOR)
     */
    public static ResultadoUsuario crear(String token, String nombreUsuario, String passwordPlano, String rol) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }

        try {
            Validator.exigirUsuarioValido(nombreUsuario);
            Validator.exigirPasswordValido(passwordPlano);

            // HU-15 esc.2: nombre de usuario único
            if (UsuarioDAO.buscarPorUsuario(nombreUsuario) != null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.DUPLICADO,
                    "El nombre de usuario ya está en uso. Elija uno diferente.", null);
            }

            Usuario admin = TokenManager.getUsuario(token);
            Usuario nuevo = new Usuario();
            nuevo.setUsuario(nombreUsuario);
            nuevo.setPasswordHash(PasswordHasher.hashear(passwordPlano));
            nuevo.setRol(rol);
            nuevo.setEstado(Usuario.ESTADO_ACTIVO);
            nuevo.setAdminCreadorId(admin.getId());

            if (!UsuarioDAO.crear(nuevo)) {
                // HU-15 esc.3
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al crear el usuario. Intente nuevamente.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Usuario '" + nombreUsuario + "' creado correctamente.", nuevo);

        } catch (IllegalStateException ex) {
            // Lanzada por UsuarioDAO.crear cuando hay duplicado
            return new ResultadoUsuario(ResultadoUsuario.Estado.DUPLICADO, ex.getMessage(), null);
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[UsuarioController] Error al crear usuario: " + e.getMessage());
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al crear el usuario. Intente nuevamente.", null);
        }
    }

    // ====================================================================
    //   Activar / Desactivar usuario
    // ====================================================================

    /**
     * Cambia el estado de un usuario (ACTIVO ↔ INACTIVO).
     *
     * Protección: no se permite desactivar al último administrador activo
     * para evitar quedar sin acceso al sistema.
     */
    public static ResultadoUsuario cambiarEstado(String token, int idUsuario, String nuevoEstado) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Usuario u = UsuarioDAO.buscarPorId(idUsuario);
            if (u == null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO,
                    "Usuario no encontrado.", null);
            }

            // Protección: si desactivamos al último admin activo, bloqueamos
            if (Usuario.ESTADO_INACTIVO.equalsIgnoreCase(nuevoEstado) && u.esAdministrador()) {
                long adminsActivos = UsuarioDAO.listarTodos().stream()
                    .filter(usr -> usr.esAdministrador() && usr.estaActivo() && usr.getId() != idUsuario)
                    .count();
                if (adminsActivos == 0) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                        "No se puede desactivar al último administrador activo del sistema.", null);
                }
            }

            // Protección: no permitir auto-desactivación
            Usuario sesionActual = TokenManager.getUsuario(token);
            if (sesionActual.getId() == idUsuario
                    && Usuario.ESTADO_INACTIVO.equalsIgnoreCase(nuevoEstado)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                    "No puede desactivar su propia cuenta mientras está en sesión.", null);
            }

            u.setEstado(nuevoEstado);
            if (!UsuarioDAO.actualizar(u)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al actualizar el usuario.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Usuario " + u.getUsuario() + " >> " + u.getEstado(), u);
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al cambiar el estado.", null);
        }
    }

    // ====================================================================
    //   Restablecer contraseña
    // ====================================================================

    /**
     * Restablece la contraseña de un usuario (acción administrativa).
     * El usuario afectado deberá usar la nueva contraseña en su próximo login.
     */
    public static ResultadoUsuario restablecerPassword(String token, int idUsuario, String nuevaPassword) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Validator.exigirPasswordValido(nuevaPassword);
            Usuario u = UsuarioDAO.buscarPorId(idUsuario);
            if (u == null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO,
                    "Usuario no encontrado.", null);
            }
            u.setPasswordHash(PasswordHasher.hashear(nuevaPassword));
            if (!UsuarioDAO.actualizar(u)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al actualizar la contraseña.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Contraseña restablecida para " + u.getUsuario(), u);
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al restablecer la contraseña.", null);
        }
    }

    // ====================================================================
    //   Editar nombre de usuario
    // ====================================================================

    /**
     * Cambia el nombre de usuario de una cuenta existente.
     * Requiere la contraseña actual del usuario afectado para autorizar el cambio.
     */
    public static ResultadoUsuario editarNombreUsuario(String token, int idUsuario,
                                                       String nuevoNombre, String passwordUsuario) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Usuario u = UsuarioDAO.buscarPorId(idUsuario);
            if (u == null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO,
                    "Usuario no encontrado.", null);
            }
            // Verificar contraseña del usuario afectado
            if (!PasswordHasher.hashear(passwordUsuario).equals(u.getPasswordHash())) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                    "Contraseña del usuario incorrecta. Cambio rechazado.", null);
            }
            Validator.exigirUsuarioValido(nuevoNombre);
            // Verificar unicidad solo si el nombre realmente cambia
            if (!nuevoNombre.equalsIgnoreCase(u.getUsuario())) {
                if (UsuarioDAO.buscarPorUsuario(nuevoNombre) != null) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DUPLICADO,
                        "El nombre de usuario '" + nuevoNombre + "' ya está en uso.", null);
                }
            }
            String anterior = u.getUsuario();
            u.setUsuario(nuevoNombre);
            if (!UsuarioDAO.actualizar(u)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al guardar el cambio.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Nombre cambiado: " + anterior + " → " + nuevoNombre, u);
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al editar el usuario.", null);
        }
    }

    // ====================================================================
    //   Editar rol de usuario
    // ====================================================================

    /**
     * Cambia el rol de una cuenta existente (CAJERO ↔ ADMINISTRADOR).
     * Requiere la contraseña actual del usuario afectado para autorizar el cambio.
     */
    public static ResultadoUsuario editarRolUsuario(String token, int idUsuario,
                                                    String nuevoRol, String passwordUsuario) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Usuario u = UsuarioDAO.buscarPorId(idUsuario);
            if (u == null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO,
                    "Usuario no encontrado.", null);
            }
            // Verificar contraseña del usuario afectado
            if (!PasswordHasher.hashear(passwordUsuario).equals(u.getPasswordHash())) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                    "Contraseña del usuario incorrecta. Cambio rechazado.", null);
            }
            if (!Usuario.ROL_CAJERO.equals(nuevoRol) && !Usuario.ROL_ADMINISTRADOR.equals(nuevoRol)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                    "Rol inválido.", null);
            }
            // No cambiar propio rol estando en sesión
            if (TokenManager.getUsuario(token).getId() == idUsuario) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                    "No puede cambiar su propio rol mientras está en sesión.", null);
            }
            // No degradar al último admin activo
            if (u.esAdministrador() && Usuario.ROL_CAJERO.equals(nuevoRol)) {
                long otrosAdmins = UsuarioDAO.listarTodos().stream()
                    .filter(usr -> usr.esAdministrador() && usr.estaActivo() && usr.getId() != idUsuario)
                    .count();
                if (otrosAdmins == 0) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                        "No se puede degradar al último administrador activo.", null);
                }
            }
            String anterior = u.getRol();
            u.setRol(nuevoRol);
            if (!UsuarioDAO.actualizar(u)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al guardar el cambio.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Rol de " + u.getUsuario() + " cambiado: " + anterior + " → " + nuevoRol, u);
        } catch (IllegalArgumentException ex) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al editar el usuario.", null);
        }
    }

    // ====================================================================
    //   Eliminar usuario (HU-15 ampliación)
    // ====================================================================

    /**
     * Elimina permanentemente un usuario del sistema. Protecciones:
     *   - No se permite eliminar la cuenta del admin que está en sesión
     *     (evita que el usuario "se quede fuera del sistema").
     *   - No se permite eliminar al último administrador activo
     *     (mantiene siempre al menos un admin operativo).
     *
     * Atención: si se elimina un usuario que tiene ventas, las ventas
     * mantienen su idCajero; al consultar el historial aparecerá un
     * mensaje "(cajero eliminado)" en lugar del nombre. Esto preserva
     * la integridad histórica sin bloquear la operación.
     */
    public static ResultadoUsuario eliminar(String token, int idUsuario) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Usuario u = UsuarioDAO.buscarPorId(idUsuario);
            if (u == null) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.NO_ENCONTRADO,
                    "Usuario no encontrado.", null);
            }
            // No permitir auto-eliminación
            Usuario sesionActual = TokenManager.getUsuario(token);
            if (sesionActual.getId() == idUsuario) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                    "No puede eliminar su propia cuenta mientras está en sesión.", null);
            }
            // No permitir eliminar al último admin activo
            if (u.esAdministrador()) {
                long otrosAdminsActivos = UsuarioDAO.listarTodos().stream()
                    .filter(usr -> usr.esAdministrador() && usr.estaActivo() && usr.getId() != idUsuario)
                    .count();
                if (otrosAdminsActivos == 0) {
                    return new ResultadoUsuario(ResultadoUsuario.Estado.DATO_INVALIDO,
                        "No se puede eliminar al último administrador activo del sistema.", null);
                }
            }
            if (!UsuarioDAO.eliminar(idUsuario)) {
                return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                    "Error al eliminar el usuario. Intente nuevamente.", null);
            }
            return new ResultadoUsuario(ResultadoUsuario.Estado.EXITO,
                "Usuario " + u.getUsuario() + " eliminado correctamente.", u);
        } catch (Exception e) {
            return new ResultadoUsuario(ResultadoUsuario.Estado.ERROR_SISTEMA,
                "Error al eliminar el usuario.", null);
        }
    }
}

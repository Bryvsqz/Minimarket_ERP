package galax.erp.controlador;

import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.UsuarioDAO;
import galax.erp.seguridad.GestorSesion;
import galax.util.PasswordHasher;
import galax.util.Validator;

/**
 * AuthController (ERP) — autenticación contra la base de datos PostgreSQL.
 *
 * Porta la lógica probada del AuthController del TPS (mismos 3 escenarios de la
 * HU de login) pero cambiando el origen de los datos: ya no lee usuarios.txt sino
 * la tabla 'usuario' vía {@link UsuarioDAO} dentro de una transacción de solo
 * lectura. El hashing ({@link PasswordHasher}) y las validaciones de formato
 * ({@link Validator}) se reutilizan tal cual (utilidades transversales).
 *
 * El sistema admite ahora 3 roles (CAJERO, ADMINISTRADOR, GERENTE); la ruta a la
 * que va cada rol tras el login la decide la vista, no este controlador.
 */
public class AuthController {

    private static final UsuarioDAO usuarioDAO = new UsuarioDAO();

    /** Resultado encapsulado del intento de login (lo interpreta la vista). */
    public static class ResultadoLogin {
        public enum Estado {
            EXITO,                  // credenciales correctas
            CREDENCIALES_INVALIDAS, // usuario/contraseña incorrectos
            USUARIO_INACTIVO,       // cuenta desactivada
            ERROR_SISTEMA           // fallo inesperado (p. ej. BD caída)
        }

        private final Estado estado;
        private final String mensaje;
        private final String token;
        private final Usuario usuario;

        private ResultadoLogin(Estado estado, String mensaje, String token, Usuario usuario) {
            this.estado = estado;
            this.mensaje = mensaje;
            this.token = token;
            this.usuario = usuario;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public String getToken() { return token; }
        public Usuario getUsuario() { return usuario; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /**
     * Intenta autenticar al usuario con las credenciales dadas.
     *
     * Flujo: valida formato → busca el usuario en la BD → verifica el hash →
     * confirma que la cuenta esté activa → genera token de sesión. Cualquier
     * excepción inesperada se reporta como ERROR_SISTEMA sin dejar estado a medias.
     */
    public static ResultadoLogin iniciarSesion(String usuario, String passwordPlano) {
        try {
            // Defensa de formato: no revelar si el usuario existe o no.
            if (!Validator.noVacio(usuario) || !Validator.noVacio(passwordPlano)) {
                return credencialesInvalidas();
            }

            // Lectura del usuario dentro de una transacción (consistencia + cierre seguro).
            Usuario u = BaseDAO.enTransaccion(conn -> usuarioDAO.obtenerPorUsuario(conn, usuario.trim()));

            if (u == null || !PasswordHasher.verificar(passwordPlano, u.getPasswordHash())) {
                registrarIntentoFallido(usuario);
                return credencialesInvalidas();
            }

            if (!u.estaActivo()) {
                return new ResultadoLogin(ResultadoLogin.Estado.USUARIO_INACTIVO,
                    "Su cuenta está inactiva. Contacte al administrador.", null, null);
            }

            String token = GestorSesion.generarToken(u);
            return new ResultadoLogin(ResultadoLogin.Estado.EXITO,
                "Bienvenido " + u.getUsuario(), token, u);

        } catch (Exception e) {
            // No se persistió nada: el sistema queda consistente.
            System.err.println("[AuthController ERP] Error de sistema al autenticar: " + e.getMessage());
            return new ResultadoLogin(ResultadoLogin.Estado.ERROR_SISTEMA,
                "Error del sistema. No se pudo iniciar sesión. Verifique la conexión "
                + "con la base de datos y contacte al administrador.", null, null);
        }
    }

    /** Cierra la sesión activa (logout). */
    public static boolean cerrarSesion(String token) {
        return GestorSesion.cerrarSesion(token);
    }

    // ---------- helpers privados ----------

    private static ResultadoLogin credencialesInvalidas() {
        return new ResultadoLogin(ResultadoLogin.Estado.CREDENCIALES_INVALIDAS,
            "Usuario o contraseña incorrectos", null, null);
    }

    /** Traza de auditoría mínima de intentos fallidos (a consola, como en el TPS). */
    private static void registrarIntentoFallido(String usuario) {
        System.err.println("[AuditAuth] Intento fallido para usuario: " + usuario
            + " a las " + java.time.LocalDateTime.now());
    }
}

package galax.controller;

import galax.model.dao.UsuarioDAO;
import galax.model.entities.Usuario;
import galax.util.PasswordHasher;
import galax.util.TokenManager;
import galax.util.Validator;

/**
 * AuthController - Controla el proceso de autenticación al sistema TPS Galax.
 *
 * Cubre completamente HU-GALAX-01 con sus 3 escenarios:
 *   Escenario 1 (Positivo)  : credenciales correctas -> genera token
 *   Escenario 2 (Negativo)  : credenciales incorrectas -> rechaza acceso
 *   Escenario 3 (Fallo)     : error de sistema durante verificación -> bloquea sin estado inconsistente
 *
 * Retorna un objeto ResultadoLogin que la vista interpreta para mostrar
 * mensajes claros (no técnicos) al usuario.
 */
public class AuthController {

    /**
     * Resultado encapsulado del intento de login.
     * Mantiene tanto el éxito como el detalle del fallo para la vista.
     */
    public static class ResultadoLogin {
        public enum Estado {
            EXITO,                  // HU-01 esc. 1
            CREDENCIALES_INVALIDAS, // HU-01 esc. 2
            USUARIO_INACTIVO,       // refuerzo de seguridad
            ERROR_SISTEMA           // HU-01 esc. 3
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
     * Flujo:
     *   1. Valida formato básico de las entradas
     *   2. Busca el usuario en el catálogo
     *   3. Verifica el hash de contraseña
     *   4. Confirma que la cuenta esté activa
     *   5. Genera un token único y registra la sesión
     *
     * Todas las excepciones inesperadas se capturan y se reportan como
     * ERROR_SISTEMA (HU-01 esc. 3) sin dejar el sistema en estado
     * inconsistente.
     *
     * @param usuario     nombre de usuario ingresado
     * @param passwordPlano contraseña ingresada en texto plano
     * @return ResultadoLogin con el desenlace
     */
    public static ResultadoLogin iniciarSesion(String usuario, String passwordPlano) {
        try {
            // ----- Validación previa de formato (defensa adicional) -----
            if (!Validator.noVacio(usuario) || !Validator.noVacio(passwordPlano)) {
                return new ResultadoLogin(
                    ResultadoLogin.Estado.CREDENCIALES_INVALIDAS,
                    "Usuario o contraseña incorrectos",
                    null, null
                );
            }

            // ----- Búsqueda y verificación de credenciales -----
            Usuario u = UsuarioDAO.buscarPorUsuario(usuario);
            if (u == null) {
                // HU-01 esc.2: mostramos el mismo mensaje genérico aunque el
                // usuario no exista, para no revelar qué usuarios están registrados
                registrarIntentoFallido(usuario);
                return new ResultadoLogin(
                    ResultadoLogin.Estado.CREDENCIALES_INVALIDAS,
                    "Usuario o contraseña incorrectos",
                    null, null
                );
            }

            if (!PasswordHasher.verificar(passwordPlano, u.getPasswordHash())) {
                registrarIntentoFallido(usuario);
                return new ResultadoLogin(
                    ResultadoLogin.Estado.CREDENCIALES_INVALIDAS,
                    "Usuario o contraseña incorrectos",
                    null, null
                );
            }

            // ----- Verificación de estado activo (refuerzo de seguridad) -----
            if (!u.estaActivo()) {
                return new ResultadoLogin(
                    ResultadoLogin.Estado.USUARIO_INACTIVO,
                    "Su cuenta está inactiva. Contacte al administrador.",
                    null, null
                );
            }

            // ----- HU-01 esc.1: generar token y registrar sesión -----
            String token = TokenManager.generarToken(u);
            return new ResultadoLogin(
                ResultadoLogin.Estado.EXITO,
                "Bienvenido " + u.getUsuario(),
                token, u
            );

        } catch (Exception e) {
            // HU-01 esc.3: error inesperado durante la verificación
            // No dejamos el sistema en estado inconsistente: nada se persistió.
            System.err.println("[AuthController] Error de sistema al autenticar: " + e.getMessage());
            return new ResultadoLogin(
                ResultadoLogin.Estado.ERROR_SISTEMA,
                "Error del sistema. No se pudo iniciar sesión. Contacte al administrador.",
                null, null
            );
        }
    }

    /**
     * Registra un intento fallido en la consola. En una versión productiva
     * esto iría a un archivo de auditoría (intentos_fallidos.txt) para
     * detectar ataques de fuerza bruta.
     */
    private static void registrarIntentoFallido(String usuario) {
        System.err.println("[AuditAuth] Intento fallido para usuario: " + usuario
                + " a las " + java.time.LocalDateTime.now());
    }

    /**
     * Cierra la sesión activa (HU-09).
     * Si el usuario tiene una venta en curso, la vista debe validarlo antes.
     */
    public static boolean cerrarSesion(String token) {
        return TokenManager.cerrarSesion(token);
    }
}

package galax.erp.seguridad;

import galax.erp.dominio.Usuario;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * GestorSesion — gestor de tokens de sesión del ERP.
 *
 * Es el equivalente al TokenManager del TPS, pero tipado al usuario canónico del
 * ERP ({@link galax.erp.dominio.Usuario}, que admite el rol GERENTE). Se separa a
 * propósito durante la transición (Camino A): el TokenManager del TPS sigue vivo
 * para el flujo del cajero sobre archivos y se jubilará cuando M1 reconecte el POS.
 *
 * Cada token:
 *   - es un UUID v4 (unicidad práctica garantizada),
 *   - vive en memoria mientras dura la sesión,
 *   - expira tras {@link #MINUTOS_INACTIVIDAD} minutos de inactividad,
 *   - cada validación exitosa refresca el timestamp de actividad.
 *
 * Cumple el requisito de seguridad del ERP: las operaciones críticas validan token
 * (y rol) antes de ejecutarse.
 */
public class GestorSesion {

    /** Tiempo máximo de inactividad antes de cerrar sesión automáticamente. */
    public static final int MINUTOS_INACTIVIDAD = 10;

    /** Mapa de tokens activos en memoria: token -> sesión. */
    private static final Map<String, SesionActiva> sesionesActivas = new HashMap<>();

    /** Sesión activa: usuario autenticado + marcas de tiempo. */
    public static class SesionActiva {
        private final String token;
        private final Usuario usuario;
        private final LocalDateTime inicioSesion;
        private LocalDateTime ultimaActividad;

        public SesionActiva(String token, Usuario usuario) {
            this.token = token;
            this.usuario = usuario;
            this.inicioSesion = LocalDateTime.now();
            this.ultimaActividad = LocalDateTime.now();
        }

        public String getToken() { return token; }
        public Usuario getUsuario() { return usuario; }
        public LocalDateTime getInicioSesion() { return inicioSesion; }
        public LocalDateTime getUltimaActividad() { return ultimaActividad; }

        /** Refresca el timestamp de última actividad. */
        public void refrescar() { this.ultimaActividad = LocalDateTime.now(); }

        /** True si la sesión expiró por inactividad. */
        public boolean haExpirado() {
            long minutos = ChronoUnit.MINUTES.between(ultimaActividad, LocalDateTime.now());
            return minutos >= MINUTOS_INACTIVIDAD;
        }
    }

    /** Genera un token único e inicia sesión para el usuario autenticado. */
    public static String generarToken(Usuario usuario) {
        String token = UUID.randomUUID().toString();
        sesionesActivas.put(token, new SesionActiva(token, usuario));
        return token;
    }

    /**
     * Valida un token: existe, sesión viva y no expirada. Si expiró, se elimina del
     * mapa para forzar un nuevo login. Cada validación exitosa refresca la actividad.
     */
    public static boolean esValido(String token) {
        if (token == null || token.isEmpty()) return false;
        SesionActiva sesion = sesionesActivas.get(token);
        if (sesion == null) return false;
        if (sesion.haExpirado()) {
            sesionesActivas.remove(token);
            return false;
        }
        sesion.refrescar();
        return true;
    }

    /** True si el token es válido Y el usuario tiene el rol indicado. */
    public static boolean tieneRol(String token, String rol) {
        if (!esValido(token)) return false;
        return sesionesActivas.get(token).getUsuario().getRol().equalsIgnoreCase(rol);
    }

    /** Usuario asociado al token (o null si el token no es válido). */
    public static Usuario getUsuario(String token) {
        if (!esValido(token)) return null;
        return sesionesActivas.get(token).getUsuario();
    }

    /** true si el token es de un ADMINISTRADOR o de un GERENTE (superconjunto de capacidades). */
    public static boolean tieneCapacidadAdmin(String token) {
        Usuario u = getUsuario(token);
        return u != null && u.tieneCapacidadAdmin();
    }

    /** Sesión completa asociada al token (o null si no es válido). */
    public static SesionActiva getSesion(String token) {
        if (!esValido(token)) return null;
        return sesionesActivas.get(token);
    }

    /** Cierra una sesión explícitamente (logout). True si existía. */
    public static boolean cerrarSesion(String token) {
        return sesionesActivas.remove(token) != null;
    }

    /** Cantidad de sesiones activas en este momento. */
    public static int sesionesActivasCount() {
        return sesionesActivas.size();
    }
}

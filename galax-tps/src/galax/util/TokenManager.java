package galax.util;

import galax.model.entities.Usuario;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * TokenManager - Gestiona los tokens de sesión generados al iniciar sesión.
 *
 * Cumple con el requisito de seguridad:
 *   "Cada sesión exitosa debe generar un token único que debe ser
 *   validado por los controladores antes de permitir cualquier
 *   operación crítica."
 *
 * Cada token está asociado a:
 *   - el usuario que lo generó (para auditoría)
 *   - una fecha de creación
 *   - un tiempo de expiración (10 minutos de inactividad - HU-09 escenario 3)
 *   - un estado (activo / cerrado)
 *
 * Los tokens viven en memoria durante la sesión y se persisten en
 * sesiones.txt para trazabilidad y auditoría posterior.
 */
public class TokenManager {

    /** Tiempo máximo de inactividad antes de cerrar sesión automáticamente. */
    public static final int MINUTOS_INACTIVIDAD = 10;

    /** Mapa de tokens activos en memoria: token -> sesión. */
    private static final Map<String, SesionActiva> sesionesActivas = new HashMap<>();

    /**
     * Clase interna que representa una sesión activa.
     * Mantiene el usuario, el token, la hora de inicio y la última actividad.
     */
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

        /** Refresca el timestamp de última actividad (cada operación lo llama). */
        public void refrescar() {
            this.ultimaActividad = LocalDateTime.now();
        }

        /** Verifica si la sesión ha expirado por inactividad. */
        public boolean haExpirado() {
            long minutos = ChronoUnit.MINUTES.between(ultimaActividad, LocalDateTime.now());
            return minutos >= MINUTOS_INACTIVIDAD;
        }
    }

    /**
     * Genera un nuevo token único e inicia sesión para el usuario dado.
     * Usa UUID v4 que garantiza unicidad práctica (probabilidad de colisión
     * matemáticamente despreciable).
     *
     * @param usuario usuario autenticado correctamente
     * @return token único asociado a la sesión
     */
    public static String generarToken(Usuario usuario) {
        String token = UUID.randomUUID().toString();
        SesionActiva sesion = new SesionActiva(token, usuario);
        sesionesActivas.put(token, sesion);
        return token;
    }

    /**
     * Valida un token: verifica que exista, que pertenezca a una sesión
     * activa y que no haya expirado por inactividad.
     *
     * Si la sesión expiró, se elimina automáticamente del mapa para
     * forzar un nuevo login (HU-09 escenario 3).
     *
     * @param token token a validar
     * @return true si es válido y la sesión sigue viva
     */
    public static boolean esValido(String token) {
        if (token == null || token.isEmpty()) return false;
        SesionActiva sesion = sesionesActivas.get(token);
        if (sesion == null) return false;
        if (sesion.haExpirado()) {
            sesionesActivas.remove(token);
            return false;
        }
        // Cada validación exitosa refresca la actividad
        sesion.refrescar();
        return true;
    }

    /**
     * Verifica si el token corresponde a un usuario con rol específico.
     * Se usa en operaciones que requieren un rol concreto, por ejemplo
     * el cierre de caja solo puede hacerlo un Administrador (HU-14).
     *
     * @param token  token de sesión
     * @param rol    rol requerido ("CAJERO" o "ADMINISTRADOR")
     * @return true si el token es válido Y el usuario tiene ese rol
     */
    public static boolean tieneRol(String token, String rol) {
        if (!esValido(token)) return false;
        SesionActiva sesion = sesionesActivas.get(token);
        return sesion.getUsuario().getRol().equalsIgnoreCase(rol);
    }

    /**
     * Obtiene el usuario asociado a un token (si es válido).
     * Útil para registrar quién realizó una operación en la auditoría.
     *
     * @param token token de sesión
     * @return Usuario o null si el token no es válido
     */
    public static Usuario getUsuario(String token) {
        if (!esValido(token)) return null;
        return sesionesActivas.get(token).getUsuario();
    }

    /**
     * Obtiene la sesión activa completa asociada a un token.
     * Permite consultar metadatos como hora de inicio para los reportes.
     */
    public static SesionActiva getSesion(String token) {
        if (!esValido(token)) return null;
        return sesionesActivas.get(token);
    }

    /**
     * Cierra una sesión de forma explícita (logout manual del cajero).
     *
     * @param token token a invalidar
     * @return true si la sesión existía y fue cerrada
     */
    public static boolean cerrarSesion(String token) {
        return sesionesActivas.remove(token) != null;
    }

    /**
     * Cantidad de sesiones activas en este momento.
     * Útil para reportes administrativos.
     */
    public static int sesionesActivasCount() {
        return sesionesActivas.size();
    }
}

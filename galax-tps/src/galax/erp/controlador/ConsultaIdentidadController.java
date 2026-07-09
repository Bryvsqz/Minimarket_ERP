package galax.erp.controlador;

import galax.erp.integracion.IntegracionException;
import galax.erp.integracion.ServicioIdentidad;
import galax.erp.integracion.ServicioIdentidad.Config;
import galax.erp.integracion.ServicioIdentidad.Empresa;
import galax.erp.integracion.ServicioIdentidad.Persona;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.seguridad.GestorSesion;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * ConsultaIdentidadController — orquesta el autocompletado por DNI (RENIEC) y RUC
 * (SUNAT). Lee la configuración del proveedor (URLs + token) de la tabla
 * 'parametro' y delega el HTTP en {@link ServicioIdentidad}. La lectura de config
 * ocurre en una transacción corta; la llamada de red va FUERA de la transacción
 * para no retener la conexión a la BD mientras se espera al servicio externo.
 *
 * Si no hay token configurado o el servicio falla, devuelve un {@link Resultado}
 * con ok=false y un mensaje; la vista entonces deja el ingreso manual (el sistema
 * nunca se bloquea por depender de una API).
 */
public class ConsultaIdentidadController {

    private static final ParametroDAO paramDAO = new ParametroDAO();

    // Proveedor por defecto (apisperu.dev). Se puede cambiar en 'parametro' sin tocar código.
    private static final String DEF_DNI_URL = "https://dniruc.apisperu.com/api/v1/dni/";
    private static final String DEF_RUC_URL = "https://dniruc.apisperu.com/api/v1/ruc/";

    /** Resultado uniforme de una consulta (DNI o RUC). */
    public static final class Resultado {
        public final boolean ok;
        public final String mensaje;
        public final String nombres, apellidos, nombreCompleto;   // DNI
        public final String razonSocial, estado, condicion;       // RUC

        private Resultado(boolean ok, String mensaje, String nombres, String apellidos,
                          String nombreCompleto, String razonSocial, String estado, String condicion) {
            this.ok = ok; this.mensaje = mensaje;
            this.nombres = nombres; this.apellidos = apellidos; this.nombreCompleto = nombreCompleto;
            this.razonSocial = razonSocial; this.estado = estado; this.condicion = condicion;
        }
        static Resultado error(String m) { return new Resultado(false, m, "", "", "", "", "", ""); }
        static Resultado deDni(Persona p) {
            return new Resultado(true, "OK", p.nombres, p.apellidos, p.nombreCompleto, "", "", "");
        }
        static Resultado deRuc(Empresa e) {
            return new Resultado(true, "OK", "", "", "", e.razonSocial, e.estado, e.condicion);
        }
    }

    public static Resultado consultarDni(String token, String dni) {
        if (!GestorSesion.esValido(token)) return Resultado.error("Sesión no válida.");
        if (dni == null || !dni.trim().matches("\\d{8}"))
            return Resultado.error("El DNI debe tener 8 dígitos.");
        Config cfg = leerConfig();
        if (!cfg.configurado())
            return Resultado.error("La consulta RENIEC no está configurada (falta el token en 'parametro').");
        try {
            return Resultado.deDni(ServicioIdentidad.consultarDni(cfg, dni.trim()));
        } catch (IntegracionException e) {
            return Resultado.error(e.getMessage());
        }
    }

    public static Resultado consultarRuc(String token, String ruc) {
        if (!GestorSesion.esValido(token)) return Resultado.error("Sesión no válida.");
        if (ruc == null || !ruc.trim().matches("\\d{11}"))
            return Resultado.error("El RUC debe tener 11 dígitos.");
        Config cfg = leerConfig();
        if (!cfg.configurado())
            return Resultado.error("La consulta SUNAT no está configurada (falta el token en 'parametro').");
        try {
            return Resultado.deRuc(ServicioIdentidad.consultarRuc(cfg, ruc.trim()));
        } catch (IntegracionException e) {
            return Resultado.error(e.getMessage());
        }
    }

    /** true si hay token de identidad configurado (para mostrar/ocultar el botón "Buscar"). */
    public static boolean disponible(String token) {
        return GestorSesion.esValido(token) && leerConfig().configurado();
    }

    private static Config leerConfig() {
        try {
            return BaseDAO.enTransaccion(conn -> new Config(
                valor(conn, "api_dni_url", DEF_DNI_URL),
                valor(conn, "api_ruc_url", DEF_RUC_URL),
                paramDAO.buscarValor(conn, "api_identidad_token")));
        } catch (Exception e) {
            return new Config(DEF_DNI_URL, DEF_RUC_URL, null);
        }
    }

    private static String valor(Connection conn, String clave, String porDefecto) throws SQLException {
        String v = paramDAO.buscarValor(conn, clave);
        return (v == null || v.isBlank()) ? porDefecto : v.trim();
    }
}

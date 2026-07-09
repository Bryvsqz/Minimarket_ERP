package galax.erp.integracion;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * ServicioIdentidad — consulta DNI (RENIEC) y RUC (SUNAT) contra una API pública
 * peruana agregadora (apisperu.dev, apis.net.pe, decolecta…). Solo hace HTTP +
 * parseo; la configuración (URLs base + token) la inyecta el controlador desde la
 * tabla 'parametro', así que esta capa no toca la BD.
 *
 * Es tolerante al proveedor: la URL puede traer los placeholders {doc} y {token}
 * (si no, se anexan como `…/documento?token=…`) y la respuesta se lee probando
 * varios nombres de campo. Ante cualquier problema lanza IntegracionException y el
 * llamador cae al ingreso manual (degradación elegante).
 */
public final class ServicioIdentidad {

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(6))
        .build();

    private ServicioIdentidad() { }

    /** URLs base + token del proveedor (se leen de 'parametro' en el controlador). */
    public static final class Config {
        public final String dniUrl, rucUrl, token;
        public Config(String dniUrl, String rucUrl, String token) {
            this.dniUrl = dniUrl; this.rucUrl = rucUrl; this.token = token;
        }
        public boolean configurado() { return token != null && !token.isBlank(); }
    }

    public static final class Persona {
        public final String nombres, apellidos, nombreCompleto;
        public Persona(String nombres, String apellidos, String nombreCompleto) {
            this.nombres = nombres; this.apellidos = apellidos; this.nombreCompleto = nombreCompleto;
        }
    }

    public static final class Empresa {
        public final String razonSocial, estado, condicion;
        public Empresa(String razonSocial, String estado, String condicion) {
            this.razonSocial = razonSocial; this.estado = estado; this.condicion = condicion;
        }
    }

    public static Persona consultarDni(Config cfg, String dni) throws IntegracionException {
        Object json = get(cfg.dniUrl, dni, cfg.token);
        String nombres = JsonMin.alias(json, "nombres", "nombre", "first_name");
        String apePat  = JsonMin.alias(json, "apellidoPaterno", "apellido_paterno", "ape_paterno");
        String apeMat  = JsonMin.alias(json, "apellidoMaterno", "apellido_materno", "ape_materno");
        String full    = JsonMin.alias(json, "nombreCompleto", "nombre_completo", "full_name");
        String apellidos = (apePat + " " + apeMat).trim();
        if (full.isBlank()) full = (nombres + " " + apellidos).trim();
        if (nombres.isBlank() && full.isBlank())
            throw new IntegracionException("La API no devolvió datos para el DNI " + dni + ".");
        return new Persona(nombres, apellidos, full);
    }

    public static Empresa consultarRuc(Config cfg, String ruc) throws IntegracionException {
        Object json = get(cfg.rucUrl, ruc, cfg.token);
        String razon = JsonMin.alias(json, "razonSocial", "razon_social", "nombre", "nombre_o_razon_social");
        String estado = JsonMin.alias(json, "estado");
        String cond   = JsonMin.alias(json, "condicion");
        if (razon.isBlank())
            throw new IntegracionException("La API no devolvió datos para el RUC " + ruc + ".");
        return new Empresa(razon, estado, cond);
    }

    /**
     * GET a la URL del proveedor. Soporta plantillas con {doc}/{token}; si no las
     * trae, anexa el documento al path y el token como query param — patrón de
     * apisperu. Además envía el token como cabecera Bearer, que usan otros como
     * apis.net.pe. Así una sola implementación cubre los proveedores más comunes.
     */
    private static Object get(String base, String doc, String token) throws IntegracionException {
        if (base == null || base.isBlank())
            throw new IntegracionException("URL del servicio no configurada.");
        String tk = token == null ? "" : token;
        try {
            String url;
            if (base.contains("{doc}")) url = base.replace("{doc}", enc(doc));
            else                        url = base + enc(doc);
            if (url.contains("{token}")) url = url.replace("{token}", enc(tk));
            else                         url = url + (url.contains("?") ? "&" : "?") + "token=" + enc(tk);

            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(9))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + tk)
                .GET().build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 401 || resp.statusCode() == 403)
                throw new IntegracionException("Token de la API rechazado (revisa la configuración).");
            if (resp.statusCode() / 100 != 2)
                throw new IntegracionException("El servicio respondió código " + resp.statusCode() + ".");
            Object json = JsonMin.parse(resp.body());
            // Algunas APIs envuelven el resultado en { success, data:{...} } o { data:{...} }.
            Object data = desenvolver(json);
            return data != null ? data : json;
        } catch (IntegracionException e) {
            throw e;
        } catch (Exception e) {
            throw new IntegracionException("No se pudo consultar el servicio: " + e.getMessage(), e);
        }
    }

    /** Si la respuesta envuelve el objeto útil en "data"/"result", lo devuelve. */
    @SuppressWarnings("unchecked")
    private static Object desenvolver(Object json) {
        if (json instanceof java.util.Map) {
            java.util.Map<String, Object> m = (java.util.Map<String, Object>) json;
            for (String k : new String[]{"data", "result", "results"}) {
                Object d = m.get(k);
                if (d instanceof java.util.Map) return d;
                if (d instanceof java.util.List && !((java.util.List<?>) d).isEmpty())
                    return ((java.util.List<?>) d).get(0);
            }
        }
        return null;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}

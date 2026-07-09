package galax.erp.integracion;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * ServicioFacturacion — emite un comprobante electrónico (boleta/factura) contra
 * la API de Nubefact. Solo hace HTTP + armado/lectura de JSON; la configuración
 * (URL de la cuenta + token) y el modo (REAL/SIMULACION) los decide el controlador.
 *
 * Nubefact recibe un JSON con la operación "generar_comprobante" y responde si la
 * SUNAT lo aceptó, con enlaces al PDF/XML y un hash. Ante error de red o token,
 * lanza IntegracionException; el controlador entonces marca el comprobante como
 * pendiente/rechazado sin abortar la venta (que ya está cobrada).
 */
public final class ServicioFacturacion {

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(6)).build();

    private ServicioFacturacion() { }

    public static final class Config {
        public final String url, token;
        public Config(String url, String token) { this.url = url; this.token = token; }
        public boolean configurado() {
            return url != null && !url.isBlank() && token != null && !token.isBlank();
        }
    }

    /** Línea del comprobante (montos ya calculados por el controlador). */
    public static final class Item {
        public final String descripcion, codigo, unidad;
        public final int cantidad;
        public final BigDecimal valorUnitario, precioUnitario, igv, total;
        public Item(String descripcion, String codigo, String unidad, int cantidad,
                    BigDecimal valorUnitario, BigDecimal precioUnitario, BigDecimal igv, BigDecimal total) {
            this.descripcion = descripcion; this.codigo = codigo; this.unidad = unidad;
            this.cantidad = cantidad; this.valorUnitario = valorUnitario;
            this.precioUnitario = precioUnitario; this.igv = igv; this.total = total;
        }
    }

    /** Documento a emitir. tipoComprobante: 1 factura, 2 boleta. */
    public static final class Comprobante {
        public int tipoComprobante = 2;
        public String serie;
        public int numero;
        public int clienteTipoDoc = 1;      // 1 DNI, 6 RUC, -1 sin documento
        public String clienteNumDoc = "-";
        public String clienteNombre = "CLIENTE VARIOS";
        public String fechaEmision;          // dd-MM-yyyy
        public BigDecimal porcentajeIgv;
        public BigDecimal totalGravada;
        public BigDecimal totalIgv;
        public BigDecimal total;
        public final List<Item> items = new ArrayList<>();
    }

    /** Respuesta normalizada del proveedor. */
    public static final class Respuesta {
        public final boolean aceptado;
        public final String hash, enlacePdf, enlaceXml, mensaje;
        public Respuesta(boolean aceptado, String hash, String enlacePdf, String enlaceXml, String mensaje) {
            this.aceptado = aceptado; this.hash = hash;
            this.enlacePdf = enlacePdf; this.enlaceXml = enlaceXml; this.mensaje = mensaje;
        }
    }

    /** Emite el comprobante contra Nubefact (modo REAL). */
    public static Respuesta emitir(Config cfg, Comprobante c) throws IntegracionException {
        if (!cfg.configurado())
            throw new IntegracionException("Facturación electrónica no configurada (URL/token de Nubefact).");
        String cuerpo = construirJson(c);
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(cfg.url))
                .timeout(Duration.ofSeconds(20))
                .header("Content-Type", "application/json")
                // Nubefact autentica con el token en la cabecera Authorization.
                .header("Authorization", cfg.token)
                .POST(HttpRequest.BodyPublishers.ofString(cuerpo, StandardCharsets.UTF_8))
                .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            Object json = JsonMin.parse(resp.body());
            String errores = JsonMin.alias(json, "errors", "error");
            if (resp.statusCode() / 100 != 2 || !errores.isBlank())
                throw new IntegracionException(errores.isBlank()
                    ? "Nubefact respondió código " + resp.statusCode() + "." : errores);

            boolean aceptado = "true".equalsIgnoreCase(JsonMin.alias(json, "aceptada_por_sunat", "aceptada"));
            String hash    = JsonMin.alias(json, "codigo_hash", "hash");
            String pdf     = JsonMin.alias(json, "enlace_del_pdf", "enlace_pdf", "enlace");
            String xml     = JsonMin.alias(json, "enlace_del_xml", "enlace_xml");
            String mensaje = JsonMin.alias(json, "sunat_description", "sunat_note", "descripcion");
            return new Respuesta(aceptado, hash, pdf, xml, mensaje);
        } catch (IntegracionException e) {
            throw e;
        } catch (Exception e) {
            throw new IntegracionException("No se pudo emitir en Nubefact: " + e.getMessage(), e);
        }
    }

    // ── Armado del JSON de Nubefact ──────────────────────────────────────────

    private static String construirJson(Comprobante c) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        campo(sb, "operacion", "generar_comprobante"); sb.append(',');
        num(sb, "tipo_de_comprobante", c.tipoComprobante); sb.append(',');
        campo(sb, "serie", c.serie); sb.append(',');
        num(sb, "numero", c.numero); sb.append(',');
        num(sb, "sunat_transaction", 1); sb.append(',');
        num(sb, "cliente_tipo_de_documento", c.clienteTipoDoc); sb.append(',');
        campo(sb, "cliente_numero_de_documento", c.clienteNumDoc); sb.append(',');
        campo(sb, "cliente_denominacion", c.clienteNombre); sb.append(',');
        campo(sb, "cliente_direccion", "-"); sb.append(',');
        campo(sb, "fecha_de_emision", c.fechaEmision); sb.append(',');
        num(sb, "moneda", 1); sb.append(',');
        dec(sb, "porcentaje_de_igv", c.porcentajeIgv); sb.append(',');
        dec(sb, "total_gravada", c.totalGravada); sb.append(',');
        dec(sb, "total_igv", c.totalIgv); sb.append(',');
        dec(sb, "total", c.total); sb.append(',');
        bool(sb, "enviar_automaticamente_a_la_sunat", true); sb.append(',');
        bool(sb, "enviar_automaticamente_al_cliente", false); sb.append(',');
        sb.append("\"items\":[");
        for (int i = 0; i < c.items.size(); i++) {
            Item it = c.items.get(i);
            if (i > 0) sb.append(',');
            sb.append('{');
            campo(sb, "unidad_de_medida", it.unidad); sb.append(',');
            campo(sb, "codigo", it.codigo); sb.append(',');
            campo(sb, "descripcion", it.descripcion); sb.append(',');
            num(sb, "cantidad", it.cantidad); sb.append(',');
            dec(sb, "valor_unitario", it.valorUnitario); sb.append(',');
            dec(sb, "precio_unitario", it.precioUnitario); sb.append(',');
            num(sb, "tipo_de_igv", 1); sb.append(',');
            dec(sb, "igv", it.igv); sb.append(',');
            dec(sb, "total", it.total); sb.append(',');
            bool(sb, "anticipo_regularizacion", false);
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static void campo(StringBuilder sb, String k, String v) {
        sb.append('"').append(k).append("\":\"").append(esc(v)).append('"');
    }
    private static void num(StringBuilder sb, String k, int v) {
        sb.append('"').append(k).append("\":").append(v);
    }
    private static void dec(StringBuilder sb, String k, BigDecimal v) {
        sb.append('"').append(k).append("\":").append(v == null ? "0" : v.toPlainString());
    }
    private static void bool(StringBuilder sb, String k, boolean v) {
        sb.append('"').append(k).append("\":").append(v);
    }

    private static String esc(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:   b.append(ch);
            }
        }
        return b.toString();
    }
}

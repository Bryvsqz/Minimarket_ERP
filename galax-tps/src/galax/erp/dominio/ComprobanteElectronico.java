package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ComprobanteElectronico (ERP) — espejo de la tabla 'comprobante_electronico':
 * la boleta/factura electrónica de una venta ante SUNAT (vía Nubefact). Uno por
 * venta. Los montos se derivan del total (IGV incluido en los precios del POS):
 * base = total / (1 + tasa), IGV = total − base.
 *
 * 'modo' distingue REAL (emitido por el proveedor, con hash/enlaces) de
 * SIMULACION (generado local para la demo). 'estado' refleja la respuesta del
 * proveedor (ACEPTADO/RECHAZADO) o SIMULADO.
 */
public class ComprobanteElectronico {

    public static final String TIPO_BOLETA  = "BOLETA";
    public static final String TIPO_FACTURA = "FACTURA";

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_ACEPTADO  = "ACEPTADO";
    public static final String ESTADO_RECHAZADO = "RECHAZADO";
    public static final String ESTADO_SIMULADO  = "SIMULADO";

    public static final String MODO_REAL       = "REAL";
    public static final String MODO_SIMULACION = "SIMULACION";

    private int id;
    private int idVenta;
    private String tipo = TIPO_BOLETA;
    private String serie;
    private int numero;
    private BigDecimal totalGravado;
    private BigDecimal totalIgv;
    private BigDecimal total;
    private String estado = ESTADO_PENDIENTE;
    private String modo = MODO_SIMULACION;
    private String hash;
    private String enlacePdf;
    private String enlaceXml;
    private String mensaje;
    private LocalDateTime fechaEmision;

    // ── Getters ───────────────────────────────────────────────────────────────
    public int getId() { return id; }
    public int getIdVenta() { return idVenta; }
    public String getTipo() { return tipo; }
    public String getSerie() { return serie; }
    public int getNumero() { return numero; }
    public BigDecimal getTotalGravado() { return totalGravado; }
    public BigDecimal getTotalIgv() { return totalIgv; }
    public BigDecimal getTotal() { return total; }
    public String getEstado() { return estado; }
    public String getModo() { return modo; }
    public String getHash() { return hash; }
    public String getEnlacePdf() { return enlacePdf; }
    public String getEnlaceXml() { return enlaceXml; }
    public String getMensaje() { return mensaje; }
    public LocalDateTime getFechaEmision() { return fechaEmision; }

    /** Número formateado tipo "B001-000045" (serie-correlativo a 6 dígitos). */
    public String getNumeroFormateado() {
        return serie + "-" + String.format("%06d", numero);
    }

    // ── Setters ─────────────────────────────────────────────────────────────
    public void setId(int id) { this.id = id; }
    public void setIdVenta(int idVenta) {
        if (idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }
    public void setTipo(String tipo) {
        if (!TIPO_BOLETA.equals(tipo) && !TIPO_FACTURA.equals(tipo))
            throw new IllegalArgumentException("Tipo de comprobante inválido: " + tipo);
        this.tipo = tipo;
    }
    public void setSerie(String serie) {
        if (serie == null || serie.isBlank()) throw new IllegalArgumentException("La serie es obligatoria.");
        this.serie = serie.trim().toUpperCase();
    }
    public void setNumero(int numero) {
        if (numero <= 0) throw new IllegalArgumentException("El número debe ser mayor a 0.");
        this.numero = numero;
    }
    public void setTotalGravado(BigDecimal v) { this.totalGravado = exigirNoNegativo(v, "gravado"); }
    public void setTotalIgv(BigDecimal v)     { this.totalIgv = exigirNoNegativo(v, "IGV"); }
    public void setTotal(BigDecimal v)        { this.total = exigirNoNegativo(v, "total"); }
    public void setEstado(String estado) {
        if (!ESTADO_PENDIENTE.equals(estado) && !ESTADO_ACEPTADO.equals(estado)
            && !ESTADO_RECHAZADO.equals(estado) && !ESTADO_SIMULADO.equals(estado))
            throw new IllegalArgumentException("Estado de comprobante inválido: " + estado);
        this.estado = estado;
    }
    public void setModo(String modo) {
        if (!MODO_REAL.equals(modo) && !MODO_SIMULACION.equals(modo))
            throw new IllegalArgumentException("Modo de comprobante inválido: " + modo);
        this.modo = modo;
    }
    public void setHash(String hash) { this.hash = hash; }
    public void setEnlacePdf(String enlacePdf) { this.enlacePdf = enlacePdf; }
    public void setEnlaceXml(String enlaceXml) { this.enlaceXml = enlaceXml; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public void setFechaEmision(LocalDateTime f) { this.fechaEmision = f; }

    private static BigDecimal exigirNoNegativo(BigDecimal v, String campo) {
        if (v == null || v.signum() < 0)
            throw new IllegalArgumentException("El " + campo + " no puede ser negativo.");
        return v;
    }
}

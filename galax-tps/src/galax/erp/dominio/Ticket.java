package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Ticket (ERP) — comprobante emitido por cada venta cobrada, espejo de la tabla
 * 'ticket' (relación 1:1 con venta). Correlativo con formato GLX-000001.
 * Montos en BigDecimal.
 */
public class Ticket {

    public static final String PREFIJO_CORRELATIVO = "GLX-";

    private int id;
    private String correlativo;
    private int idVenta;
    private LocalDateTime fechaHora;
    private BigDecimal totalCobrado;
    private BigDecimal montoPagado;
    private BigDecimal vuelto;
    private boolean impreso;

    public Ticket() {
        this.fechaHora = LocalDateTime.now();
        this.vuelto = BigDecimal.ZERO;
        this.impreso = false;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getCorrelativo() { return correlativo; }
    public int getIdVenta() { return idVenta; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public BigDecimal getTotalCobrado() { return totalCobrado; }
    public BigDecimal getMontoPagado() { return montoPagado; }
    public BigDecimal getVuelto() { return vuelto; }
    public boolean isImpreso() { return impreso; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setCorrelativo(String correlativo) {
        if (correlativo == null || correlativo.isBlank())
            throw new IllegalArgumentException("El correlativo no puede estar vacío.");
        this.correlativo = correlativo.trim();
    }
    public void setIdVenta(int idVenta) {
        if (idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
    public void setTotalCobrado(BigDecimal v) {
        if (v == null || v.signum() < 0) throw new IllegalArgumentException("El total cobrado no puede ser negativo.");
        this.totalCobrado = v;
    }
    public void setMontoPagado(BigDecimal v) {
        if (v == null || v.signum() < 0) throw new IllegalArgumentException("El monto pagado no puede ser negativo.");
        this.montoPagado = v;
    }
    public void setVuelto(BigDecimal v) {
        if (v == null || v.signum() < 0) throw new IllegalArgumentException("El vuelto no puede ser negativo.");
        this.vuelto = v;
    }
    public void setImpreso(boolean impreso) { this.impreso = impreso; }

    /** Genera un correlativo formateado a partir de un número entero (7 -> "GLX-000007"). */
    public static String generarCorrelativo(int numero) {
        return PREFIJO_CORRELATIVO + String.format("%06d", numero);
    }
}

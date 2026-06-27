package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Devolucion (ERP) — documento inmutable de devolución, espejo de la tabla
 * 'devolucion'. REEMBOLSO devuelve dinero; CAMBIO entrega otras unidades.
 * Conserva snapshots (correlativo, nombre de producto, nombre de admin) y el
 * monto en BigDecimal.
 */
public class Devolucion {

    public static final String TIPO_REEMBOLSO = "REEMBOLSO";
    public static final String TIPO_CAMBIO    = "CAMBIO";

    private int id;
    private int idVentaOriginal;
    private String correlativoTicket;
    private int idProducto;
    private String nombreProducto;
    private int cantidad;
    private BigDecimal montoDevolver;
    private String tipoResolucion;
    private String motivo;          // opcional
    private int idAdmin;
    private String nombreAdmin;
    private LocalDateTime fechaHora;

    public Devolucion() {
        this.fechaHora = LocalDateTime.now();
        this.tipoResolucion = TIPO_REEMBOLSO;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdVentaOriginal() { return idVentaOriginal; }
    public String getCorrelativoTicket() { return correlativoTicket; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getMontoDevolver() { return montoDevolver; }
    public String getTipoResolucion() { return tipoResolucion; }
    public String getMotivo() { return motivo; }
    public int getIdAdmin() { return idAdmin; }
    public String getNombreAdmin() { return nombreAdmin; }
    public LocalDateTime getFechaHora() { return fechaHora; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdVentaOriginal(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de venta original inválido.");
        this.idVentaOriginal = id;
    }
    public void setCorrelativoTicket(String c) {
        if (c == null || c.isBlank()) throw new IllegalArgumentException("El correlativo del ticket no puede estar vacío.");
        this.correlativoTicket = c.trim();
    }
    public void setIdProducto(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = id;
    }
    public void setNombreProducto(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre de producto no puede estar vacío.");
        this.nombreProducto = n;
    }
    public void setCantidad(int c) {
        if (c <= 0) throw new IllegalArgumentException("La cantidad a devolver debe ser mayor a 0.");
        this.cantidad = c;
    }
    public void setMontoDevolver(BigDecimal m) {
        if (m == null || m.signum() < 0) throw new IllegalArgumentException("El monto a devolver no puede ser negativo.");
        this.montoDevolver = m;
    }
    public void setTipoResolucion(String tipo) {
        if (tipo == null) throw new IllegalArgumentException("El tipo de resolución no puede ser nulo.");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(TIPO_REEMBOLSO) && !t.equals(TIPO_CAMBIO))
            throw new IllegalArgumentException("Tipo de resolución inválido: " + tipo);
        this.tipoResolucion = t;
    }
    public void setMotivo(String motivo) {
        // Opcional: se guarda NULL si viene vacío (el TPS usaba "").
        this.motivo = (motivo == null || motivo.isBlank()) ? null : motivo;
    }
    public void setIdAdmin(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de administrador inválido.");
        this.idAdmin = id;
    }
    public void setNombreAdmin(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre del administrador no puede estar vacío.");
        this.nombreAdmin = n;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
}

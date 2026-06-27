package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * MovimientoStock (ERP) — bitácora inmutable de auditoría de inventario, espejo
 * de la tabla 'movimiento_stock'. El esquema añade el tipo BAJA (merma) sobre
 * los 4 tipos del TPS. precio_compra_unit es BigDecimal nullable (sólo INGRESO).
 */
public class MovimientoStock {

    public static final String TIPO_AJUSTE_MANUAL = "AJUSTE_MANUAL";
    public static final String TIPO_INGRESO       = "INGRESO";
    public static final String TIPO_VENTA         = "VENTA";
    public static final String TIPO_DEVOLUCION    = "DEVOLUCION";
    public static final String TIPO_BAJA          = "BAJA";

    private int id;
    private int idProducto;
    private String nombreProducto;   // snapshot
    private String tipo;
    private int stockAnterior;
    private int stockNuevo;
    private BigDecimal precioCompraUnit; // sólo INGRESO; NULL en otros casos
    private int idUsuario;
    private String nombreUsuario;    // snapshot
    private LocalDateTime fechaHora;
    private String referencia;       // opcional

    public MovimientoStock() {
        this.fechaHora = LocalDateTime.now();
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public String getTipo() { return tipo; }
    public int getStockAnterior() { return stockAnterior; }
    public int getStockNuevo() { return stockNuevo; }
    public BigDecimal getPrecioCompraUnit() { return precioCompraUnit; }
    public int getIdUsuario() { return idUsuario; }
    public String getNombreUsuario() { return nombreUsuario; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getReferencia() { return referencia; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setNombreProducto(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre de producto no puede estar vacío.");
        this.nombreProducto = n;
    }
    public void setTipo(String tipo) {
        if (tipo == null) throw new IllegalArgumentException("El tipo no puede ser nulo.");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(TIPO_AJUSTE_MANUAL) && !t.equals(TIPO_INGRESO) && !t.equals(TIPO_VENTA)
                && !t.equals(TIPO_DEVOLUCION) && !t.equals(TIPO_BAJA))
            throw new IllegalArgumentException("Tipo de movimiento inválido: " + tipo);
        this.tipo = t;
    }
    public void setStockAnterior(int v) {
        if (v < 0) throw new IllegalArgumentException("El stock anterior no puede ser negativo.");
        this.stockAnterior = v;
    }
    public void setStockNuevo(int v) {
        if (v < 0) throw new IllegalArgumentException("El stock nuevo no puede ser negativo.");
        this.stockNuevo = v;
    }
    public void setPrecioCompraUnit(BigDecimal precio) {
        if (precio != null && precio.signum() < 0)
            throw new IllegalArgumentException("El precio de compra no puede ser negativo.");
        this.precioCompraUnit = precio; // nullable
    }
    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("ID de usuario inválido.");
        this.idUsuario = idUsuario;
    }
    public void setNombreUsuario(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre de usuario no puede estar vacío.");
        this.nombreUsuario = n;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
    public void setReferencia(String referencia) {
        this.referencia = (referencia == null || referencia.isBlank()) ? null : referencia;
    }
}

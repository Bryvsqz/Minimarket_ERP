package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * ItemVenta (ERP) — línea de detalle de una venta, espejo de la tabla
 * 'item_venta'. Diferencias frente al TPS:
 *   - Se añaden id_lote (FEFO, INV-01) e id_promocion (RF-VEN-02), nullables.
 *   - Se ELIMINA idAdminAutoriza: el esquema del ERP no conserva quién autorizó
 *     el descuento a nivel de línea (ese dato del TPS se descarta al migrar).
 * El precio_unitario debe ser > 0 y el descuento estar entre 0 y 100 (CHECKs).
 */
public class ItemVenta {

    private int id;
    private int idVenta;
    private int idProducto;
    private Integer idLote;       // sólo perecibles
    private String nombreProducto; // snapshot histórico
    private int cantidad;
    private BigDecimal precioUnitario;
    private BigDecimal descuento;  // porcentaje 0-100
    private Integer idPromocion;   // promo aplicada, si hubo

    public ItemVenta() {
        this.descuento = BigDecimal.ZERO;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdVenta() { return idVenta; }
    public int getIdProducto() { return idProducto; }
    public Integer getIdLote() { return idLote; }
    public String getNombreProducto() { return nombreProducto; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public BigDecimal getDescuento() { return descuento; }
    public Integer getIdPromocion() { return idPromocion; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdVenta(int idVenta) {
        if (idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setIdLote(Integer idLote) {
        if (idLote != null && idLote <= 0) throw new IllegalArgumentException("ID de lote inválido.");
        this.idLote = idLote;
    }
    public void setNombreProducto(String nombre) {
        if (nombre == null || nombre.isBlank())
            throw new IllegalArgumentException("El nombre de producto no puede estar vacío.");
        this.nombreProducto = nombre;
    }
    public void setCantidad(int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("La cantidad debe ser mayor a 0.");
        this.cantidad = cantidad;
    }
    public void setPrecioUnitario(BigDecimal precioUnitario) {
        if (precioUnitario == null || precioUnitario.signum() <= 0)
            throw new IllegalArgumentException("El precio unitario debe ser mayor a 0.");
        this.precioUnitario = precioUnitario;
    }
    public void setDescuento(BigDecimal descuento) {
        if (descuento == null || descuento.signum() < 0 || descuento.compareTo(new BigDecimal("100")) > 0)
            throw new IllegalArgumentException("El descuento debe estar entre 0 y 100.");
        this.descuento = descuento;
    }
    public void setIdPromocion(Integer idPromocion) {
        if (idPromocion != null && idPromocion <= 0) throw new IllegalArgumentException("ID de promoción inválido.");
        this.idPromocion = idPromocion;
    }
}

package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * HistorialPrecio (ERP) — registro inmutable de cambios de precio, espejo de la
 * tabla 'historial_precio'. Guarda por separado el precio de venta (DECIMAL(10,2))
 * y el de compra (DECIMAL(12,4)), anterior y nuevo, todos en BigDecimal.
 */
public class HistorialPrecio {

    private int id;
    private int idProducto;
    private String nombreProducto; // snapshot
    private BigDecimal pvAnterior;
    private BigDecimal pvNuevo;
    private BigDecimal pcAnterior;
    private BigDecimal pcNuevo;
    private int idAdmin;
    private String nombreAdmin;    // snapshot
    private LocalDateTime fechaHora;

    public HistorialPrecio() {
        this.fechaHora = LocalDateTime.now();
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public BigDecimal getPvAnterior() { return pvAnterior; }
    public BigDecimal getPvNuevo() { return pvNuevo; }
    public BigDecimal getPcAnterior() { return pcAnterior; }
    public BigDecimal getPcNuevo() { return pcNuevo; }
    public int getIdAdmin() { return idAdmin; }
    public String getNombreAdmin() { return nombreAdmin; }
    public LocalDateTime getFechaHora() { return fechaHora; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdProducto(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = id;
    }
    public void setNombreProducto(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre de producto no puede estar vacío.");
        this.nombreProducto = n;
    }
    private static BigDecimal exigirNoNegativo(BigDecimal v, String campo) {
        if (v == null || v.signum() < 0)
            throw new IllegalArgumentException("El campo '" + campo + "' no puede ser negativo.");
        return v;
    }
    public void setPvAnterior(BigDecimal v) { this.pvAnterior = exigirNoNegativo(v, "precio venta anterior"); }
    public void setPvNuevo(BigDecimal v)     { this.pvNuevo     = exigirNoNegativo(v, "precio venta nuevo"); }
    public void setPcAnterior(BigDecimal v) { this.pcAnterior = exigirNoNegativo(v, "precio compra anterior"); }
    public void setPcNuevo(BigDecimal v)     { this.pcNuevo     = exigirNoNegativo(v, "precio compra nuevo"); }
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

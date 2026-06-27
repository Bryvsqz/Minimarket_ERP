package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * Producto (ERP) — espejo de la tabla 'producto'. Cambios clave frente al TPS:
 *   - La categoría deja de ser un texto libre y pasa a ser una FK (id_categoria).
 *   - El antiguo 'precioCompra' (double) se convierte en 'costoPromedio'
 *     (BigDecimal, DECIMAL(12,4)): base del margen bruto en FIN-01.
 *   - Se añade 'esPerecible' (base de los lotes/FEFO de INV-01).
 * Los montos son BigDecimal: nunca double (regla de oro del ERP).
 */
public class Producto {

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private int id;
    private String codigoBarras;
    private String nombre;
    private int idCategoria;
    private BigDecimal precioVenta;
    private BigDecimal costoPromedio;
    private int stock;
    private int stockMinimo;
    private boolean esPerecible;
    private String estado;

    public Producto() {
        this.estado = ESTADO_ACTIVO;
        this.esPerecible = false;
        this.costoPromedio = BigDecimal.ZERO;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getCodigoBarras() { return codigoBarras; }
    public String getNombre() { return nombre; }
    public int getIdCategoria() { return idCategoria; }
    public BigDecimal getPrecioVenta() { return precioVenta; }
    public BigDecimal getCostoPromedio() { return costoPromedio; }
    public int getStock() { return stock; }
    public int getStockMinimo() { return stockMinimo; }
    public boolean isEsPerecible() { return esPerecible; }
    public String getEstado() { return estado; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }

    public void setCodigoBarras(String codigoBarras) {
        if (codigoBarras == null || codigoBarras.isBlank())
            throw new IllegalArgumentException("El código de barras no puede estar vacío.");
        if (codigoBarras.trim().length() > 30)
            throw new IllegalArgumentException("El código de barras no puede superar 30 caracteres.");
        this.codigoBarras = codigoBarras.trim();
    }

    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank())
            throw new IllegalArgumentException("El nombre del producto no puede estar vacío.");
        if (nombre.trim().length() > 80)
            throw new IllegalArgumentException("El nombre no puede superar 80 caracteres.");
        this.nombre = nombre.trim();
    }

    public void setIdCategoria(int idCategoria) {
        if (idCategoria <= 0) throw new IllegalArgumentException("La categoría es obligatoria.");
        this.idCategoria = idCategoria;
    }

    /** Precio de venta: debe ser > 0 (CHECK del esquema; impide cobros incorrectos). */
    public void setPrecioVenta(BigDecimal precioVenta) {
        if (precioVenta == null || precioVenta.signum() <= 0)
            throw new IllegalArgumentException("El precio de venta debe ser mayor a 0.");
        this.precioVenta = precioVenta;
    }

    /** Costo promedio: puede ser 0 (consignación) pero no negativo. */
    public void setCostoPromedio(BigDecimal costoPromedio) {
        if (costoPromedio == null || costoPromedio.signum() < 0)
            throw new IllegalArgumentException("El costo promedio no puede ser negativo.");
        this.costoPromedio = costoPromedio;
    }

    public void setStock(int stock) {
        if (stock < 0) throw new IllegalArgumentException("El stock no puede ser negativo.");
        this.stock = stock;
    }

    public void setStockMinimo(int stockMinimo) {
        if (stockMinimo < 0) throw new IllegalArgumentException("El stock mínimo no puede ser negativo.");
        this.stockMinimo = stockMinimo;
    }

    public void setEsPerecible(boolean esPerecible) { this.esPerecible = esPerecible; }

    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO))
            throw new IllegalArgumentException("Estado inválido para producto.");
        this.estado = e;
    }
}

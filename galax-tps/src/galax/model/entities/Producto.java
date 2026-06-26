package galax.model.entities;

import galax.util.Validator;

/**
 * Producto - Entidad que representa un artículo en el catálogo de Galax.
 *
 * Cubre todas las categorías del inventario del minimarket:
 *   ABARROTES, SNACKS, BEBIDAS, LICORES, LÁCTEOS, HIGIENE, LIMPIEZA, OTROS.
 *
 * Validaciones críticas (según historias de usuario):
 *   - HU-10 esc.2: stock debe ser entero >= 0 (rechaza negativos y no numéricos)
 *   - HU-13 esc.2: precio de venta debe ser > 0 (rechaza cero y negativos)
 *   - HU-18 esc.2: si precio = 0 el producto no se puede vender
 */
public class Producto {

    public static final String ESTADO_ACTIVO     = "ACTIVO";
    public static final String ESTADO_INACTIVO   = "INACTIVO";

    private int id;
    private String codigoBarras;
    private String nombre;
    private String categoria;
    private double precioVenta;
    private double precioCompra;
    private int stock;
    private int stockMinimo;
    private String estado;

    public Producto() {
        this.estado = ESTADO_ACTIVO;
        this.stockMinimo = 5; // valor por defecto razonable
    }

    public Producto(int id, String codigoBarras, String nombre, String categoria,
                    double precioVenta, double precioCompra, int stock,
                    int stockMinimo, String estado) {
        setId(id);
        setCodigoBarras(codigoBarras);
        setNombre(nombre);
        setCategoria(categoria);
        setPrecioVenta(precioVenta);
        setPrecioCompra(precioCompra);
        setStock(stock);
        setStockMinimo(stockMinimo);
        setEstado(estado);
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getCodigoBarras() { return codigoBarras; }
    public String getNombre() { return nombre; }
    public String getCategoria() { return categoria; }
    public double getPrecioVenta() { return precioVenta; }
    public double getPrecioCompra() { return precioCompra; }
    public int getStock() { return stock; }
    public int getStockMinimo() { return stockMinimo; }
    public String getEstado() { return estado; }

    public boolean estaActivo() { return ESTADO_ACTIVO.equals(estado); }
    public boolean tieneStockBajo() { return stock <= stockMinimo; }
    public boolean tienePrecioConfigurado() { return precioVenta > 0; }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }

    /** Categorías de producto válidas en el sistema. */
    public static final String[] CATEGORIAS_VALIDAS = {
        "ABARROTES", "SNACKS", "BEBIDAS", "LICORES", "LÁCTEOS",
        "HIGIENE", "LIMPIEZA", "OTROS"
    };

    public void setCodigoBarras(String codigoBarras) {
        Validator.exigirNoVacio(codigoBarras, "código de barras");
        Validator.exigirLongitudMaxima(codigoBarras.trim(), "código de barras", 30);
        this.codigoBarras = codigoBarras.trim();
    }

    public void setNombre(String nombre) {
        Validator.exigirNoVacio(nombre, "nombre");
        Validator.exigirLongitudMaxima(nombre.trim(), "nombre", 80);
        this.nombre = nombre.trim();
    }

    public void setCategoria(String categoria) {
        Validator.exigirNoVacio(categoria, "categoría");
        Validator.exigirValorPermitido(categoria, "categoría", CATEGORIAS_VALIDAS);
        this.categoria = categoria.trim().toUpperCase();
    }

    /**
     * HU-13 escenario 2: el precio de venta debe ser > 0.
     * El sistema rechaza 0 y valores negativos para impedir cobros incorrectos.
     */
    public void setPrecioVenta(double precioVenta) {
        Validator.exigirPositivo(precioVenta, "precio de venta");
        this.precioVenta = precioVenta;
    }

    /**
     * El precio de compra puede ser 0 (productos en consignación) pero no negativo.
     */
    public void setPrecioCompra(double precioCompra) {
        if (precioCompra < 0) {
            throw new IllegalArgumentException("El precio de compra no puede ser negativo.");
        }
        this.precioCompra = precioCompra;
    }

    /**
     * HU-10 escenario 2: el stock debe ser un entero mayor o igual a cero.
     */
    public void setStock(int stock) {
        Validator.exigirNoNegativo(stock, "stock");
        this.stock = stock;
    }

    public void setStockMinimo(int stockMinimo) {
        Validator.exigirNoNegativo(stockMinimo, "stock mínimo");
        this.stockMinimo = stockMinimo;
    }

    public void setEstado(String estado) {
        Validator.exigirNoVacio(estado, "estado");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO)) {
            throw new IllegalArgumentException("Estado inválido para producto.");
        }
        this.estado = e;
    }

    // ========== OPERACIONES DE NEGOCIO ==========

    /**
     * Descuenta una cantidad del stock. Lanza excepción si no hay suficiente.
     */
    public void descontarStock(int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("Cantidad inválida.");
        if (cantidad > stock) {
            throw new IllegalStateException(
                "Stock insuficiente. Disponible: " + stock + ", solicitado: " + cantidad
            );
        }
        this.stock -= cantidad;
    }

    /**
     * Aumenta el stock (ingreso de mercadería o devolución de cliente).
     */
    public void aumentarStock(int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("Cantidad inválida.");
        this.stock += cantidad;
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|codigoBarras|nombre|categoria|precioVenta|precioCompra|stock|stockMinimo|estado
     */
    public String aLineaCSV() {
        return id + "|" + codigoBarras + "|" + nombre + "|" + categoria + "|"
                + precioVenta + "|" + precioCompra + "|" + stock + "|"
                + stockMinimo + "|" + estado;
    }

    public static Producto desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 9) {
            throw new IllegalArgumentException("Línea de producto malformada: " + linea);
        }
        Producto p = new Producto();
        p.setId(Integer.parseInt(c[0]));
        p.setCodigoBarras(c[1]);
        p.setNombre(c[2]);
        p.setCategoria(c[3]);
        p.setPrecioVenta(Double.parseDouble(c[4]));
        p.setPrecioCompra(Double.parseDouble(c[5]));
        p.setStock(Integer.parseInt(c[6]));
        p.setStockMinimo(Integer.parseInt(c[7]));
        p.setEstado(c[8]);
        return p;
    }

    @Override
    public String toString() {
        return nombre + " (S/ " + String.format("%.2f", precioVenta) + ")";
    }
}

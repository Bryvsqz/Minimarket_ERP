package galax.model.entities;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * HistorialPrecio - Registro inmutable de cada cambio de precio de un producto.
 *
 * Se crea automáticamente cuando {@code editarProducto} detecta que el
 * precio de venta o el precio de compra cambiaron. Permite al administrador
 * auditar cuándo y cuánto cambió el precio de cualquier artículo.
 *
 * Al igual que devoluciones y movimientos de stock, los registros de
 * historial de precios son inmutables: solo se crean, nunca se editan.
 */
public class HistorialPrecio {

    private static final DateTimeFormatter FMT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private int idProducto;
    private String nombreProducto;
    private double precioVentaAnterior;
    private double precioVentaNuevo;
    private double precioCompraAnterior;
    private double precioCompraNuevo;
    private int idAdmin;
    private String nombreAdmin;
    private LocalDateTime fechaHora;

    public HistorialPrecio() {
        this.fechaHora = LocalDateTime.now();
    }

    // ========== GETTERS ==========
    public int getId()                    { return id; }
    public int getIdProducto()            { return idProducto; }
    public String getNombreProducto()     { return nombreProducto; }
    public double getPrecioVentaAnterior(){ return precioVentaAnterior; }
    public double getPrecioVentaNuevo()   { return precioVentaNuevo; }
    public double getPrecioCompraAnterior(){ return precioCompraAnterior; }
    public double getPrecioCompraNuevo()  { return precioCompraNuevo; }
    public int getIdAdmin()               { return idAdmin; }
    public String getNombreAdmin()        { return nombreAdmin; }
    public LocalDateTime getFechaHora()   { return fechaHora; }

    // ========== SETTERS ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }
    public void setIdProducto(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = id;
    }
    public void setNombreProducto(String n)      { this.nombreProducto = n == null ? "" : n; }
    public void setPrecioVentaAnterior(double v)  { this.precioVentaAnterior = v; }
    public void setPrecioVentaNuevo(double v)      { this.precioVentaNuevo = v; }
    public void setPrecioCompraAnterior(double v)  { this.precioCompraAnterior = v; }
    public void setPrecioCompraNuevo(double v)     { this.precioCompraNuevo = v; }
    public void setIdAdmin(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de administrador inválido.");
        this.idAdmin = id;
    }
    public void setNombreAdmin(String n)           { this.nombreAdmin = n == null ? "" : n; }
    public void setFechaHora(LocalDateTime f)      { this.fechaHora = f; }

    /** Retorna true si el precio de venta cambió en este registro. */
    public boolean cambioVenta()   { return Double.compare(precioVentaAnterior,  precioVentaNuevo)  != 0; }
    /** Retorna true si el precio de compra cambió en este registro. */
    public boolean cambioCompra()  { return Double.compare(precioCompraAnterior, precioCompraNuevo) != 0; }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|idProducto|nombreProducto|pvAnterior|pvNuevo|pcAnterior|pcNuevo|idAdmin|nombreAdmin|fechaHora
     */
    public String aLineaCSV() {
        return id + "|" + idProducto + "|" + nombreProducto + "|"
            + precioVentaAnterior + "|" + precioVentaNuevo + "|"
            + precioCompraAnterior + "|" + precioCompraNuevo + "|"
            + idAdmin + "|" + nombreAdmin + "|" + fechaHora.format(FMT);
    }

    public static HistorialPrecio desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 10) {
            throw new IllegalArgumentException("Línea de HistorialPrecio malformada: " + linea);
        }
        HistorialPrecio h = new HistorialPrecio();
        h.setId(Integer.parseInt(c[0]));
        h.setIdProducto(Integer.parseInt(c[1]));
        h.setNombreProducto(c[2]);
        h.setPrecioVentaAnterior(Double.parseDouble(c[3]));
        h.setPrecioVentaNuevo(Double.parseDouble(c[4]));
        h.setPrecioCompraAnterior(Double.parseDouble(c[5]));
        h.setPrecioCompraNuevo(Double.parseDouble(c[6]));
        h.setIdAdmin(Integer.parseInt(c[7]));
        h.setNombreAdmin(c[8]);
        h.setFechaHora(LocalDateTime.parse(c[9], FMT));
        return h;
    }
}

package galax.model.entities;

import galax.util.Validator;

/**
 * ItemVenta - Representa una línea de producto dentro de un ticket de venta.
 *
 * Una venta tiene N items. Cada item guarda el producto, la cantidad,
 * el precio unitario al momento de la venta (importante: no se referencia
 * el precio actual del producto porque puede cambiar después) y un
 * descuento opcional autorizado por administrador (HU-04).
 */
public class ItemVenta {

    private int id;
    private int idVenta;
    private int idProducto;
    private String nombreProducto; // snapshot para el ticket
    private int cantidad;
    private double precioUnitario;
    private double descuento;      // porcentaje 0-100
    private int idAdminAutoriza;   // 0 si no hay descuento

    public ItemVenta() { }

    public ItemVenta(int id, int idVenta, int idProducto, String nombreProducto,
                     int cantidad, double precioUnitario, double descuento,
                     int idAdminAutoriza) {
        setId(id);
        setIdVenta(idVenta);
        setIdProducto(idProducto);
        setNombreProducto(nombreProducto);
        setCantidad(cantidad);
        setPrecioUnitario(precioUnitario);
        setDescuento(descuento);
        this.idAdminAutoriza = idAdminAutoriza;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdVenta() { return idVenta; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public int getCantidad() { return cantidad; }
    public double getPrecioUnitario() { return precioUnitario; }
    public double getDescuento() { return descuento; }
    public int getIdAdminAutoriza() { return idAdminAutoriza; }

    /**
     * Calcula el subtotal de la línea aplicando el descuento si existe.
     */
    public double getSubtotal() {
        double base = cantidad * precioUnitario;
        if (descuento > 0) {
            base = base * (1.0 - descuento / 100.0);
        }
        return base;
    }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }

    public void setIdVenta(int idVenta) {
        // Bug fix: 0 es inválido; toda venta persitida tiene ID >= 1
        if (idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }

    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }

    public void setNombreProducto(String nombre) {
        Validator.exigirNoVacio(nombre, "nombre de producto");
        this.nombreProducto = nombre;
    }

    public void setCantidad(int cantidad) {
        if (cantidad <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor a 0.");
        }
        this.cantidad = cantidad;
    }

    public void setPrecioUnitario(double precioUnitario) {
        Validator.exigirPositivo(precioUnitario, "precio unitario");
        this.precioUnitario = precioUnitario;
    }

    public void setDescuento(double descuento) {
        Validator.exigirPorcentajeValido(descuento);
        this.descuento = descuento;
    }

    public void setIdAdminAutoriza(int idAdminAutoriza) {
        this.idAdminAutoriza = Math.max(0, idAdminAutoriza);
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|idVenta|idProducto|nombreProducto|cantidad|precioUnitario|descuento|idAdmin
     */
    public String aLineaCSV() {
        return id + "|" + idVenta + "|" + idProducto + "|" + nombreProducto + "|"
                + cantidad + "|" + precioUnitario + "|" + descuento + "|" + idAdminAutoriza;
    }

    public static ItemVenta desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 8) {
            throw new IllegalArgumentException("Línea de ItemVenta malformada: " + linea);
        }
        ItemVenta i = new ItemVenta();
        i.setId(Integer.parseInt(c[0]));
        i.setIdVenta(Integer.parseInt(c[1]));
        i.setIdProducto(Integer.parseInt(c[2]));
        i.setNombreProducto(c[3]);
        i.setCantidad(Integer.parseInt(c[4]));
        i.setPrecioUnitario(Double.parseDouble(c[5]));
        i.setDescuento(Double.parseDouble(c[6]));
        i.setIdAdminAutoriza(Integer.parseInt(c[7]));
        return i;
    }
}

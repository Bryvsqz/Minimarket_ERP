package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * DetalleOrdenCompra (ERP) — espejo de la tabla 'detalle_orden_compra'. Línea de
 * una OC. cantidad_recibida soporta recepciones parciales (RF-COM-03) y nunca
 * puede superar la cantidad pedida.
 */
public class DetalleOrdenCompra {

    private int id;
    private int idOrden;
    private int idProducto;
    private int cantidad;
    private BigDecimal costoUnitario;
    private int cantidadRecibida;

    public DetalleOrdenCompra() { this.cantidadRecibida = 0; }

    public int getId() { return id; }
    public int getIdOrden() { return idOrden; }
    public int getIdProducto() { return idProducto; }
    public int getCantidad() { return cantidad; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public int getCantidadRecibida() { return cantidadRecibida; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdOrden(int idOrden) {
        if (idOrden <= 0) throw new IllegalArgumentException("ID de orden inválido.");
        this.idOrden = idOrden;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setCantidad(int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("La cantidad debe ser mayor a 0.");
        this.cantidad = cantidad;
    }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        if (costoUnitario == null || costoUnitario.signum() < 0)
            throw new IllegalArgumentException("El costo unitario no puede ser negativo.");
        this.costoUnitario = costoUnitario;
    }
    public void setCantidadRecibida(int cantidadRecibida) {
        if (cantidadRecibida < 0) throw new IllegalArgumentException("La cantidad recibida no puede ser negativa.");
        if (cantidad > 0 && cantidadRecibida > cantidad)
            throw new IllegalArgumentException("La cantidad recibida no puede superar la pedida.");
        this.cantidadRecibida = cantidadRecibida;
    }
}

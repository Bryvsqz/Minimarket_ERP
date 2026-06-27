package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * DetalleRecepcion (ERP) — espejo de la tabla 'detalle_recepcion'. Cada línea
 * recibida; si el producto es perecible se crea/asocia un lote (id_lote).
 */
public class DetalleRecepcion {

    private int id;
    private int idRecepcion;
    private int idProducto;
    private Integer idLote;        // sólo perecibles
    private int cantidadRecibida;
    private BigDecimal costoUnitario;

    public DetalleRecepcion() { }

    public int getId() { return id; }
    public int getIdRecepcion() { return idRecepcion; }
    public int getIdProducto() { return idProducto; }
    public Integer getIdLote() { return idLote; }
    public int getCantidadRecibida() { return cantidadRecibida; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdRecepcion(int idRecepcion) {
        if (idRecepcion <= 0) throw new IllegalArgumentException("ID de recepción inválido.");
        this.idRecepcion = idRecepcion;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setIdLote(Integer idLote) {
        if (idLote != null && idLote <= 0) throw new IllegalArgumentException("ID de lote inválido.");
        this.idLote = idLote;
    }
    public void setCantidadRecibida(int cantidadRecibida) {
        if (cantidadRecibida <= 0) throw new IllegalArgumentException("La cantidad recibida debe ser mayor a 0.");
        this.cantidadRecibida = cantidadRecibida;
    }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        if (costoUnitario == null || costoUnitario.signum() < 0)
            throw new IllegalArgumentException("El costo unitario no puede ser negativo.");
        this.costoUnitario = costoUnitario;
    }
}

package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * ProductoProveedor (ERP) — puente N:M producto–proveedor con precio de costo de
 * referencia (RF-COM-01). Clave primaria compuesta (id_producto, id_proveedor).
 */
public class ProductoProveedor {

    private int idProducto;
    private int idProveedor;
    private BigDecimal precioCostoRef;

    public ProductoProveedor() { }

    public int getIdProducto() { return idProducto; }
    public int getIdProveedor() { return idProveedor; }
    public BigDecimal getPrecioCostoRef() { return precioCostoRef; }

    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setIdProveedor(int idProveedor) {
        if (idProveedor <= 0) throw new IllegalArgumentException("ID de proveedor inválido.");
        this.idProveedor = idProveedor;
    }
    public void setPrecioCostoRef(BigDecimal precioCostoRef) {
        if (precioCostoRef == null || precioCostoRef.signum() < 0)
            throw new IllegalArgumentException("El precio de costo de referencia no puede ser negativo.");
        this.precioCostoRef = precioCostoRef;
    }
}

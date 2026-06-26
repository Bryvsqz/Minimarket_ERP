package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * MovimientoStock - Registro de auditoría para cada cambio de inventario.
 *
 * Cumple con HU-10 y HU-12 que exigen guardar el dato anterior, el nuevo
 * valor, el usuario responsable y la fecha/hora de cada modificación.
 *
 * Tipos de movimiento:
 *   AJUSTE_MANUAL : conteo físico que corrige el stock (HU-10)
 *   INGRESO       : compra a proveedor que aumenta el stock (HU-12)
 *   VENTA         : descuento automático al cobrar (HU-05/06)
 *   DEVOLUCION    : reingreso de un producto devuelto por el cliente (HU-19)
 *
 * Esta entidad NUNCA se modifica una vez creada: los movimientos son
 * inmutables para preservar la integridad de la auditoría.
 */
public class MovimientoStock {

    public static final String TIPO_AJUSTE_MANUAL = "AJUSTE_MANUAL";
    public static final String TIPO_INGRESO       = "INGRESO";
    public static final String TIPO_VENTA         = "VENTA";
    public static final String TIPO_DEVOLUCION    = "DEVOLUCION";

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private int idProducto;
    private String nombreProducto;   // snapshot para reportes históricos
    private String tipo;
    private int stockAnterior;
    private int stockNuevo;
    private double precioCompraUnit;  // solo aplica a INGRESO; 0 en otros casos
    private int idUsuario;           // quién hizo el movimiento
    private String nombreUsuario;    // snapshot
    private LocalDateTime fechaHora;
    private String referencia;       // opcional: ID de venta, número de factura proveedor

    public MovimientoStock() {
        this.fechaHora = LocalDateTime.now();
        this.referencia = "";
    }

    public MovimientoStock(int id, int idProducto, String nombreProducto, String tipo,
                           int stockAnterior, int stockNuevo, double precioCompraUnit,
                           int idUsuario, String nombreUsuario, LocalDateTime fechaHora,
                           String referencia) {
        setId(id);
        setIdProducto(idProducto);
        setNombreProducto(nombreProducto);
        setTipo(tipo);
        setStockAnterior(stockAnterior);
        setStockNuevo(stockNuevo);
        setPrecioCompraUnit(precioCompraUnit);
        setIdUsuario(idUsuario);
        setNombreUsuario(nombreUsuario);
        this.fechaHora = fechaHora;
        this.referencia = referencia == null ? "" : referencia;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public String getTipo() { return tipo; }
    public int getStockAnterior() { return stockAnterior; }
    public int getStockNuevo() { return stockNuevo; }
    public double getPrecioCompraUnit() { return precioCompraUnit; }
    public int getIdUsuario() { return idUsuario; }
    public String getNombreUsuario() { return nombreUsuario; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public String getReferencia() { return referencia; }

    /** Variación neta del movimiento (positiva o negativa). */
    public int getVariacion() { return stockNuevo - stockAnterior; }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }

    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }

    public void setNombreProducto(String nombre) {
        Validator.exigirNoVacio(nombre, "nombre de producto");
        this.nombreProducto = nombre;
    }

    public void setTipo(String tipo) {
        Validator.exigirNoVacio(tipo, "tipo de movimiento");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(TIPO_AJUSTE_MANUAL) && !t.equals(TIPO_INGRESO)
                && !t.equals(TIPO_VENTA) && !t.equals(TIPO_DEVOLUCION)) {
            throw new IllegalArgumentException("Tipo de movimiento inválido: " + tipo);
        }
        this.tipo = t;
    }

    public void setStockAnterior(int stockAnterior) {
        Validator.exigirNoNegativo(stockAnterior, "stock anterior");
        this.stockAnterior = stockAnterior;
    }

    public void setStockNuevo(int stockNuevo) {
        Validator.exigirNoNegativo(stockNuevo, "stock nuevo");
        this.stockNuevo = stockNuevo;
    }

    public void setPrecioCompraUnit(double precio) {
        if (precio < 0) throw new IllegalArgumentException("El precio de compra no puede ser negativo.");
        this.precioCompraUnit = precio;
    }

    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("ID de usuario inválido.");
        this.idUsuario = idUsuario;
    }

    public void setNombreUsuario(String nombre) {
        Validator.exigirNoVacio(nombre, "nombre de usuario");
        this.nombreUsuario = nombre;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public void setReferencia(String referencia) {
        this.referencia = referencia == null ? "" : referencia;
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|idProducto|nombreProducto|tipo|stockAnterior|stockNuevo|precioCompra|idUsuario|nombreUsuario|fechaHora|referencia
     */
    public String aLineaCSV() {
        return id + "|" + idProducto + "|" + nombreProducto + "|" + tipo + "|"
                + stockAnterior + "|" + stockNuevo + "|" + precioCompraUnit + "|"
                + idUsuario + "|" + nombreUsuario + "|" + fechaHora.format(FMT) + "|" + referencia;
    }

    public static MovimientoStock desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 11) {
            throw new IllegalArgumentException("Línea de MovimientoStock malformada: " + linea);
        }
        MovimientoStock m = new MovimientoStock();
        m.setId(Integer.parseInt(c[0]));
        m.setIdProducto(Integer.parseInt(c[1]));
        m.setNombreProducto(c[2]);
        m.setTipo(c[3]);
        m.setStockAnterior(Integer.parseInt(c[4]));
        m.setStockNuevo(Integer.parseInt(c[5]));
        m.setPrecioCompraUnit(Double.parseDouble(c[6]));
        m.setIdUsuario(Integer.parseInt(c[7]));
        m.setNombreUsuario(c[8]);
        m.setFechaHora(LocalDateTime.parse(c[9], FMT));
        m.setReferencia(c[10]);
        return m;
    }
}

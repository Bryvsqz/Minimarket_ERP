package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Venta - Entidad que representa una transacción de venta en el TPS.
 *
 * Ciclo de vida de una venta:
 *   PENDIENTE  >> el cajero está agregando productos al ticket
 *   COBRADA    >> el pago fue confirmado, stock descontado, ticket emisible
 *   ANULADA    >> la venta fue cancelada (por administrador)
 *
 * Métodos de pago soportados:
 *   EFECTIVO   >> HU-05 (cálculo de vuelto automático)
 *   YAPE       >> HU-06 (pago digital)
 *   PLIN       >> HU-06 (pago digital)
 */
public class Venta {

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_COBRADA   = "COBRADA";
    public static final String ESTADO_ANULADA   = "ANULADA";

    public static final String PAGO_EFECTIVO = "EFECTIVO";
    public static final String PAGO_YAPE     = "YAPE";
    public static final String PAGO_PLIN     = "PLIN";

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private LocalDateTime fechaHora;
    private int idCajero;
    private int idTurno;
    private String metodoPago;
    private double total;
    private String estado;
    private int idCliente; // 0 = sin cliente registrado (registros históricos)

    // Lista de items en memoria. No se persisten aquí: se persisten
    // por separado en items_venta.txt a través del ItemVentaDAO.
    private final List<ItemVenta> items;

    public Venta() {
        this.fechaHora = LocalDateTime.now();
        this.estado = ESTADO_PENDIENTE;
        this.items = new ArrayList<>();
        this.metodoPago = ""; // se asigna al momento de cobrar
    }

    public Venta(int id, LocalDateTime fechaHora, int idCajero, int idTurno,
                 String metodoPago, double total, String estado) {
        this();
        setId(id);
        this.fechaHora = fechaHora;
        setIdCajero(idCajero);
        setIdTurno(idTurno);
        this.metodoPago = metodoPago;
        this.total = total;
        setEstado(estado);
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public int getIdCajero() { return idCajero; }
    public int getIdTurno() { return idTurno; }
    public String getMetodoPago() { return metodoPago; }
    public double getTotal() { return total; }
    public String getEstado() { return estado; }
    public List<ItemVenta> getItems() { return items; }

    public int getIdCliente() { return idCliente; }
    public void setIdCliente(int idCliente) { this.idCliente = idCliente; }

    public boolean estaPendiente() { return ESTADO_PENDIENTE.equals(estado); }
    public boolean estaCobrada() { return ESTADO_COBRADA.equals(estado); }
    public boolean estaAnulada() { return ESTADO_ANULADA.equals(estado); }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.id = id;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public void setIdCajero(int idCajero) {
        if (idCajero <= 0) throw new IllegalArgumentException("ID de cajero inválido.");
        this.idCajero = idCajero;
    }

    public void setIdTurno(int idTurno) {
        if (idTurno < 0) throw new IllegalArgumentException("ID de turno inválido.");
        this.idTurno = idTurno;
    }

    public void setMetodoPago(String metodoPago) {
        if (metodoPago == null) { this.metodoPago = ""; return; }
        String m = metodoPago.toUpperCase().trim();
        if (!m.isEmpty() && !m.equals(PAGO_EFECTIVO) && !m.equals(PAGO_YAPE) && !m.equals(PAGO_PLIN)) {
            throw new IllegalArgumentException("Método de pago inválido: " + metodoPago);
        }
        this.metodoPago = m;
    }

    public void setEstado(String estado) {
        Validator.exigirNoVacio(estado, "estado");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_PENDIENTE) && !e.equals(ESTADO_COBRADA) && !e.equals(ESTADO_ANULADA)) {
            throw new IllegalArgumentException("Estado de venta inválido.");
        }
        this.estado = e;
    }

    // ========== OPERACIONES DE NEGOCIO ==========

    /**
     * Agrega un item al ticket y recalcula el total automáticamente.
     *
     * Si el mismo producto ya está en el ticket SIN descuento aplicado,
     * en lugar de crear una segunda línea se incrementa la cantidad
     * de la línea existente (ajuste de UX: HU-02 observación del cliente).
     *
     * Si la línea existente tiene descuento, sí se crea una nueva línea
     * porque el descuento es un atributo distinto y no debe propagarse.
     */
    public void agregarItem(ItemVenta item) {
        if (item == null) throw new IllegalArgumentException("Item nulo.");
        if (!estaPendiente()) {
            throw new IllegalStateException("No se pueden agregar items a una venta no pendiente.");
        }
        // Buscar si ya hay una línea del mismo producto sin descuento que
        // se pueda consolidar.
        for (ItemVenta existente : items) {
            if (existente.getIdProducto() == item.getIdProducto()
                    && existente.getDescuento() == 0
                    && item.getDescuento() == 0) {
                existente.setCantidad(existente.getCantidad() + item.getCantidad());
                recalcularTotal();
                return;
            }
        }
        items.add(item);
        recalcularTotal();
    }

    /**
     * Quita un item del ticket (HU-08: anulación de ítem) y recalcula.
     */
    public boolean quitarItem(int indice) {
        if (indice < 0 || indice >= items.size()) return false;
        if (!estaPendiente()) {
            throw new IllegalStateException("No se pueden quitar items de una venta no pendiente.");
        }
        items.remove(indice);
        recalcularTotal();
        return true;
    }

    /**
     * Recalcula el total sumando los subtotales de todos los items.
     */
    public void recalcularTotal() {
        double suma = 0;
        for (ItemVenta i : items) suma += i.getSubtotal();
        this.total = suma;
    }

    /**
     * Suma cuántas unidades del producto dado hay ya cargadas en el ticket
     * en curso. Sirve para validar el stock disponible antes de aceptar
     * un nuevo escaneo (evita vender más de lo que hay en almacén).
     */
    public int cantidadEnTicket(int idProducto) {
        int total = 0;
        for (ItemVenta i : items) {
            if (i.getIdProducto() == idProducto) total += i.getCantidad();
        }
        return total;
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|fechaHora|idCajero|idTurno|metodoPago|total|estado|idCliente
     * Campo idCliente añadido; registros históricos sin él se leen como idCliente=0.
     */
    public String aLineaCSV() {
        return id + "|" + fechaHora.format(FMT) + "|" + idCajero + "|" + idTurno + "|"
                + metodoPago + "|" + total + "|" + estado + "|" + idCliente;
    }

    public static Venta desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 7) {
            throw new IllegalArgumentException("Línea de venta malformada: " + linea);
        }
        Venta v = new Venta();
        v.setId(Integer.parseInt(c[0]));
        v.setFechaHora(LocalDateTime.parse(c[1], FMT));
        v.setIdCajero(Integer.parseInt(c[2]));
        v.setIdTurno(Integer.parseInt(c[3]));
        v.setMetodoPago(c[4]);
        double total = Double.parseDouble(c[5]);
        if (total < 0) throw new IllegalArgumentException("Total de venta negativo en línea: " + linea);
        v.total = total;
        v.setEstado(c[6]);
        v.idCliente = (c.length > 7 && !c[7].isEmpty()) ? Integer.parseInt(c[7]) : 0;
        return v;
    }
}

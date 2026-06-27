package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Venta (ERP) — cabecera de venta, espejo de la tabla 'venta'. El total pasa a
 * BigDecimal (DECIMAL(10,2)): corrige la imprecisión de punto flotante del TPS.
 * id_turno e id_cliente son nullables (el centinela 0 del TPS se traduce a NULL).
 */
public class Venta {

    public static final String ESTADO_PENDIENTE = "PENDIENTE";
    public static final String ESTADO_COBRADA   = "COBRADA";
    public static final String ESTADO_ANULADA   = "ANULADA";

    public static final String PAGO_EFECTIVO = "EFECTIVO";
    public static final String PAGO_YAPE     = "YAPE";
    public static final String PAGO_PLIN     = "PLIN";

    private int id;
    private LocalDateTime fechaHora;
    private int idCajero;
    private Integer idTurno;     // NULL hasta el cobro
    private Integer idCliente;   // NULL = venta sin cliente registrado
    private String metodoPago;   // NULL mientras está PENDIENTE
    private BigDecimal total;
    private String estado;

    public Venta() {
        this.fechaHora = LocalDateTime.now();
        this.estado = ESTADO_PENDIENTE;
        this.total = BigDecimal.ZERO;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public int getIdCajero() { return idCajero; }
    public Integer getIdTurno() { return idTurno; }
    public Integer getIdCliente() { return idCliente; }
    public String getMetodoPago() { return metodoPago; }
    public BigDecimal getTotal() { return total; }
    public String getEstado() { return estado; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }

    public void setIdCajero(int idCajero) {
        if (idCajero <= 0) throw new IllegalArgumentException("El cajero es obligatorio.");
        this.idCajero = idCajero;
    }
    public void setIdTurno(Integer idTurno) {
        if (idTurno != null && idTurno <= 0) throw new IllegalArgumentException("ID de turno inválido.");
        this.idTurno = idTurno;
    }
    public void setIdCliente(Integer idCliente) {
        if (idCliente != null && idCliente <= 0) throw new IllegalArgumentException("ID de cliente inválido.");
        this.idCliente = idCliente;
    }
    public void setMetodoPago(String metodoPago) {
        if (metodoPago == null || metodoPago.isBlank()) { this.metodoPago = null; return; }
        String m = metodoPago.toUpperCase().trim();
        if (!m.equals(PAGO_EFECTIVO) && !m.equals(PAGO_YAPE) && !m.equals(PAGO_PLIN))
            throw new IllegalArgumentException("Método de pago inválido: " + metodoPago);
        this.metodoPago = m;
    }
    public void setTotal(BigDecimal total) {
        if (total == null || total.signum() < 0) throw new IllegalArgumentException("El total no puede ser negativo.");
        this.total = total;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_PENDIENTE) && !e.equals(ESTADO_COBRADA) && !e.equals(ESTADO_ANULADA))
            throw new IllegalArgumentException("Estado de venta inválido: " + estado);
        this.estado = e;
    }
}

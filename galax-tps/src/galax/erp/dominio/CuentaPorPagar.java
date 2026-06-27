package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * CuentaPorPagar (ERP) — espejo de la tabla 'cuenta_por_pagar' (RF-COM-04).
 * Obligación generada por una compra a crédito. El saldo nunca supera el monto y
 * el estado se deriva del saldo (PENDIENTE / PARCIAL / PAGADA).
 */
public class CuentaPorPagar {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String PARCIAL   = "PARCIAL";
    public static final String PAGADA    = "PAGADA";

    private int id;
    private int idOrden;
    private Integer idRecepcion;  // opcional
    private BigDecimal monto;
    private BigDecimal saldo;
    private LocalDate fechaEmision;
    private LocalDate fechaVencimiento;
    private String estado;

    public CuentaPorPagar() {
        this.fechaEmision = LocalDate.now();
        this.estado = PENDIENTE;
    }

    public int getId() { return id; }
    public int getIdOrden() { return idOrden; }
    public Integer getIdRecepcion() { return idRecepcion; }
    public BigDecimal getMonto() { return monto; }
    public BigDecimal getSaldo() { return saldo; }
    public LocalDate getFechaEmision() { return fechaEmision; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdOrden(int idOrden) {
        if (idOrden <= 0) throw new IllegalArgumentException("ID de orden inválido.");
        this.idOrden = idOrden;
    }
    public void setIdRecepcion(Integer idRecepcion) {
        if (idRecepcion != null && idRecepcion <= 0) throw new IllegalArgumentException("ID de recepción inválido.");
        this.idRecepcion = idRecepcion;
    }
    public void setMonto(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0)
            throw new IllegalArgumentException("El monto debe ser mayor a 0.");
        this.monto = monto;
    }
    public void setSaldo(BigDecimal saldo) {
        if (saldo == null || saldo.signum() < 0)
            throw new IllegalArgumentException("El saldo no puede ser negativo.");
        if (monto != null && saldo.compareTo(monto) > 0)
            throw new IllegalArgumentException("El saldo no puede superar el monto.");
        this.saldo = saldo;
    }
    public void setFechaEmision(LocalDate f) { this.fechaEmision = f; }
    public void setFechaVencimiento(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha de vencimiento es obligatoria.");
        this.fechaVencimiento = f;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(PENDIENTE) && !e.equals(PARCIAL) && !e.equals(PAGADA))
            throw new IllegalArgumentException("Estado de cuenta por pagar inválido: " + estado);
        this.estado = e;
    }
}

package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Pago (ERP) — espejo de la tabla 'pago' (RF-COM-04). Pago total o parcial de una
 * cuenta por pagar. Es un egreso del flujo de caja.
 */
public class Pago {

    public static final String EFECTIVO       = "EFECTIVO";
    public static final String TRANSFERENCIA  = "TRANSFERENCIA";

    private int id;
    private int idCxp;
    private BigDecimal monto;
    private String metodo;
    private LocalDate fecha;
    private int idUsuario;

    public Pago() { this.fecha = LocalDate.now(); }

    public int getId() { return id; }
    public int getIdCxp() { return idCxp; }
    public BigDecimal getMonto() { return monto; }
    public String getMetodo() { return metodo; }
    public LocalDate getFecha() { return fecha; }
    public int getIdUsuario() { return idUsuario; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdCxp(int idCxp) {
        if (idCxp <= 0) throw new IllegalArgumentException("ID de cuenta por pagar inválido.");
        this.idCxp = idCxp;
    }
    public void setMonto(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0)
            throw new IllegalArgumentException("El monto del pago debe ser mayor a 0.");
        this.monto = monto;
    }
    public void setMetodo(String metodo) {
        if (metodo == null) throw new IllegalArgumentException("El método no puede ser nulo.");
        String m = metodo.toUpperCase().trim();
        if (!m.equals(EFECTIVO) && !m.equals(TRANSFERENCIA))
            throw new IllegalArgumentException("Método de pago inválido: " + metodo);
        this.metodo = m;
    }
    public void setFecha(LocalDate f) { this.fecha = f; }
    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("El usuario es obligatorio.");
        this.idUsuario = idUsuario;
    }
}

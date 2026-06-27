package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * MovimientoPuntos (ERP) — espejo de la tabla 'movimiento_puntos' (RF-VEN-01).
 * Acumula puntos al cobrar (ACUMULA) o los canjea en caja (CANJE). En el canje,
 * equivalente_soles guarda el descuento en soles otorgado.
 */
public class MovimientoPuntos {

    public static final String ACUMULA = "ACUMULA";
    public static final String CANJE   = "CANJE";

    private int id;
    private int idCliente;
    private String tipo;
    private int puntos;
    private BigDecimal equivalenteSoles;
    private Integer idVenta;   // nullable
    private LocalDateTime fechaHora;

    public MovimientoPuntos() {
        this.fechaHora = LocalDateTime.now();
        this.equivalenteSoles = BigDecimal.ZERO;
    }

    public int getId() { return id; }
    public int getIdCliente() { return idCliente; }
    public String getTipo() { return tipo; }
    public int getPuntos() { return puntos; }
    public BigDecimal getEquivalenteSoles() { return equivalenteSoles; }
    public Integer getIdVenta() { return idVenta; }
    public LocalDateTime getFechaHora() { return fechaHora; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdCliente(int idCliente) {
        if (idCliente <= 0) throw new IllegalArgumentException("El cliente es obligatorio.");
        this.idCliente = idCliente;
    }
    public void setTipo(String tipo) {
        if (tipo == null) throw new IllegalArgumentException("El tipo no puede ser nulo.");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(ACUMULA) && !t.equals(CANJE))
            throw new IllegalArgumentException("Tipo de movimiento de puntos inválido: " + tipo);
        this.tipo = t;
    }
    public void setPuntos(int puntos) {
        if (puntos <= 0) throw new IllegalArgumentException("Los puntos deben ser mayores a 0.");
        this.puntos = puntos;
    }
    public void setEquivalenteSoles(BigDecimal equivalenteSoles) {
        if (equivalenteSoles == null || equivalenteSoles.signum() < 0)
            throw new IllegalArgumentException("El equivalente en soles no puede ser negativo.");
        this.equivalenteSoles = equivalenteSoles;
    }
    public void setIdVenta(Integer idVenta) {
        if (idVenta != null && idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
}

package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Planilla (ERP) — espejo de la tabla 'planilla' (RF-RH-03). Cabecera de la
 * planilla de un período ('YYYY-MM'); el detalle por empleado va en DetallePlanilla.
 */
public class Planilla {

    public static final String CALCULADA = "CALCULADA";
    public static final String PAGADA    = "PAGADA";

    private int id;
    private String periodo;        // 'YYYY-MM'
    private LocalDateTime fechaGeneracion;
    private BigDecimal totalNeto;
    private String estado;
    private int idUsuario;

    public Planilla() {
        this.fechaGeneracion = LocalDateTime.now();
        this.totalNeto = BigDecimal.ZERO;
        this.estado = CALCULADA;
    }

    public int getId() { return id; }
    public String getPeriodo() { return periodo; }
    public LocalDateTime getFechaGeneracion() { return fechaGeneracion; }
    public BigDecimal getTotalNeto() { return totalNeto; }
    public String getEstado() { return estado; }
    public int getIdUsuario() { return idUsuario; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setPeriodo(String periodo) {
        if (periodo == null || !periodo.trim().matches("^[0-9]{4}-[0-9]{2}$"))
            throw new IllegalArgumentException("El período debe tener formato 'YYYY-MM'.");
        this.periodo = periodo.trim();
    }
    public void setFechaGeneracion(LocalDateTime f) { this.fechaGeneracion = f; }
    public void setTotalNeto(BigDecimal t) {
        if (t == null || t.signum() < 0) throw new IllegalArgumentException("El total neto no puede ser negativo.");
        this.totalNeto = t;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(CALCULADA) && !e.equals(PAGADA))
            throw new IllegalArgumentException("Estado de planilla inválido: " + estado);
        this.estado = e;
    }
    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("El usuario es obligatorio.");
        this.idUsuario = idUsuario;
    }
}

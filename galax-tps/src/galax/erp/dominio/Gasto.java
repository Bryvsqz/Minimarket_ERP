package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Gasto (ERP) — espejo de la tabla 'gasto' (RF-FIN-02). Egreso operativo que
 * alimenta el estado de resultados y el flujo de caja. Categoría controlada.
 */
public class Gasto {

    public static final String[] CATEGORIAS = {"ALQUILER", "SERVICIOS", "PERSONAL", "OTROS"};
    public static final String MEDIO_EFECTIVO = "EFECTIVO";
    public static final String MEDIO_DIGITAL  = "DIGITAL";

    private int id;
    private String categoria;
    private BigDecimal monto;
    private LocalDate fecha;
    private String descripcion;    // opcional
    private String medioPago = MEDIO_EFECTIVO;   // medio de pago del egreso (flujo de caja)
    private int idUsuario;
    private LocalDateTime fechaRegistro;

    public Gasto() { this.fechaRegistro = LocalDateTime.now(); }

    public int getId() { return id; }
    public String getCategoria() { return categoria; }
    public BigDecimal getMonto() { return monto; }
    public LocalDate getFecha() { return fecha; }
    public String getDescripcion() { return descripcion; }
    public String getMedioPago() { return medioPago; }
    public int getIdUsuario() { return idUsuario; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setCategoria(String categoria) {
        if (categoria == null) throw new IllegalArgumentException("La categoría no puede ser nula.");
        String c = categoria.toUpperCase().trim();
        for (String v : CATEGORIAS) if (v.equals(c)) { this.categoria = c; return; }
        throw new IllegalArgumentException("Categoría de gasto inválida: " + categoria);
    }
    public void setMonto(BigDecimal monto) {
        if (monto == null || monto.signum() <= 0)
            throw new IllegalArgumentException("El monto del gasto debe ser mayor a 0.");
        this.monto = monto;
    }
    public void setFecha(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha del gasto es obligatoria.");
        if (f.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La fecha del gasto no puede ser futura.");
        this.fecha = f;
    }
    public void setDescripcion(String descripcion) {
        if (descripcion != null && descripcion.length() > 160)
            throw new IllegalArgumentException("La descripción no puede superar 160 caracteres.");
        this.descripcion = descripcion;
    }
    public void setMedioPago(String medioPago) {
        if (medioPago == null) { this.medioPago = MEDIO_EFECTIVO; return; }
        String m = medioPago.toUpperCase().trim();
        if (!MEDIO_EFECTIVO.equals(m) && !MEDIO_DIGITAL.equals(m))
            throw new IllegalArgumentException("Medio de pago inválido: " + medioPago);
        this.medioPago = m;
    }
    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("El usuario es obligatorio.");
        this.idUsuario = idUsuario;
    }
    public void setFechaRegistro(LocalDateTime f) { this.fechaRegistro = f; }
}

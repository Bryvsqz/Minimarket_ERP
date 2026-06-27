package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Evaluacion (ERP) — espejo de la tabla 'evaluacion' (RF-RH-04). El Administrador
 * la registra y el Gerente la aprueba (queda inmutable al aprobar). El puntaje es
 * el promedio de los criterios (DetalleEvaluacion), en escala 1-5.
 */
public class Evaluacion {

    public static final String PENDIENTE = "PENDIENTE";
    public static final String APROBADA  = "APROBADA";
    public static final String DEVUELTA  = "DEVUELTA";

    private static final BigDecimal MIN_PUNTAJE = new BigDecimal("1");
    private static final BigDecimal MAX_PUNTAJE = new BigDecimal("5");

    private int id;
    private int idEmpleado;
    private String periodo;        // p. ej. '2026-S1'
    private BigDecimal puntaje;
    private String comentarios;    // opcional
    private String estado;
    private int idEvaluador;       // Admin
    private Integer idGerenteAprueba; // nullable hasta aprobar
    private LocalDateTime fechaRegistro;
    private LocalDateTime fechaAprobacion; // nullable

    public Evaluacion() {
        this.fechaRegistro = LocalDateTime.now();
        this.estado = PENDIENTE;
    }

    public int getId() { return id; }
    public int getIdEmpleado() { return idEmpleado; }
    public String getPeriodo() { return periodo; }
    public BigDecimal getPuntaje() { return puntaje; }
    public String getComentarios() { return comentarios; }
    public String getEstado() { return estado; }
    public int getIdEvaluador() { return idEvaluador; }
    public Integer getIdGerenteAprueba() { return idGerenteAprueba; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public LocalDateTime getFechaAprobacion() { return fechaAprobacion; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdEmpleado(int idEmpleado) {
        if (idEmpleado <= 0) throw new IllegalArgumentException("ID de empleado inválido.");
        this.idEmpleado = idEmpleado;
    }
    public void setPeriodo(String periodo) {
        if (periodo == null || periodo.isBlank())
            throw new IllegalArgumentException("El período no puede estar vacío.");
        if (periodo.trim().length() > 20)
            throw new IllegalArgumentException("El período no puede superar 20 caracteres.");
        this.periodo = periodo.trim();
    }
    public void setPuntaje(BigDecimal puntaje) {
        if (puntaje == null || puntaje.compareTo(MIN_PUNTAJE) < 0 || puntaje.compareTo(MAX_PUNTAJE) > 0)
            throw new IllegalArgumentException("El puntaje debe estar entre 1 y 5.");
        this.puntaje = puntaje;
    }
    public void setComentarios(String comentarios) {
        if (comentarios != null && comentarios.length() > 400)
            throw new IllegalArgumentException("Los comentarios no pueden superar 400 caracteres.");
        this.comentarios = comentarios;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(PENDIENTE) && !e.equals(APROBADA) && !e.equals(DEVUELTA))
            throw new IllegalArgumentException("Estado de evaluación inválido: " + estado);
        this.estado = e;
    }
    public void setIdEvaluador(int idEvaluador) {
        if (idEvaluador <= 0) throw new IllegalArgumentException("El evaluador es obligatorio.");
        this.idEvaluador = idEvaluador;
    }
    public void setIdGerenteAprueba(Integer id) {
        if (id != null && id <= 0) throw new IllegalArgumentException("ID de gerente inválido.");
        this.idGerenteAprueba = id;
    }
    public void setFechaRegistro(LocalDateTime f) { this.fechaRegistro = f; }
    public void setFechaAprobacion(LocalDateTime f) { this.fechaAprobacion = f; }
}

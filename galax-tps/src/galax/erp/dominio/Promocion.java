package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Promocion (ERP) — espejo de la tabla 'promocion' (RF-VEN-02). Tres tipos:
 *   CATEGORIA → % de descuento sobre una categoría.
 *   VOLUMEN   → % de descuento a partir de cantidad_min unidades.
 *   COMBO     → "lleva cantidad_min, paga cantidad_paga" (p. ej. 2x1).
 * El estado se persiste para permitir desactivación manual (INACTIVA).
 */
public class Promocion {

    public static final String TIPO_CATEGORIA = "CATEGORIA";
    public static final String TIPO_COMBO     = "COMBO";
    public static final String TIPO_VOLUMEN   = "VOLUMEN";

    public static final String PROGRAMADA = "PROGRAMADA";
    public static final String VIGENTE    = "VIGENTE";
    public static final String VENCIDA    = "VENCIDA";
    public static final String INACTIVA   = "INACTIVA";

    private static final BigDecimal CIEN = new BigDecimal("100");

    private int id;
    private String nombre;
    private String tipo;
    private Integer idCategoria;   // ámbito (nullable)
    private Integer cantidadMin;   // nullable
    private Integer cantidadPaga;  // nullable (COMBO)
    private BigDecimal porcentaje; // nullable (CATEGORIA/VOLUMEN)
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private String estado;

    public Promocion() { this.estado = PROGRAMADA; }

    public int getId() { return id; }
    public String getNombre() { return nombre; }
    public String getTipo() { return tipo; }
    public Integer getIdCategoria() { return idCategoria; }
    public Integer getCantidadMin() { return cantidadMin; }
    public Integer getCantidadPaga() { return cantidadPaga; }
    public BigDecimal getPorcentaje() { return porcentaje; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank())
            throw new IllegalArgumentException("El nombre de la promoción no puede estar vacío.");
        if (nombre.trim().length() > 80)
            throw new IllegalArgumentException("El nombre no puede superar 80 caracteres.");
        this.nombre = nombre.trim();
    }
    public void setTipo(String tipo) {
        if (tipo == null) throw new IllegalArgumentException("El tipo no puede ser nulo.");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(TIPO_CATEGORIA) && !t.equals(TIPO_COMBO) && !t.equals(TIPO_VOLUMEN))
            throw new IllegalArgumentException("Tipo de promoción inválido: " + tipo);
        this.tipo = t;
    }
    public void setIdCategoria(Integer idCategoria) {
        if (idCategoria != null && idCategoria <= 0) throw new IllegalArgumentException("ID de categoría inválido.");
        this.idCategoria = idCategoria;
    }
    public void setCantidadMin(Integer cantidadMin) {
        if (cantidadMin != null && cantidadMin < 0) throw new IllegalArgumentException("La cantidad mínima no puede ser negativa.");
        this.cantidadMin = cantidadMin;
    }
    public void setCantidadPaga(Integer cantidadPaga) {
        if (cantidadPaga != null && cantidadPaga < 0) throw new IllegalArgumentException("La cantidad a pagar no puede ser negativa.");
        this.cantidadPaga = cantidadPaga;
    }
    public void setPorcentaje(BigDecimal porcentaje) {
        if (porcentaje != null && (porcentaje.signum() < 0 || porcentaje.compareTo(CIEN) > 0))
            throw new IllegalArgumentException("El porcentaje debe estar entre 0 y 100.");
        this.porcentaje = porcentaje;
    }
    public void setFechaInicio(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha de inicio es obligatoria.");
        if (fechaFin != null && f.isAfter(fechaFin))
            throw new IllegalArgumentException("La fecha de inicio no puede ser posterior a la de fin.");
        this.fechaInicio = f;
    }
    public void setFechaFin(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha de fin es obligatoria.");
        if (fechaInicio != null && f.isBefore(fechaInicio))
            throw new IllegalArgumentException("La fecha de fin no puede ser anterior a la de inicio.");
        this.fechaFin = f;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(PROGRAMADA) && !e.equals(VIGENTE) && !e.equals(VENCIDA) && !e.equals(INACTIVA))
            throw new IllegalArgumentException("Estado de promoción inválido: " + estado);
        this.estado = e;
    }
}

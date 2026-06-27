package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * MetaVenta (ERP) — espejo de la tabla 'meta_venta' (RF-VEN-04). Objetivo de venta
 * por período y alcance (GLOBAL, por CATEGORIA o por CAJERO). El avance se deriva
 * de las ventas reales; aquí sólo se fija el objetivo.
 */
public class MetaVenta {

    public static final String GLOBAL    = "GLOBAL";
    public static final String CATEGORIA = "CATEGORIA";
    public static final String CAJERO    = "CAJERO";

    private int id;
    private String periodo;        // 'YYYY-MM'
    private String alcance;
    private Integer idCategoria;   // requerido si alcance = CATEGORIA
    private Integer idCajero;      // requerido si alcance = CAJERO
    private BigDecimal montoObjetivo;
    private int idGerente;
    private LocalDateTime fechaRegistro;

    public MetaVenta() { this.fechaRegistro = LocalDateTime.now(); }

    public int getId() { return id; }
    public String getPeriodo() { return periodo; }
    public String getAlcance() { return alcance; }
    public Integer getIdCategoria() { return idCategoria; }
    public Integer getIdCajero() { return idCajero; }
    public BigDecimal getMontoObjetivo() { return montoObjetivo; }
    public int getIdGerente() { return idGerente; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setPeriodo(String periodo) {
        if (periodo == null || !periodo.trim().matches("^[0-9]{4}-[0-9]{2}$"))
            throw new IllegalArgumentException("El período debe tener formato 'YYYY-MM'.");
        this.periodo = periodo.trim();
    }
    public void setAlcance(String alcance) {
        if (alcance == null) throw new IllegalArgumentException("El alcance no puede ser nulo.");
        String a = alcance.toUpperCase().trim();
        if (!a.equals(GLOBAL) && !a.equals(CATEGORIA) && !a.equals(CAJERO))
            throw new IllegalArgumentException("Alcance de meta inválido: " + alcance);
        this.alcance = a;
    }
    public void setIdCategoria(Integer idCategoria) {
        if (idCategoria != null && idCategoria <= 0) throw new IllegalArgumentException("ID de categoría inválido.");
        this.idCategoria = idCategoria;
    }
    public void setIdCajero(Integer idCajero) {
        if (idCajero != null && idCajero <= 0) throw new IllegalArgumentException("ID de cajero inválido.");
        this.idCajero = idCajero;
    }
    public void setMontoObjetivo(BigDecimal montoObjetivo) {
        if (montoObjetivo == null || montoObjetivo.signum() <= 0)
            throw new IllegalArgumentException("El monto objetivo debe ser mayor a 0.");
        this.montoObjetivo = montoObjetivo;
    }
    public void setIdGerente(int idGerente) {
        if (idGerente <= 0) throw new IllegalArgumentException("El gerente es obligatorio.");
        this.idGerente = idGerente;
    }
    public void setFechaRegistro(LocalDateTime f) { this.fechaRegistro = f; }
}

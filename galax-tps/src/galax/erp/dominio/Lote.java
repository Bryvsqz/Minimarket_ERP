package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Lote (ERP) — espejo de la tabla 'lote' (RF-INV-01). Stock por lote con fecha de
 * vencimiento: base del despacho FEFO (el lote que vence primero sale primero).
 */
public class Lote {

    public static final String ESTADO_ACTIVO  = "ACTIVO";
    public static final String ESTADO_AGOTADO = "AGOTADO";
    public static final String ESTADO_VENCIDO = "VENCIDO";

    private int id;
    private int idProducto;
    private String numeroLote;
    private LocalDate fechaVencimiento;
    private int stockLote;
    private BigDecimal costoUnitario;
    private LocalDate fechaIngreso;
    private String estado;

    public Lote() {
        this.fechaIngreso = LocalDate.now();
        this.estado = ESTADO_ACTIVO;
        this.stockLote = 0;
    }

    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public String getNumeroLote() { return numeroLote; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public int getStockLote() { return stockLote; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public LocalDate getFechaIngreso() { return fechaIngreso; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setNumeroLote(String numeroLote) {
        if (numeroLote == null || numeroLote.isBlank())
            throw new IllegalArgumentException("El número de lote no puede estar vacío.");
        if (numeroLote.trim().length() > 40)
            throw new IllegalArgumentException("El número de lote no puede superar 40 caracteres.");
        this.numeroLote = numeroLote.trim();
    }
    public void setFechaVencimiento(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha de vencimiento es obligatoria.");
        this.fechaVencimiento = f;
    }
    public void setStockLote(int stockLote) {
        if (stockLote < 0) throw new IllegalArgumentException("El stock del lote no puede ser negativo.");
        this.stockLote = stockLote;
    }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        if (costoUnitario == null || costoUnitario.signum() < 0)
            throw new IllegalArgumentException("El costo unitario no puede ser negativo.");
        this.costoUnitario = costoUnitario;
    }
    public void setFechaIngreso(LocalDate f) { this.fechaIngreso = f; }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_AGOTADO) && !e.equals(ESTADO_VENCIDO))
            throw new IllegalArgumentException("Estado de lote inválido: " + estado);
        this.estado = e;
    }
}

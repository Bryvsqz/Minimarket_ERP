package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * BajaInventario (ERP) — espejo de la tabla 'baja_inventario' (RF-INV-03). Da de
 * baja stock por vencimiento, daño o merma; valoriza la pérdida con el costo
 * unitario al momento de la baja. Documento de auditoría con snapshots.
 */
public class BajaInventario {

    public static final String VENCIDO = "VENCIDO";
    public static final String DANADO  = "DANADO";
    public static final String MERMA   = "MERMA";

    private int id;
    private int idProducto;
    private Integer idLote;        // si perecible
    private String numeroLote;     // N.° de lote de negocio (L-AAAA-NNN), si aplica
    private String nombreProducto; // snapshot
    private int cantidad;
    private String motivo;
    private BigDecimal costoUnitario;
    private int idResponsable;
    private String nombreResponsable; // snapshot
    private LocalDateTime fechaHora;

    public BajaInventario() { this.fechaHora = LocalDateTime.now(); }

    public int getId() { return id; }
    public int getIdProducto() { return idProducto; }
    public Integer getIdLote() { return idLote; }
    public String getNumeroLote() { return numeroLote; }
    public String getNombreProducto() { return nombreProducto; }
    public int getCantidad() { return cantidad; }
    public String getMotivo() { return motivo; }
    public BigDecimal getCostoUnitario() { return costoUnitario; }
    public int getIdResponsable() { return idResponsable; }
    public String getNombreResponsable() { return nombreResponsable; }
    public LocalDateTime getFechaHora() { return fechaHora; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdProducto(int idProducto) {
        if (idProducto <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = idProducto;
    }
    public void setIdLote(Integer idLote) {
        if (idLote != null && idLote <= 0) throw new IllegalArgumentException("ID de lote inválido.");
        this.idLote = idLote;
    }
    public void setNumeroLote(String numeroLote) { this.numeroLote = numeroLote; }
    public void setNombreProducto(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre de producto no puede estar vacío.");
        this.nombreProducto = n;
    }
    public void setCantidad(int cantidad) {
        if (cantidad <= 0) throw new IllegalArgumentException("La cantidad debe ser mayor a 0.");
        this.cantidad = cantidad;
    }
    public void setMotivo(String motivo) {
        if (motivo == null) throw new IllegalArgumentException("El motivo no puede ser nulo.");
        String m = motivo.toUpperCase().trim();
        if (!m.equals(VENCIDO) && !m.equals(DANADO) && !m.equals(MERMA))
            throw new IllegalArgumentException("Motivo de baja inválido: " + motivo);
        this.motivo = m;
    }
    public void setCostoUnitario(BigDecimal costoUnitario) {
        if (costoUnitario == null || costoUnitario.signum() < 0)
            throw new IllegalArgumentException("El costo unitario no puede ser negativo.");
        this.costoUnitario = costoUnitario;
    }
    public void setIdResponsable(int idResponsable) {
        if (idResponsable <= 0) throw new IllegalArgumentException("El responsable es obligatorio.");
        this.idResponsable = idResponsable;
    }
    public void setNombreResponsable(String n) {
        if (n == null || n.isBlank()) throw new IllegalArgumentException("El nombre del responsable no puede estar vacío.");
        this.nombreResponsable = n;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
}

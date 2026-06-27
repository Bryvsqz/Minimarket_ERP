package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * OrdenCompra (ERP) — espejo de la tabla 'orden_compra' (RF-COM-02). El Gerente
 * aprueba (o rechaza) las órdenes que superan el umbral configurado. El campo
 * id_gerente_aprueba/fecha_aprobacion aplica a ambas resoluciones; un RECHAZO
 * exige observación (motivo).
 */
public class OrdenCompra {

    public static final String BORRADOR              = "BORRADOR";
    public static final String PENDIENTE_APROBACION  = "PENDIENTE_APROBACION";
    public static final String APROBADA              = "APROBADA";
    public static final String RECHAZADA             = "RECHAZADA";
    public static final String ENVIADA               = "ENVIADA";
    public static final String RECIBIDA_PARCIAL      = "RECIBIDA_PARCIAL";
    public static final String RECIBIDA_TOTAL        = "RECIBIDA_TOTAL";
    public static final String ANULADA               = "ANULADA";

    private static final String[] ESTADOS = {
        BORRADOR, PENDIENTE_APROBACION, APROBADA, RECHAZADA,
        ENVIADA, RECIBIDA_PARCIAL, RECIBIDA_TOTAL, ANULADA
    };

    private int id;
    private int idProveedor;
    private LocalDateTime fechaEmision;
    private BigDecimal total;
    private String estado;
    private int idUsuarioCrea;
    private Integer idGerenteAprueba;   // nullable hasta la resolución
    private LocalDateTime fechaAprobacion; // nullable hasta la resolución
    private String observacion;         // obligatoria al RECHAZAR

    public OrdenCompra() {
        this.fechaEmision = LocalDateTime.now();
        this.total = BigDecimal.ZERO;
        this.estado = BORRADOR;
    }

    public int getId() { return id; }
    public int getIdProveedor() { return idProveedor; }
    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public BigDecimal getTotal() { return total; }
    public String getEstado() { return estado; }
    public int getIdUsuarioCrea() { return idUsuarioCrea; }
    public Integer getIdGerenteAprueba() { return idGerenteAprueba; }
    public LocalDateTime getFechaAprobacion() { return fechaAprobacion; }
    public String getObservacion() { return observacion; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdProveedor(int idProveedor) {
        if (idProveedor <= 0) throw new IllegalArgumentException("El proveedor es obligatorio.");
        this.idProveedor = idProveedor;
    }
    public void setFechaEmision(LocalDateTime f) { this.fechaEmision = f; }
    public void setTotal(BigDecimal total) {
        if (total == null || total.signum() < 0)
            throw new IllegalArgumentException("El total no puede ser negativo.");
        this.total = total;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        for (String v : ESTADOS) if (v.equals(e)) { this.estado = e; return; }
        throw new IllegalArgumentException("Estado de orden de compra inválido: " + estado);
    }
    public void setIdUsuarioCrea(int idUsuarioCrea) {
        if (idUsuarioCrea <= 0) throw new IllegalArgumentException("El usuario creador es obligatorio.");
        this.idUsuarioCrea = idUsuarioCrea;
    }
    public void setIdGerenteAprueba(Integer id) {
        if (id != null && id <= 0) throw new IllegalArgumentException("ID de gerente inválido.");
        this.idGerenteAprueba = id;
    }
    public void setFechaAprobacion(LocalDateTime f) { this.fechaAprobacion = f; }
    public void setObservacion(String observacion) {
        if (observacion != null && observacion.length() > 200)
            throw new IllegalArgumentException("La observación no puede superar 200 caracteres.");
        this.observacion = observacion;
    }
}

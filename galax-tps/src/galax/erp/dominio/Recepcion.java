package galax.erp.dominio;

import java.time.LocalDateTime;

/**
 * Recepcion (ERP) — espejo de la tabla 'recepcion' (RF-COM-03). Cabecera de una
 * recepción de mercadería contra una OC. Soporta recepciones parciales.
 */
public class Recepcion {

    private int id;
    private int idOrden;
    private LocalDateTime fechaHora;
    private int idUsuario;
    private String observacion; // opcional

    public Recepcion() { this.fechaHora = LocalDateTime.now(); }

    public int getId() { return id; }
    public int getIdOrden() { return idOrden; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public int getIdUsuario() { return idUsuario; }
    public String getObservacion() { return observacion; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdOrden(int idOrden) {
        if (idOrden <= 0) throw new IllegalArgumentException("ID de orden inválido.");
        this.idOrden = idOrden;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }
    public void setIdUsuario(int idUsuario) {
        if (idUsuario <= 0) throw new IllegalArgumentException("El usuario es obligatorio.");
        this.idUsuario = idUsuario;
    }
    public void setObservacion(String observacion) {
        if (observacion != null && observacion.length() > 200)
            throw new IllegalArgumentException("La observación no puede superar 200 caracteres.");
        this.observacion = observacion;
    }
}

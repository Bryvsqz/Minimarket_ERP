package galax.erp.dominio;

/**
 * DetalleEvaluacion (ERP) — espejo de la tabla 'detalle_evaluacion'. Puntaje (1-5)
 * de un criterio concreto de la evaluación (PUNTUALIDAD, ATENCION_CLIENTE, …,
 * EXACTITUD_CAJA para cajeros). El promedio de criterios alimenta el puntaje global.
 */
public class DetalleEvaluacion {

    private int id;
    private int idEvaluacion;
    private String criterio;
    private int puntaje; // 1-5

    public DetalleEvaluacion() { }

    public int getId() { return id; }
    public int getIdEvaluacion() { return idEvaluacion; }
    public String getCriterio() { return criterio; }
    public int getPuntaje() { return puntaje; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdEvaluacion(int idEvaluacion) {
        if (idEvaluacion <= 0) throw new IllegalArgumentException("ID de evaluación inválido.");
        this.idEvaluacion = idEvaluacion;
    }
    public void setCriterio(String criterio) {
        if (criterio == null || criterio.isBlank())
            throw new IllegalArgumentException("El criterio no puede estar vacío.");
        if (criterio.trim().length() > 40)
            throw new IllegalArgumentException("El criterio no puede superar 40 caracteres.");
        this.criterio = criterio.trim().toUpperCase();
    }
    public void setPuntaje(int puntaje) {
        if (puntaje < 1 || puntaje > 5)
            throw new IllegalArgumentException("El puntaje del criterio debe estar entre 1 y 5.");
        this.puntaje = puntaje;
    }
}

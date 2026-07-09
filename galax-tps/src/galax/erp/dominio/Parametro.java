package galax.erp.dominio;

/**
 * Parametro (ERP) — espejo de la tabla 'parametro'. Configuración clave/valor
 * (umbral de aprobación de OC, tasa de puntos, ventana de segmentación, etc.).
 */
public class Parametro {

    private String clave;
    private String valor;
    private String descripcion; // opcional

    public Parametro() { }

    public String getClave() { return clave; }
    public String getValor() { return valor; }
    public String getDescripcion() { return descripcion; }

    public void setClave(String clave) {
        if (clave == null || clave.isBlank())
            throw new IllegalArgumentException("La clave no puede estar vacía.");
        if (clave.trim().length() > 40)
            throw new IllegalArgumentException("La clave no puede superar 40 caracteres.");
        this.clave = clave.trim();
    }
    public void setValor(String valor) {
        if (valor == null || valor.isBlank())
            throw new IllegalArgumentException("El valor no puede estar vacío.");
        if (valor.length() > 300)
            throw new IllegalArgumentException("El valor no puede superar 300 caracteres.");
        this.valor = valor;
    }
    public void setDescripcion(String descripcion) {
        if (descripcion != null && descripcion.length() > 160)
            throw new IllegalArgumentException("La descripción no puede superar 160 caracteres.");
        this.descripcion = descripcion;
    }
}

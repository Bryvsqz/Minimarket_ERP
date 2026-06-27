package galax.erp.dominio;

/**
 * Categoria (ERP) — espejo de la tabla 'categoria'. Reemplaza los 8 valores fijos
 * del TPS por un catálogo administrable (usado por producto, FIN-01, promociones).
 */
public class Categoria {

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private int id;
    private String nombre;
    private String estado;

    public Categoria() { this.estado = ESTADO_ACTIVO; }

    public int getId() { return id; }
    public String getNombre() { return nombre; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setNombre(String nombre) {
        if (nombre == null || nombre.isBlank())
            throw new IllegalArgumentException("El nombre de categoría no puede estar vacío.");
        if (nombre.trim().length() > 40)
            throw new IllegalArgumentException("El nombre no puede superar 40 caracteres.");
        this.nombre = nombre.trim().toUpperCase();
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO))
            throw new IllegalArgumentException("Estado de categoría inválido.");
        this.estado = e;
    }
}

package galax.erp.dominio;

import java.time.LocalDateTime;

/**
 * Usuario (ERP) — cuenta de acceso al sistema. Espejo de la tabla 'usuario'.
 *
 * Diferencias con el Usuario del TPS:
 *   - El ERP admite un tercer rol: GERENTE (supervisión y aprobaciones).
 *   - id_admin_creador es nullable (Integer): el centinela 0 del TPS, que marcaba
 *     "usuario semilla sin creador", se traduce a NULL en la BD (FK auto-referenciada).
 *
 * La persona física (datos laborales) NO vive aquí: eso es la entidad Empleado.
 */
public class Usuario {

    public static final String ROL_CAJERO        = "CAJERO";
    public static final String ROL_ADMINISTRADOR = "ADMINISTRADOR";
    public static final String ROL_GERENTE       = "GERENTE";

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private int id;
    private String usuario;
    private String passwordHash;
    private String rol;
    private String estado;
    private LocalDateTime fechaCreacion;
    private Integer idAdminCreador; // NULL = sin creador (usuario semilla)

    public Usuario() {
        this.estado = ESTADO_ACTIVO;
        this.fechaCreacion = LocalDateTime.now();
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getUsuario() { return usuario; }
    public String getPasswordHash() { return passwordHash; }
    public String getRol() { return rol; }
    public String getEstado() { return estado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public Integer getIdAdminCreador() { return idAdminCreador; }

    // ========== HELPERS DE ROL/ESTADO (para ruteo y RBAC) ==========
    public boolean esCajero()        { return ROL_CAJERO.equals(rol); }
    public boolean esAdministrador() { return ROL_ADMINISTRADOR.equals(rol); }
    public boolean esGerente()       { return ROL_GERENTE.equals(rol); }
    /** Capacidad de administración: el Gerente es superconjunto del Administrador. */
    public boolean tieneCapacidadAdmin() { return esAdministrador() || esGerente(); }
    public boolean estaActivo()      { return ESTADO_ACTIVO.equals(estado); }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }

    public void setUsuario(String usuario) {
        if (usuario == null || usuario.isBlank())
            throw new IllegalArgumentException("El nombre de usuario no puede estar vacío.");
        String u = usuario.trim();
        if (u.length() < 3 || u.length() > 20)
            throw new IllegalArgumentException("El nombre de usuario debe tener entre 3 y 20 caracteres.");
        this.usuario = u;
    }

    public void setPasswordHash(String hash) {
        // El esquema exige CHAR(64): SHA-256 en hexadecimal.
        if (hash == null || hash.length() != 64)
            throw new IllegalArgumentException("El hash de contraseña debe ser SHA-256 (64 caracteres hex).");
        this.passwordHash = hash;
    }

    public void setRol(String rol) {
        if (rol == null) throw new IllegalArgumentException("El rol no puede ser nulo.");
        String r = rol.toUpperCase().trim();
        if (!r.equals(ROL_CAJERO) && !r.equals(ROL_ADMINISTRADOR) && !r.equals(ROL_GERENTE))
            throw new IllegalArgumentException("Rol inválido: " + rol + ". Use CAJERO, ADMINISTRADOR o GERENTE.");
        this.rol = r;
    }

    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO))
            throw new IllegalArgumentException("Estado inválido. Use ACTIVO o INACTIVO.");
        this.estado = e;
    }

    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public void setIdAdminCreador(Integer idAdminCreador) {
        if (idAdminCreador != null && idAdminCreador <= 0)
            throw new IllegalArgumentException("El ID del admin creador debe ser positivo o nulo.");
        this.idAdminCreador = idAdminCreador;
    }

    @Override
    public String toString() { return usuario + " (" + rol + ")"; }
}

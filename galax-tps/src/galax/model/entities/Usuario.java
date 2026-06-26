package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Usuario - Entidad que representa un operador del sistema TPS Galax.
 *
 * Hay dos roles definidos en el sistema:
 *   - CAJERO: opera la caja, ejecuta ventas. Acceso solo al módulo POS.
 *   - ADMINISTRADOR: control total, supervisión, configuración, reportes.
 *
 * La contraseña NUNCA se guarda en texto plano: en la propiedad
 * passwordHash siempre va el SHA-256 hasheado con sal.
 *
 * Validaciones aplicadas en los setters:
 *   - usuario: alfanumérico 3-20 caracteres
 *   - rol: solo CAJERO o ADMINISTRADOR
 *   - estado: ACTIVO o INACTIVO
 */
public class Usuario {

    public static final String ROL_CAJERO        = "CAJERO";
    public static final String ROL_ADMINISTRADOR = "ADMINISTRADOR";

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private String usuario;
    private String passwordHash;
    private String rol;
    private String estado;
    private LocalDateTime fechaCreacion;
    private int adminCreadorId; // ID del administrador que lo creó (0 si es seed)

    public Usuario() {
        this.estado = ESTADO_ACTIVO;
        this.fechaCreacion = LocalDateTime.now();
    }

    public Usuario(int id, String usuario, String passwordHash, String rol,
                   String estado, LocalDateTime fechaCreacion, int adminCreadorId) {
        setId(id);
        setUsuario(usuario);
        setPasswordHash(passwordHash);
        setRol(rol);
        setEstado(estado);
        this.fechaCreacion = fechaCreacion;
        this.adminCreadorId = adminCreadorId;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getUsuario() { return usuario; }
    public String getPasswordHash() { return passwordHash; }
    public String getRol() { return rol; }
    public String getEstado() { return estado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public int getAdminCreadorId() { return adminCreadorId; }

    public boolean esCajero() { return ROL_CAJERO.equals(rol); }
    public boolean esAdministrador() { return ROL_ADMINISTRADOR.equals(rol); }
    public boolean estaActivo() { return ESTADO_ACTIVO.equals(estado); }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }

    public void setUsuario(String usuario) {
        Validator.exigirUsuarioValido(usuario);
        this.usuario = usuario.trim();
    }

    public void setPasswordHash(String hash) {
        // El hash SHA-256 hex tiene 64 caracteres. Validamos forma básica
        // para evitar que se guarde una contraseña en texto plano por error.
        Validator.exigirNoVacio(hash, "passwordHash");
        if (hash.length() != 64) {
            throw new IllegalArgumentException(
                "El hash de contraseña debe ser SHA-256 (64 caracteres hex)."
            );
        }
        this.passwordHash = hash;
    }

    public void setRol(String rol) {
        Validator.exigirNoVacio(rol, "rol");
        String r = rol.toUpperCase().trim();
        if (!r.equals(ROL_CAJERO) && !r.equals(ROL_ADMINISTRADOR)) {
            throw new IllegalArgumentException(
                "Rol inválido. Use 'CAJERO' o 'ADMINISTRADOR'."
            );
        }
        this.rol = r;
    }

    public void setEstado(String estado) {
        Validator.exigirNoVacio(estado, "estado");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO)) {
            throw new IllegalArgumentException(
                "Estado inválido. Use 'ACTIVO' o 'INACTIVO'."
            );
        }
        this.estado = e;
    }

    public void setFechaCreacion(LocalDateTime fechaCreacion) {
        this.fechaCreacion = fechaCreacion;
    }

    public void setAdminCreadorId(int adminCreadorId) {
        if (adminCreadorId < 0) throw new IllegalArgumentException("ID inválido.");
        this.adminCreadorId = adminCreadorId;
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Convierte la entidad en una línea CSV para el archivo usuarios.txt.
     * Formato: ID|usuario|passwordHash|rol|estado|fechaCreacion|adminCreadorId
     */
    public String aLineaCSV() {
        return id + "|" + usuario + "|" + passwordHash + "|" + rol + "|"
                + estado + "|" + fechaCreacion.format(FMT) + "|" + adminCreadorId;
    }

    /**
     * Reconstruye una entidad Usuario a partir de una línea del archivo CSV.
     */
    public static Usuario desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 7) {
            throw new IllegalArgumentException("Línea de usuario malformada: " + linea);
        }
        Usuario u = new Usuario();
        u.setId(Integer.parseInt(c[0]));
        u.setUsuario(c[1]);
        u.setPasswordHash(c[2]);
        u.setRol(c[3]);
        u.setEstado(c[4]);
        u.setFechaCreacion(LocalDateTime.parse(c[5], FMT));
        u.setAdminCreadorId(Integer.parseInt(c[6]));
        return u;
    }

    @Override
    public String toString() {
        return usuario + " (" + rol + ")";
    }
}

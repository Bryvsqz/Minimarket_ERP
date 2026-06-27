package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Empleado (ERP) — espejo de la tabla 'empleado' (RF-RH-01). Es la PERSONA / dato
 * laboral, separada de la cuenta de acceso (Usuario): un empleado se vincula a lo
 * sumo con un usuario (id_usuario nullable, relación 1:0..1).
 */
public class Empleado {

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private int id;
    private String dni;
    private String nombres;
    private String apellidos;
    private String cargo;
    private String tipoContrato;
    private LocalDate fechaIngreso;
    private BigDecimal remuneracionBase;
    private String estado;
    private Integer idUsuario;  // nullable: empleado sin cuenta de acceso

    public Empleado() { this.estado = ESTADO_ACTIVO; }

    public int getId() { return id; }
    public String getDni() { return dni; }
    public String getNombres() { return nombres; }
    public String getApellidos() { return apellidos; }
    public String getCargo() { return cargo; }
    public String getTipoContrato() { return tipoContrato; }
    public LocalDate getFechaIngreso() { return fechaIngreso; }
    public BigDecimal getRemuneracionBase() { return remuneracionBase; }
    public String getEstado() { return estado; }
    public Integer getIdUsuario() { return idUsuario; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setDni(String dni) {
        if (dni == null || !dni.trim().matches("^[0-9]{8}$"))
            throw new IllegalArgumentException("El DNI debe tener exactamente 8 dígitos.");
        this.dni = dni.trim();
    }
    public void setNombres(String nombres) {
        if (nombres == null || nombres.isBlank())
            throw new IllegalArgumentException("Los nombres no pueden estar vacíos.");
        if (nombres.trim().length() > 80)
            throw new IllegalArgumentException("Los nombres no pueden superar 80 caracteres.");
        this.nombres = nombres.trim();
    }
    public void setApellidos(String apellidos) {
        if (apellidos == null || apellidos.isBlank())
            throw new IllegalArgumentException("Los apellidos no pueden estar vacíos.");
        if (apellidos.trim().length() > 80)
            throw new IllegalArgumentException("Los apellidos no pueden superar 80 caracteres.");
        this.apellidos = apellidos.trim();
    }
    public void setCargo(String cargo) {
        if (cargo == null || cargo.isBlank())
            throw new IllegalArgumentException("El cargo no puede estar vacío.");
        if (cargo.trim().length() > 40)
            throw new IllegalArgumentException("El cargo no puede superar 40 caracteres.");
        this.cargo = cargo.trim();
    }
    public void setTipoContrato(String tipoContrato) {
        if (tipoContrato == null || tipoContrato.isBlank())
            throw new IllegalArgumentException("El tipo de contrato no puede estar vacío.");
        if (tipoContrato.trim().length() > 30)
            throw new IllegalArgumentException("El tipo de contrato no puede superar 30 caracteres.");
        this.tipoContrato = tipoContrato.trim();
    }
    public void setFechaIngreso(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha de ingreso es obligatoria.");
        this.fechaIngreso = f;
    }
    public void setRemuneracionBase(BigDecimal r) {
        if (r == null || r.signum() < 0)
            throw new IllegalArgumentException("La remuneración base no puede ser negativa.");
        this.remuneracionBase = r;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO))
            throw new IllegalArgumentException("Estado de empleado inválido.");
        this.estado = e;
    }
    public void setIdUsuario(Integer idUsuario) {
        if (idUsuario != null && idUsuario <= 0) throw new IllegalArgumentException("ID de usuario inválido.");
        this.idUsuario = idUsuario;
    }
}

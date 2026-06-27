package galax.erp.dominio;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Asistencia (ERP) — espejo de la tabla 'asistencia' (RF-RH-02). Marca de
 * entrada/salida por empleado y día. Independiente del turno de caja.
 */
public class Asistencia {

    public static final String PRESENTE = "PRESENTE";
    public static final String TARDANZA = "TARDANZA";
    public static final String AUSENTE  = "AUSENTE";

    private int id;
    private int idEmpleado;
    private LocalDate fecha;
    private LocalTime horaEntrada;  // nullable
    private LocalTime horaSalida;   // nullable
    private String estado;

    public Asistencia() { this.estado = PRESENTE; }

    public int getId() { return id; }
    public int getIdEmpleado() { return idEmpleado; }
    public LocalDate getFecha() { return fecha; }
    public LocalTime getHoraEntrada() { return horaEntrada; }
    public LocalTime getHoraSalida() { return horaSalida; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdEmpleado(int idEmpleado) {
        if (idEmpleado <= 0) throw new IllegalArgumentException("ID de empleado inválido.");
        this.idEmpleado = idEmpleado;
    }
    public void setFecha(LocalDate f) {
        if (f == null) throw new IllegalArgumentException("La fecha es obligatoria.");
        this.fecha = f;
    }
    public void setHoraEntrada(LocalTime h) { this.horaEntrada = h; }
    public void setHoraSalida(LocalTime h) { this.horaSalida = h; }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(PRESENTE) && !e.equals(TARDANZA) && !e.equals(AUSENTE))
            throw new IllegalArgumentException("Estado de asistencia inválido: " + estado);
        this.estado = e;
    }
}

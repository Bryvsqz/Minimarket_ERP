package galax.model.entities;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Cliente - Entidad que representa a un cliente del minimarket.
 * Cada cliente tiene un DNI único (8 dígitos). El nombre se registra
 * la primera vez que el cliente realiza una compra.
 */
public class Cliente {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private String dni;
    private String nombresApellidos;
    private LocalDateTime fechaRegistro;

    public Cliente() {
        this.fechaRegistro = LocalDateTime.now();
    }

    public Cliente(int id, String dni, String nombresApellidos, LocalDateTime fechaRegistro) {
        this.id = id;
        this.dni = dni;
        this.nombresApellidos = nombresApellidos;
        this.fechaRegistro = fechaRegistro;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getDni() { return dni; }
    public String getNombresApellidos() { return nombresApellidos; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }

    // ========== SETTERS ==========
    public void setId(int id) { this.id = id; }
    public void setDni(String dni) { this.dni = dni; }
    public void setNombresApellidos(String nombresApellidos) { this.nombresApellidos = nombresApellidos; }
    public void setFechaRegistro(LocalDateTime fechaRegistro) { this.fechaRegistro = fechaRegistro; }

    // ========== SERIALIZACIÓN CSV ==========

    /** Formato: ID|DNI|NombresApellidos|FechaRegistro */
    public String aLineaCSV() {
        return id + "|" + dni + "|" + nombresApellidos + "|" + fechaRegistro.format(FMT);
    }

    public static Cliente desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 4) throw new IllegalArgumentException("Línea de cliente malformada: " + linea);
        Cliente cl = new Cliente();
        cl.setId(Integer.parseInt(c[0]));
        cl.setDni(c[1]);
        cl.setNombresApellidos(c[2]);
        cl.setFechaRegistro(LocalDateTime.parse(c[3], FMT));
        return cl;
    }
}

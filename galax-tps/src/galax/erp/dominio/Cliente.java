package galax.erp.dominio;

import java.time.LocalDateTime;

/**
 * Cliente (ERP) — espejo de la tabla 'cliente'. Añade sobre el TPS:
 *   - saldo_puntos: fidelización (RF-VEN-01). Arranca en 0 al migrar.
 *   - segmento: NUEVO / RECURRENTE / PREFERENTE (RF-VEN-03). Arranca en NUEVO.
 * El DNI ahora se valida (8 dígitos) tanto aquí como con un CHECK en la BD.
 */
public class Cliente {

    public static final String SEG_NUEVO      = "NUEVO";
    public static final String SEG_RECURRENTE = "RECURRENTE";
    public static final String SEG_PREFERENTE = "PREFERENTE";

    private int id;
    private String dni;
    private String nombresApellidos;
    private LocalDateTime fechaRegistro;
    private int saldoPuntos;
    private String segmento;

    public Cliente() {
        this.fechaRegistro = LocalDateTime.now();
        this.saldoPuntos = 0;
        this.segmento = SEG_NUEVO;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getDni() { return dni; }
    public String getNombresApellidos() { return nombresApellidos; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public int getSaldoPuntos() { return saldoPuntos; }
    public String getSegmento() { return segmento; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }

    public void setDni(String dni) {
        // El esquema permite DNI nulo (UNIQUE), pero si viene debe ser 8 dígitos.
        if (dni != null && !dni.isBlank() && !dni.trim().matches("^[0-9]{8}$"))
            throw new IllegalArgumentException("El DNI debe tener exactamente 8 dígitos.");
        this.dni = (dni == null || dni.isBlank()) ? null : dni.trim();
    }

    public void setNombresApellidos(String n) {
        if (n == null || n.isBlank())
            throw new IllegalArgumentException("El nombre del cliente no puede estar vacío.");
        this.nombresApellidos = n.trim();
    }

    public void setFechaRegistro(LocalDateTime f) { this.fechaRegistro = f; }

    public void setSaldoPuntos(int saldoPuntos) {
        if (saldoPuntos < 0) throw new IllegalArgumentException("El saldo de puntos no puede ser negativo.");
        this.saldoPuntos = saldoPuntos;
    }

    public void setSegmento(String segmento) {
        if (segmento == null) throw new IllegalArgumentException("El segmento no puede ser nulo.");
        String s = segmento.toUpperCase().trim();
        if (!s.equals(SEG_NUEVO) && !s.equals(SEG_RECURRENTE) && !s.equals(SEG_PREFERENTE))
            throw new IllegalArgumentException("Segmento inválido: " + segmento);
        this.segmento = s;
    }
}

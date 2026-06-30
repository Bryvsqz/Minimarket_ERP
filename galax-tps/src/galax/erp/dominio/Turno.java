package galax.erp.dominio;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Turno (ERP) — espejo de la tabla 'turno'. Turno de caja desde su apertura
 * hasta su cierre/arqueo. Mapea 1:1 con el Turno del TPS, con los montos en
 * BigDecimal y los usuarios de cierre/contado/diferencia como nullables
 * (un turno ABIERTO aún no tiene cierre).
 */
public class Turno {

    public static final String ESTADO_ABIERTO        = "ABIERTO";
    public static final String ESTADO_CERRADO        = "CERRADO";
    public static final String ESTADO_CON_DIFERENCIA = "CON_DIFERENCIA";

    private int id;
    private LocalDateTime fechaApertura;
    private LocalDateTime fechaCierre;          // NULL mientras está ABIERTO
    private int idUsuarioApertura;
    private Integer idUsuarioCierre;            // NULL mientras está ABIERTO
    private BigDecimal totalEfectivoCalc;
    private BigDecimal totalDigitalCalc;
    private BigDecimal totalEfectivoContado;    // NULL hasta el arqueo
    private BigDecimal diferencia;              // NULL hasta el arqueo
    private int numVentas;
    private String estado;
    private String observaciones;               // opcional

    public Turno() {
        this.fechaApertura = LocalDateTime.now();
        this.estado = ESTADO_ABIERTO;
        this.totalEfectivoCalc = BigDecimal.ZERO;
        this.totalDigitalCalc = BigDecimal.ZERO;
        this.numVentas = 0;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public LocalDateTime getFechaApertura() { return fechaApertura; }
    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public int getIdUsuarioApertura() { return idUsuarioApertura; }
    public Integer getIdUsuarioCierre() { return idUsuarioCierre; }
    public BigDecimal getTotalEfectivoCalc() { return totalEfectivoCalc; }
    public BigDecimal getTotalDigitalCalc() { return totalDigitalCalc; }
    public BigDecimal getTotalEfectivoContado() { return totalEfectivoContado; }
    public BigDecimal getDiferencia() { return diferencia; }
    public int getNumVentas() { return numVentas; }
    public String getEstado() { return estado; }
    public String getObservaciones() { return observaciones; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setFechaApertura(LocalDateTime f) { this.fechaApertura = f; }
    public void setFechaCierre(LocalDateTime f) { this.fechaCierre = f; }

    public void setIdUsuarioApertura(int id) {
        if (id <= 0) throw new IllegalArgumentException("El usuario de apertura es obligatorio.");
        this.idUsuarioApertura = id;
    }
    public void setIdUsuarioCierre(Integer id) {
        if (id != null && id <= 0) throw new IllegalArgumentException("ID de usuario de cierre inválido.");
        this.idUsuarioCierre = id;
    }
    // Son NETOS (ventas − reembolsos del método): pueden ser negativos si en el turno
    // se reembolsó más de lo vendido por ese medio. La BD no los restringe a >= 0.
    public void setTotalEfectivoCalc(BigDecimal v) {
        if (v == null) throw new IllegalArgumentException("El total efectivo calculado no puede ser nulo.");
        this.totalEfectivoCalc = v;
    }
    public void setTotalDigitalCalc(BigDecimal v) {
        if (v == null) throw new IllegalArgumentException("El total digital calculado no puede ser nulo.");
        this.totalDigitalCalc = v;
    }
    public void setTotalEfectivoContado(BigDecimal v) { this.totalEfectivoContado = v; } // nullable
    public void setDiferencia(BigDecimal v) { this.diferencia = v; }                     // nullable, puede ser negativa
    public void setNumVentas(int n) {
        if (n < 0) throw new IllegalArgumentException("El número de ventas no puede ser negativo.");
        this.numVentas = n;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ABIERTO) && !e.equals(ESTADO_CERRADO) && !e.equals(ESTADO_CON_DIFERENCIA))
            throw new IllegalArgumentException("Estado de turno inválido: " + estado);
        this.estado = e;
    }
    public void setObservaciones(String o) { this.observaciones = o; } // nullable
}

package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Turno - Representa un turno de caja desde su apertura hasta su cierre.
 *
 * Necesario para HU-GALAX-14 (cierre y arqueo de caja) y HU-GALAX-16
 * (consulta de historial por turno).
 *
 * Estados:
 *   ABIERTO       : el turno está en curso, se pueden registrar ventas
 *   CERRADO       : el administrador ya hizo el arqueo, no admite cambios
 *   CON_DIFERENCIA: el arqueo detectó descuadre entre efectivo y sistema
 *
 * Para mantener simple la primera versión, el sistema mantiene un único
 * turno activo a la vez (el más reciente). Cada cobro nuevo se asocia
 * al turno abierto vigente. Si no hay turno abierto al cobrar, se crea
 * uno automáticamente.
 */
public class Turno {

    public static final String ESTADO_ABIERTO        = "ABIERTO";
    public static final String ESTADO_CERRADO        = "CERRADO";
    public static final String ESTADO_CON_DIFERENCIA = "CON_DIFERENCIA";

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private LocalDateTime fechaApertura;
    private LocalDateTime fechaCierre;
    private int idAdminApertura;
    private int idAdminCierre;
    private double totalEfectivoCalculado;  // suma de ventas en efectivo del turno (lo que dice el sistema)
    private double totalDigitalCalculado;   // suma de ventas Yape/Plin del turno
    private double totalEfectivoContado;    // lo que el admin contó físicamente
    private double diferencia;              // contado - calculado
    private int numeroVentas;
    private String estado;
    private String observaciones;

    public Turno() {
        this.fechaApertura = LocalDateTime.now();
        this.estado = ESTADO_ABIERTO;
        this.observaciones = "";
    }

    public Turno(int id, LocalDateTime fechaApertura, LocalDateTime fechaCierre,
                 int idAdminApertura, int idAdminCierre,
                 double totalEfectivoCalculado, double totalDigitalCalculado,
                 double totalEfectivoContado, double diferencia,
                 int numeroVentas, String estado, String observaciones) {
        setId(id);
        this.fechaApertura = fechaApertura;
        this.fechaCierre = fechaCierre;
        this.idAdminApertura = idAdminApertura;
        this.idAdminCierre = idAdminCierre;
        this.totalEfectivoCalculado = totalEfectivoCalculado;
        this.totalDigitalCalculado = totalDigitalCalculado;
        this.totalEfectivoContado = totalEfectivoContado;
        this.diferencia = diferencia;
        this.numeroVentas = numeroVentas;
        setEstado(estado);
        this.observaciones = observaciones == null ? "" : observaciones;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public LocalDateTime getFechaApertura() { return fechaApertura; }
    public LocalDateTime getFechaCierre() { return fechaCierre; }
    public int getIdAdminApertura() { return idAdminApertura; }
    public int getIdAdminCierre() { return idAdminCierre; }
    public double getTotalEfectivoCalculado() { return totalEfectivoCalculado; }
    public double getTotalDigitalCalculado() { return totalDigitalCalculado; }
    public double getTotalEfectivoContado() { return totalEfectivoContado; }
    public double getDiferencia() { return diferencia; }
    public int getNumeroVentas() { return numeroVentas; }
    public String getEstado() { return estado; }
    public String getObservaciones() { return observaciones; }

    public boolean estaAbierto() { return ESTADO_ABIERTO.equals(estado); }
    public boolean estaCerrado() { return ESTADO_CERRADO.equals(estado) || ESTADO_CON_DIFERENCIA.equals(estado); }
    public double getTotalCalculado() { return totalEfectivoCalculado + totalDigitalCalculado; }

    // ========== SETTERS ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }
    public void setFechaApertura(LocalDateTime f) { this.fechaApertura = f; }
    public void setFechaCierre(LocalDateTime f) { this.fechaCierre = f; }
    public void setIdAdminApertura(int id) { this.idAdminApertura = id; }
    public void setIdAdminCierre(int id) { this.idAdminCierre = id; }
    public void setTotalEfectivoCalculado(double v) {
        if (v < 0) throw new IllegalArgumentException("Total efectivo calculado no puede ser negativo.");
        this.totalEfectivoCalculado = v;
    }
    public void setTotalDigitalCalculado(double v) {
        if (v < 0) throw new IllegalArgumentException("Total digital calculado no puede ser negativo.");
        this.totalDigitalCalculado = v;
    }
    public void setTotalEfectivoContado(double v) {
        if (v < 0) throw new IllegalArgumentException("Efectivo contado no puede ser negativo.");
        this.totalEfectivoContado = v;
    }
    public void setDiferencia(double d) { this.diferencia = d; }
    public void setNumeroVentas(int n) {
        if (n < 0) throw new IllegalArgumentException("Número de ventas no puede ser negativo.");
        this.numeroVentas = n;
    }
    public void setEstado(String estado) {
        Validator.exigirNoVacio(estado, "estado");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ABIERTO) && !e.equals(ESTADO_CERRADO) && !e.equals(ESTADO_CON_DIFERENCIA)) {
            throw new IllegalArgumentException("Estado de turno inválido.");
        }
        this.estado = e;
    }
    public void setObservaciones(String o) { this.observaciones = o == null ? "" : o; }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|fechaApertura|fechaCierre|idAdminApertura|idAdminCierre|totEfectCalc|totDigitCalc|totEfectContado|diferencia|numVentas|estado|observaciones
     */
    public String aLineaCSV() {
        String cierre = fechaCierre == null ? "" : fechaCierre.format(FMT);
        return id + "|" + fechaApertura.format(FMT) + "|" + cierre + "|"
                + idAdminApertura + "|" + idAdminCierre + "|"
                + totalEfectivoCalculado + "|" + totalDigitalCalculado + "|"
                + totalEfectivoContado + "|" + diferencia + "|"
                + numeroVentas + "|" + estado + "|" + observaciones;
    }

    public static Turno desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 12) {
            throw new IllegalArgumentException("Línea de Turno malformada: " + linea);
        }
        Turno t = new Turno();
        t.setId(Integer.parseInt(c[0]));
        t.setFechaApertura(LocalDateTime.parse(c[1], FMT));
        t.setFechaCierre(c[2].isEmpty() ? null : LocalDateTime.parse(c[2], FMT));
        t.setIdAdminApertura(Integer.parseInt(c[3]));
        t.setIdAdminCierre(Integer.parseInt(c[4]));
        t.setTotalEfectivoCalculado(Double.parseDouble(c[5]));
        t.setTotalDigitalCalculado(Double.parseDouble(c[6]));
        t.setTotalEfectivoContado(Double.parseDouble(c[7]));
        t.setDiferencia(Double.parseDouble(c[8]));
        t.setNumeroVentas(Integer.parseInt(c[9]));
        t.setEstado(c[10]);
        t.setObservaciones(c[11]);
        return t;
    }
}

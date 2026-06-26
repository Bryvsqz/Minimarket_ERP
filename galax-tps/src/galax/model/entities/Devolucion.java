package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Devolucion - Registro de devolución de un producto vendido (HU-GALAX-19).
 *
 * Cada devolución queda asociada al ticket original (correlativo) y a
 * la venta original (ID) para mantener la trazabilidad exigida por
 * el escenario 1 de la historia.
 *
 * Tipos de resolución:
 *   REEMBOLSO : el cliente recibe su dinero de vuelta
 *   CAMBIO    : el cliente recibe otro producto en su lugar
 *
 * La devolución NO es editable después de creada: si hubo un error,
 * se registra otra operación correctiva. Esto mantiene la integridad
 * de la auditoría.
 */
public class Devolucion {

    public static final String TIPO_REEMBOLSO = "REEMBOLSO";
    public static final String TIPO_CAMBIO    = "CAMBIO";

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private int id;
    private int idVentaOriginal;
    private String correlativoTicket;
    private int idProducto;
    private String nombreProducto;
    private int cantidad;
    private double montoDevolver;
    private String tipoResolucion;
    private String motivo;
    private int idAdminAutoriza;
    private String nombreAdmin;
    private LocalDateTime fechaHora;

    public Devolucion() {
        this.fechaHora = LocalDateTime.now();
        this.tipoResolucion = TIPO_REEMBOLSO;
    }

    public Devolucion(int id, int idVentaOriginal, String correlativoTicket,
                      int idProducto, String nombreProducto, int cantidad,
                      double montoDevolver, String tipoResolucion, String motivo,
                      int idAdminAutoriza, String nombreAdmin, LocalDateTime fechaHora) {
        setId(id);
        setIdVentaOriginal(idVentaOriginal);
        setCorrelativoTicket(correlativoTicket);
        setIdProducto(idProducto);
        setNombreProducto(nombreProducto);
        setCantidad(cantidad);
        setMontoDevolver(montoDevolver);
        setTipoResolucion(tipoResolucion);
        setMotivo(motivo);
        setIdAdminAutoriza(idAdminAutoriza);
        setNombreAdmin(nombreAdmin);
        this.fechaHora = fechaHora;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public int getIdVentaOriginal() { return idVentaOriginal; }
    public String getCorrelativoTicket() { return correlativoTicket; }
    public int getIdProducto() { return idProducto; }
    public String getNombreProducto() { return nombreProducto; }
    public int getCantidad() { return cantidad; }
    public double getMontoDevolver() { return montoDevolver; }
    public String getTipoResolucion() { return tipoResolucion; }
    public String getMotivo() { return motivo; }
    public int getIdAdminAutoriza() { return idAdminAutoriza; }
    public String getNombreAdmin() { return nombreAdmin; }
    public LocalDateTime getFechaHora() { return fechaHora; }

    // ========== SETTERS CON VALIDACIONES ==========
    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }
    public void setIdVentaOriginal(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de venta original inválido.");
        this.idVentaOriginal = id;
    }
    public void setCorrelativoTicket(String c) {
        Validator.exigirNoVacio(c, "correlativo del ticket");
        this.correlativoTicket = c;
    }
    public void setIdProducto(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de producto inválido.");
        this.idProducto = id;
    }
    public void setNombreProducto(String n) {
        Validator.exigirNoVacio(n, "nombre de producto");
        this.nombreProducto = n;
    }
    public void setCantidad(int c) {
        Validator.exigirPositivo(c, "cantidad a devolver");
        this.cantidad = c;
    }
    public void setMontoDevolver(double m) {
        if (m < 0) throw new IllegalArgumentException("Monto a devolver no puede ser negativo.");
        this.montoDevolver = m;
    }
    public void setTipoResolucion(String tipo) {
        Validator.exigirNoVacio(tipo, "tipo de resolución");
        String t = tipo.toUpperCase().trim();
        if (!t.equals(TIPO_REEMBOLSO) && !t.equals(TIPO_CAMBIO)) {
            throw new IllegalArgumentException("Tipo de resolución inválido.");
        }
        this.tipoResolucion = t;
    }
    public void setMotivo(String motivo) {
        this.motivo = motivo == null ? "" : motivo;
    }
    public void setIdAdminAutoriza(int id) {
        if (id <= 0) throw new IllegalArgumentException("ID de administrador inválido.");
        this.idAdminAutoriza = id;
    }
    public void setNombreAdmin(String n) {
        Validator.exigirNoVacio(n, "nombre del administrador");
        this.nombreAdmin = n;
    }
    public void setFechaHora(LocalDateTime f) { this.fechaHora = f; }

    // ========== SERIALIZACIÓN CSV ==========
    /**
     * Formato: ID|idVentaOriginal|correlativoTicket|idProducto|nombreProducto|cantidad|montoDevolver|tipoResolucion|motivo|idAdmin|nombreAdmin|fechaHora
     */
    public String aLineaCSV() {
        return id + "|" + idVentaOriginal + "|" + correlativoTicket + "|"
                + idProducto + "|" + nombreProducto + "|" + cantidad + "|"
                + montoDevolver + "|" + tipoResolucion + "|" + motivo + "|"
                + idAdminAutoriza + "|" + nombreAdmin + "|" + fechaHora.format(FMT);
    }

    public static Devolucion desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 12) {
            throw new IllegalArgumentException("Línea de Devolucion malformada: " + linea);
        }
        Devolucion d = new Devolucion();
        d.setId(Integer.parseInt(c[0]));
        d.setIdVentaOriginal(Integer.parseInt(c[1]));
        d.setCorrelativoTicket(c[2]);
        d.setIdProducto(Integer.parseInt(c[3]));
        d.setNombreProducto(c[4]);
        d.setCantidad(Integer.parseInt(c[5]));
        d.setMontoDevolver(Double.parseDouble(c[6]));
        d.setTipoResolucion(c[7]);
        d.setMotivo(c[8]);
        d.setIdAdminAutoriza(Integer.parseInt(c[9]));
        d.setNombreAdmin(c[10]);
        d.setFechaHora(LocalDateTime.parse(c[11], FMT));
        return d;
    }
}

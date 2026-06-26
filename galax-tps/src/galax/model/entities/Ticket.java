package galax.model.entities;

import galax.util.Validator;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Ticket - Comprobante de venta numerado emitido al confirmarse el pago.
 *
 * Cubre HU-07 (emisión de ticket) y HU-20 (solicitud y reimpresión).
 *
 * El correlativo es un identificador único e incremental por sede:
 *   GLX-000001, GLX-000002, ...
 *
 * Se guarda independiente de la venta porque un ticket puede ser
 * reimpreso (marcado como COPIA en HU-20 esc.2) o quedar pendiente
 * de impresión si la impresora falla (HU-07 esc.3).
 */
public class Ticket {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    public static final String PREFIJO_CORRELATIVO = "GLX-";

    private int id;
    private String correlativo;
    private int idVenta;
    private LocalDateTime fechaHora;
    private double totalCobrado;
    private double montoPagado;
    private double vuelto;
    private boolean impreso;

    public Ticket() {
        this.fechaHora = LocalDateTime.now();
        this.impreso = false;
    }

    public Ticket(int id, String correlativo, int idVenta, LocalDateTime fechaHora,
                  double totalCobrado, double montoPagado, double vuelto, boolean impreso) {
        setId(id);
        setCorrelativo(correlativo);
        setIdVenta(idVenta);
        this.fechaHora = fechaHora;
        setTotalCobrado(totalCobrado);
        setMontoPagado(montoPagado);
        setVuelto(vuelto);
        this.impreso = impreso;
    }

    // ========== GETTERS ==========
    public int getId() { return id; }
    public String getCorrelativo() { return correlativo; }
    public int getIdVenta() { return idVenta; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public double getTotalCobrado() { return totalCobrado; }
    public double getMontoPagado() { return montoPagado; }
    public double getVuelto() { return vuelto; }
    public boolean fueImpreso() { return impreso; }

    // ========== SETTERS CON VALIDACIONES ==========

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("ID inválido.");
        this.id = id;
    }

    public void setCorrelativo(String correlativo) {
        Validator.exigirNoVacio(correlativo, "correlativo");
        this.correlativo = correlativo;
    }

    public void setIdVenta(int idVenta) {
        if (idVenta <= 0) throw new IllegalArgumentException("ID de venta inválido.");
        this.idVenta = idVenta;
    }

    public void setFechaHora(LocalDateTime fechaHora) {
        this.fechaHora = fechaHora;
    }

    public void setTotalCobrado(double totalCobrado) {
        Validator.exigirPositivo(totalCobrado, "total cobrado");
        this.totalCobrado = totalCobrado;
    }

    public void setMontoPagado(double montoPagado) {
        if (montoPagado < 0) {
            throw new IllegalArgumentException("El monto pagado no puede ser negativo.");
        }
        this.montoPagado = montoPagado;
    }

    public void setVuelto(double vuelto) {
        if (vuelto < 0) {
            throw new IllegalArgumentException("El vuelto no puede ser negativo.");
        }
        this.vuelto = vuelto;
    }

    public void setImpreso(boolean impreso) {
        this.impreso = impreso;
    }

    /**
     * Genera un correlativo formateado a partir de un número entero.
     * Ejemplo: 7 -> "GLX-000007"
     */
    public static String generarCorrelativo(int numero) {
        return PREFIJO_CORRELATIVO + String.format("%06d", numero);
    }

    // ========== SERIALIZACIÓN CSV ==========

    /**
     * Formato: ID|correlativo|idVenta|fechaHora|totalCobrado|montoPagado|vuelto|impreso
     */
    public String aLineaCSV() {
        return id + "|" + correlativo + "|" + idVenta + "|" + fechaHora.format(FMT) + "|"
                + totalCobrado + "|" + montoPagado + "|" + vuelto + "|" + impreso;
    }

    public static Ticket desdeLineaCSV(String linea) {
        String[] c = linea.split("\\|", -1);
        if (c.length < 8) {
            throw new IllegalArgumentException("Línea de ticket malformada: " + linea);
        }
        Ticket t = new Ticket();
        t.setId(Integer.parseInt(c[0]));
        t.setCorrelativo(c[1]);
        t.setIdVenta(Integer.parseInt(c[2]));
        t.setFechaHora(LocalDateTime.parse(c[3], FMT));
        t.setTotalCobrado(Double.parseDouble(c[4]));
        t.setMontoPagado(Double.parseDouble(c[5]));
        t.setVuelto(Double.parseDouble(c[6]));
        t.setImpreso(Boolean.parseBoolean(c[7]));
        return t;
    }
}

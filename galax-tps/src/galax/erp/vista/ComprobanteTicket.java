package galax.erp.vista;

import galax.erp.controlador.VentaController;
import galax.erp.dominio.Cliente;
import galax.erp.dominio.ItemVenta;
import galax.erp.dominio.Ticket;
import galax.erp.dominio.Venta;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * ComprobanteTicket (ERP) — render e impresión del comprobante de venta (recibo).
 *
 * Fuente ÚNICA del recibo: la usa el POS al cerrar un cobro (reemplaza el antiguo
 * popup "Cobro exitoso") y la reimpresión de tickets. Incluye el DNI del cliente,
 * el descuento por línea (cantidad descontada), el canje de puntos a nivel venta y,
 * cuando hay cliente, el bloque de fidelización (puntos ganados/canjeados y saldo).
 */
public final class ComprobanteTicket {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final int ANCHO = 46;

    private ComprobanteTicket() { /* utilidad estática */ }

    /** Datos de fidelización de la venta para el recibo (null si no aplica). */
    public static final class Puntos {
        public final int ganados, canjeados, saldoFinal;
        public final BigDecimal descuentoCanje;
        public Puntos(int ganados, int canjeados, BigDecimal descuentoCanje, int saldoFinal) {
            this.ganados = ganados; this.canjeados = canjeados;
            this.descuentoCanje = descuentoCanje == null ? BigDecimal.ZERO : descuentoCanje;
            this.saldoFinal = saldoFinal;
        }
        boolean hayAlgo() { return ganados > 0 || canjeados > 0 || descuentoCanje.signum() > 0; }
    }

    public static String render(Ticket t, Venta v, Cliente cliente, List<ItemVenta> items) {
        return render(t, v, cliente, items, null);
    }

    /** Construye el texto monoespaciado del recibo. cliente puede ser null (ocasional). */
    public static String render(Ticket t, Venta v, Cliente cliente, List<ItemVenta> items, Puntos puntos) {
        final String sep = "─".repeat(ANCHO);
        StringBuilder sb = new StringBuilder();
        sb.append(centrar("GALAX")).append("\n");
        sb.append(centrar("Minimarket · Trujillo, Perú")).append("\n");
        sb.append(sep).append("\n");
        sb.append("Ticket : ").append(t.getCorrelativo()).append("\n");
        sb.append("Fecha  : ").append(t.getFechaHora().format(FMT)).append("\n");
        if (cliente != null) {
            sb.append("Cliente: ").append(cliente.getNombresApellidos()).append("\n");
            if (cliente.getDni() != null && !cliente.getDni().isBlank())
                sb.append("DNI    : ").append(cliente.getDni()).append("\n");
        } else {
            sb.append("Cliente: (ocasional)\n");
        }
        if (v != null && v.getMetodoPago() != null)
            sb.append("Método : ").append(v.getMetodoPago()).append("\n");
        sb.append(sep).append("\n");
        sb.append(String.format("%-18s %3s %7s %7s %7s%n", "Producto", "Cnt", "P.U.", "Dscto", "Imp."));
        sb.append(sep).append("\n");

        BigDecimal bruto = BigDecimal.ZERO, descLineas = BigDecimal.ZERO, totalItems = BigDecimal.ZERO;
        for (ItemVenta it : items) {
            BigDecimal lineaBruta = it.getPrecioUnitario().multiply(BigDecimal.valueOf(it.getCantidad()));
            BigDecimal subt = VentaController.subtotal(it);
            BigDecimal desc = lineaBruta.subtract(subt);
            bruto      = bruto.add(lineaBruta);
            descLineas = descLineas.add(desc);
            totalItems = totalItems.add(subt);
            String nombre = it.getNombreProducto();
            if (nombre.length() > 18) nombre = nombre.substring(0, 17) + "…";
            String dCol = desc.signum() == 0 ? "—" : "-" + money(desc);
            sb.append(String.format("%-18s %3d %7s %7s %7s%n",
                nombre, it.getCantidad(), money(it.getPrecioUnitario()), dCol, money(subt)));
        }
        sb.append(sep).append("\n");
        sb.append(pie("Subtotal", money(bruto)));
        if (descLineas.signum() > 0)
            sb.append(pie("Descuento promos", "-" + money(descLineas)));
        if (puntos != null && puntos.descuentoCanje.signum() > 0)
            sb.append(pie("Canje de puntos", "-" + money(puntos.descuentoCanje)));
        BigDecimal totalCobrado = t.getTotalCobrado() != null ? t.getTotalCobrado() : totalItems;
        sb.append(pie("TOTAL", money(totalCobrado)));
        if (t.getMontoPagado() != null) sb.append(pie("Pagado", money(t.getMontoPagado())));
        if (t.getVuelto() != null && t.getVuelto().signum() > 0)
            sb.append(pie("Vuelto", money(t.getVuelto())));

        if (puntos != null && puntos.hayAlgo()) {
            sb.append(sep).append("\n");
            if (puntos.ganados > 0)   sb.append(pieRaw("Puntos ganados", "+" + puntos.ganados));
            if (puntos.canjeados > 0) sb.append(pieRaw("Puntos canjeados", "-" + puntos.canjeados));
            sb.append(pieRaw("Saldo de puntos", String.valueOf(puntos.saldoFinal)));
        }
        sb.append(sep).append("\n");
        sb.append(centrar("¡Gracias por su compra!")).append("\n");
        return sb.toString();
    }

    public static void mostrar(Frame parent, Ticket t, Venta v, Cliente cliente, List<ItemVenta> items) {
        mostrar(parent, t, v, cliente, items, null);
    }

    /** Muestra el comprobante en un diálogo modal (papel térmico) con opción de copiar. */
    public static void mostrar(Frame parent, Ticket t, Venta v, Cliente cliente,
                               List<ItemVenta> items, Puntos puntos) {
        String texto = render(t, v, cliente, items, puntos);

        JDialog d = new JDialog(parent, "Comprobante · " + t.getCorrelativo(), true);
        d.setSize(420, 600);
        d.setMinimumSize(new Dimension(380, 460));
        d.setLocationRelativeTo(parent);
        d.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        d.setLayout(new BorderLayout());

        JTextArea area = new JTextArea(texto);
        area.setFont(GalaxTheme.FUENTE_TICKET);
        area.setEditable(false);
        area.setBackground(GalaxTheme.FONDO_TICKET);
        area.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        area.setBorder(new EmptyBorder(14, 16, 14, 16));
        JScrollPane scroll = new JScrollPane(area);
        scroll.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE));
        d.add(scroll, BorderLayout.CENTER);

        JPanel sur = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        sur.setBackground(GalaxTheme.FONDO_PANEL);
        sur.setBorder(new EmptyBorder(12, 16, 14, 16));
        JButton btnCopiar = GalaxTheme.botonSecundario("Copiar / imprimir");
        btnCopiar.addActionListener(e -> {
            area.selectAll();
            area.copy();
            area.select(0, 0);
            JOptionPane.showMessageDialog(d,
                "Comprobante copiado al portapapeles.\nPuede pegarlo (Ctrl+V) o enviarlo a la impresora.",
                "Comprobante", JOptionPane.INFORMATION_MESSAGE);
        });
        JButton btnCerrar = GalaxTheme.botonPrimario("Cerrar (Enter)");
        btnCerrar.addActionListener(e -> d.dispose());
        sur.add(btnCopiar);
        sur.add(btnCerrar);
        d.add(sur, BorderLayout.SOUTH);

        d.getRootPane().setDefaultButton(btnCerrar);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
            KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
        SwingUtilities.invokeLater(() -> area.setCaretPosition(0));
        d.setVisible(true);
    }

    // ── Helpers de formato del recibo (monoespaciado, sin separador de miles) ──
    private static String money(BigDecimal v) {
        return String.format("%.2f", v == null ? BigDecimal.ZERO : v);
    }

    private static String pie(String etiqueta, String monto) {
        return pieRaw(etiqueta, "S/ " + monto);
    }

    private static String pieRaw(String etiqueta, String valor) {
        return String.format("%-33s %11s%n", etiqueta, valor);
    }

    private static String centrar(String s) {
        if (s.length() >= ANCHO) return s;
        int pad = (ANCHO - s.length()) / 2;
        return " ".repeat(pad) + s;
    }
}

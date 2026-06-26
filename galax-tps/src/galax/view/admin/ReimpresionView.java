package galax.view.admin;

import galax.model.dao.ItemVentaDAO;
import galax.model.dao.TicketDAO;
import galax.model.dao.VentaDAO;
import galax.model.entities.ItemVenta;
import galax.model.entities.Ticket;
import galax.model.entities.Usuario;
import galax.model.entities.Venta;
import galax.model.dao.UsuarioDAO;
import galax.util.GalaxTheme;
import galax.util.TokenManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * ReimpresionView - Pantalla del administrador para buscar y reimprimir
 * tickets emitidos (HU-GALAX-20).
 *
 * Flujo:
 *   1. El admin ingresa el correlativo del ticket (ej. GLX-000023)
 *   2. El sistema busca y muestra todos los datos del ticket original
 *      en formato de comprobante listo para imprimir
 *   3. La reimpresión queda marcada con la leyenda "COPIA" si el ticket
 *      ya fue impreso previamente
 *
 * Cubre los 3 escenarios de HU-20:
 *   esc.1 Positivo : ticket encontrado, datos mostrados con leyenda COPIA
 *   esc.2 Negativo : correlativo no existe -> mensaje claro
 *   esc.3 Fallo    : error al cargar -> mensaje y reintento
 *
 * Atajos: F3 buscar, Esc cerrar.
 */
public class ReimpresionView extends JFrame {

    private final String token;
    private JTextField campoCorrelativo;
    private JTextArea areaTicket;
    private JLabel labelMensaje;

    private static final DateTimeFormatter FMT_FECHA =
        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    public ReimpresionView(String token) {
        this.token = token;

        setTitle("TPS Galax - Reimpresión de tickets");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(760, 720);
        setMinimumSize(new Dimension(680, 600));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        AbstractAction buscar = new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { buscar(); }
        };
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "buscar");
        am.put("buscar", buscar);

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // --------------------------------------------------------------------
    //   Construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Reimpresión de tickets", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 10, 24));

        // Búsqueda
        JPanel busqueda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        busqueda.setBackground(GalaxTheme.FONDO_PANEL);
        busqueda.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 20, 16, 20)));

        JLabel lbl = new JLabel("Correlativo del ticket");
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        campoCorrelativo = new JTextField(14);
        GalaxTheme.estilizarCampo(campoCorrelativo);
        campoCorrelativo.setPreferredSize(new Dimension(200, 38));
        campoCorrelativo.putClientProperty("JTextField.placeholderText", "GLX-000023");
        campoCorrelativo.setToolTipText("Ejemplo: GLX-000023");

        JButton btnBuscar = GalaxTheme.botonPrimario("Buscar y reimprimir  ·  F3");
        btnBuscar.addActionListener(e -> buscar());

        busqueda.add(lbl);
        busqueda.add(campoCorrelativo);
        busqueda.add(btnBuscar);

        // Área que simula el papel térmico del ticket
        areaTicket = new JTextArea();
        areaTicket.setFont(GalaxTheme.FUENTE_TICKET);
        areaTicket.setEditable(false);
        areaTicket.setBackground(GalaxTheme.FONDO_TICKET);
        areaTicket.setMargin(new Insets(16, 20, 16, 20));
        areaTicket.setText("Ingrese un correlativo y pulse F3 (o Enter) para reimprimir.\n");

        JScrollPane scroll = new JScrollPane(areaTicket);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);

        cuerpo.add(busqueda, BorderLayout.NORTH);
        cuerpo.add(card, BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirBarraInferior() {
        labelMensaje = GalaxTheme.crearStatusBar(" ");
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(labelMensaje, BorderLayout.CENTER);
        return wrap;
    }

    // --------------------------------------------------------------------
    //   Lógica
    // --------------------------------------------------------------------

    /**
     * Busca el ticket y reconstruye el formato de comprobante.
     * El método valida el rol antes de leer datos.
     */
    private void buscar() {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            mensaje("Operación no autorizada.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        String correlativo = campoCorrelativo.getText().trim().toUpperCase();
        if (correlativo.isEmpty()) {
            mensaje("Ingrese el correlativo del ticket.", GalaxTheme.ACCION_CRITICA);
            return;
        }

        try {
            Ticket ticket = TicketDAO.buscarPorCorrelativo(correlativo);
            // HU-20 esc.2
            if (ticket == null) {
                areaTicket.setText("No se encontró el ticket " + correlativo + ".\n"
                    + "\nVerifique el correlativo e intente nuevamente.\n");
                mensaje("Ticket no encontrado.", GalaxTheme.ACCION_CRITICA);
                return;
            }
            Venta venta = VentaDAO.buscarPorId(ticket.getIdVenta());
            if (venta == null) {
                areaTicket.setText("El ticket existe pero la venta asociada no.\n"
                    + "Inconsistencia de datos. Notifique al soporte técnico.\n");
                mensaje("Inconsistencia: venta asociada no encontrada.", GalaxTheme.ACCION_CRITICA);
                return;
            }
            List<ItemVenta> items = ItemVentaDAO.listarPorVenta(venta.getId());
            Usuario cajero = UsuarioDAO.buscarPorId(venta.getIdCajero());
            String nombreCajero = cajero != null ? cajero.getUsuario() : "(desconocido)";

            // HU-20 esc.1: reconstruir el comprobante con leyenda COPIA
            String contenido = formatearTicket(ticket, venta, items, nombreCajero,
                ticket.fueImpreso() /* si ya fue impreso es una copia */);
            areaTicket.setText(contenido);
            areaTicket.setCaretPosition(0);

            // Marcar el ticket como impreso (si no lo estaba) y persistir.
            // Esto NO afecta a la venta, solo al flag del ticket.
            try {
                if (!ticket.fueImpreso()) {
                    ticket.setImpreso(true);
                    TicketDAO.actualizar(ticket);
                }
            } catch (Exception ignored) {
                // Si falla la actualización del flag, no es crítico
            }
            mensaje("Ticket " + correlativo + " cargado correctamente.", GalaxTheme.EXITO);

        } catch (Exception e) {
            // HU-20 esc.3
            System.err.println("[ReimpresionView] Error al cargar ticket: " + e.getMessage());
            areaTicket.setText("Error al cargar el ticket. Intente nuevamente.\n");
            mensaje("Error al cargar el ticket. Intente nuevamente.", GalaxTheme.ACCION_CRITICA);
        }
    }

    /**
     * Reconstruye el ticket en formato de papel térmico. Si esCopia=true,
     * añade la leyenda *** COPIA *** en el encabezado.
     */
    private String formatearTicket(Ticket ticket, Venta venta, List<ItemVenta> items,
                                    String nombreCajero, boolean esCopia) {
        StringBuilder sb = new StringBuilder();
        sb.append("============================================\n");
        sb.append("       GALAX - Sede Galeno                  \n");
        sb.append("       Prol. César Vallejo, Trujillo        \n");
        sb.append("============================================\n");
        if (esCopia) {
            sb.append("            *** COPIA ***                   \n");
            sb.append("--------------------------------------------\n");
        }
        sb.append("Ticket N°: ").append(ticket.getCorrelativo()).append("\n");
        sb.append("Fecha: ").append(ticket.getFechaHora().format(FMT_FECHA)).append("\n");
        sb.append("Cajero: ").append(nombreCajero).append("\n");
        sb.append("--------------------------------------------\n");
        for (ItemVenta i : items) {
            sb.append(String.format("%-22s %2d x %6.2f%n",
                truncar(i.getNombreProducto(), 22), i.getCantidad(), i.getPrecioUnitario()));
            if (i.getDescuento() > 0) {
                sb.append(String.format("   Desc: -%.0f%%%n", i.getDescuento()));
            }
            sb.append(String.format("                              S/ %7.2f%n", i.getSubtotal()));
        }
        sb.append("--------------------------------------------\n");
        sb.append(String.format("TOTAL                          S/ %7.2f%n", ticket.getTotalCobrado()));
        sb.append("Método de pago: ").append(venta.getMetodoPago()).append("\n");
        if (ticket.getVuelto() > 0) {
            sb.append(String.format("Recibido: S/ %.2f   Vuelto: S/ %.2f%n",
                ticket.getMontoPagado(), ticket.getVuelto()));
        }
        sb.append("============================================\n");
        sb.append("       ¡Gracias por su compra!              \n");
        sb.append("============================================\n");
        if (esCopia) {
            sb.append("\n(Reimpresión solicitada el "
                + java.time.LocalDateTime.now().format(FMT_FECHA) + ")\n");
        }
        return sb.toString();
    }

    private String truncar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "...";
    }

    private void mensaje(String t, Color c) {
        String hex = String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
        labelMensaje.setText("<html><span style='color:" + hex + "; font-size:14px;'>●</span> "
            + (t == null ? "" : t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"))
            + "</html>");
        labelMensaje.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
    }
}

package galax.erp.vista;

import galax.erp.dominio.Cliente;
import galax.erp.dominio.ItemVenta;
import galax.erp.dominio.MovimientoPuntos;
import galax.erp.dominio.Ticket;
import galax.erp.dominio.Venta;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ClienteDAO;
import galax.erp.persistencia.dao.ItemVentaDAO;
import galax.erp.persistencia.dao.MovimientoPuntosDAO;
import galax.erp.persistencia.dao.TicketDAO;
import galax.erp.persistencia.dao.VentaDAO;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.List;

/**
 * ReimpresionView (ERP) — reimprimir un ticket por correlativo.
 * Cualquier rol autenticado puede usarla desde el POS.
 * Atajos: F3 buscar, F9 imprimir (consola/dialog), Esc cerrar.
 */
public class ReimpresionView extends JFrame {

    private final String token;
    private JTextField campoCorrelativo;
    private JTextArea areaTicket;
    private JLabel labelMensaje;

    private static final TicketDAO   ticketDAO  = new TicketDAO();
    private static final VentaDAO    ventaDAO   = new VentaDAO();
    private static final ItemVentaDAO itemDAO   = new ItemVentaDAO();
    private static final ClienteDAO  clienteDAO = new ClienteDAO();
    private static final MovimientoPuntosDAO movPuntosDAO = new MovimientoPuntosDAO();

    public ReimpresionView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Reimpresión de Ticket");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(640, 560);
        setMinimumSize(new Dimension(560, 480));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));

        // ── Búsqueda ──
        JPanel filaBusq = new JPanel(new BorderLayout(10, 0));
        filaBusq.setOpaque(false);
        campoCorrelativo = new JTextField();
        GalaxTheme.estilizarCampo(campoCorrelativo);
        campoCorrelativo.setToolTipText("Ej: GLX-000023");
        campoCorrelativo.addActionListener(e -> buscarTicket());
        JButton btnBuscar = GalaxTheme.botonPrimario("F3  Buscar");
        btnBuscar.addActionListener(e -> buscarTicket());
        filaBusq.add(campoCorrelativo, BorderLayout.CENTER);
        filaBusq.add(btnBuscar, BorderLayout.EAST);
        cuerpo.add(filaBusq, BorderLayout.NORTH);

        // ── Área de ticket ──
        areaTicket = new JTextArea();
        areaTicket.setFont(new Font("Courier New", Font.PLAIN, 13));
        areaTicket.setEditable(false);
        areaTicket.setBackground(GalaxTheme.FONDO_PANEL);
        areaTicket.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        areaTicket.setBorder(new EmptyBorder(12, 14, 12, 14));
        JScrollPane scroll = new JScrollPane(areaTicket);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        cuerpo.add(scroll, BorderLayout.CENTER);

        JButton btnImprimir = GalaxTheme.botonSecundario("F9  Imprimir / copiar");
        btnImprimir.addActionListener(e -> imprimirTicket());
        cuerpo.add(btnImprimir, BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  Ingrese el correlativo y presione F3");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
    }

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Reimpresión de Ticket");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnVolver = GalaxTheme.botonSecundario("Cerrar (Esc)");
        btnVolver.addActionListener(e -> dispose());
        enc.add(titulo, BorderLayout.WEST);
        enc.add(btnVolver, BorderLayout.EAST);
        return enc;
    }

    private void buscarTicket() {
        String corr = campoCorrelativo.getText().trim().toUpperCase();
        if (corr.isEmpty()) { mostrarError("Ingrese el correlativo del ticket."); return; }
        if (!GestorSesion.esValido(token)) { mostrarError("Sesión expirada."); return; }
        try {
            String texto = BaseDAO.enTransaccion(conn -> {
                Ticket ticket = ticketDAO.buscarPorCorrelativo(conn, corr);
                if (ticket == null) return null;
                Venta venta = ventaDAO.buscarPorId(conn, ticket.getIdVenta());
                Cliente cliente = (venta != null && venta.getIdCliente() != null)
                    ? clienteDAO.buscarPorId(conn, venta.getIdCliente()) : null;
                List<ItemVenta> items = itemDAO.listarPorVenta(conn, ticket.getIdVenta());
                ComprobanteTicket.Puntos pts = null;
                if (cliente != null) {
                    int ganados = 0, canjeados = 0;
                    BigDecimal descCanje = BigDecimal.ZERO;
                    for (MovimientoPuntos m : movPuntosDAO.listarPorVenta(conn, ticket.getIdVenta())) {
                        if (MovimientoPuntos.ACUMULA.equals(m.getTipo())) ganados += m.getPuntos();
                        else { canjeados += m.getPuntos(); descCanje = descCanje.add(m.getEquivalenteSoles()); }
                    }
                    if (ganados > 0 || canjeados > 0)
                        pts = new ComprobanteTicket.Puntos(ganados, canjeados, descCanje, cliente.getSaldoPuntos());
                }
                return ComprobanteTicket.render(ticket, venta, cliente, items, pts);
            });
            if (texto == null) {
                areaTicket.setText("");
                mostrarError("Ticket no encontrado: " + corr);
            } else {
                areaTicket.setText(texto);
                areaTicket.setCaretPosition(0);
                mostrarExito("Ticket cargado.");
            }
        } catch (Exception ex) {
            mostrarError("Error al buscar el ticket.");
        }
    }

    private void imprimirTicket() {
        String contenido = areaTicket.getText().trim();
        if (contenido.isEmpty()) { mostrarError("Primero busque un ticket."); return; }
        // Seleccionar todo para facilitar el copiado manual
        areaTicket.selectAll();
        JOptionPane.showMessageDialog(this,
            "Texto del ticket seleccionado.\nPuede copiarlo (Ctrl+C) o enviarlo a la impresora.",
            "Imprimir / copiar", JOptionPane.INFORMATION_MESSAGE);
        mostrarExito("Listo para imprimir.");
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        am.put("buscar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { buscarTicket(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "imprimir");
        am.put("imprimir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { imprimirTicket(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    private void mostrarExito(String msg) {
        galax.erp.vista.componentes.Componentes.mensaje(labelMensaje, "check", msg, new Color(0x2E7D32));
    }
    private void mostrarError(String msg) {
        galax.erp.vista.componentes.Componentes.mensaje(labelMensaje, "x", msg, new Color(0xC62828));
    }
}

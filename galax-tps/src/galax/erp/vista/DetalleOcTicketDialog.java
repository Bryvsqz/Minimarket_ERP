package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Proveedor;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * DetalleOcTicketDialog — detalle de una orden de compra en formato ticket
 * compacto (texto monoespaciado de 46 columnas, misma técnica que el
 * ComprobanteTicket del POS). Reemplaza al antiguo JOptionPane ancho.
 *
 * Exportar el PDF de una OC APROBADA la marca ENVIADA: el PDF es el documento
 * operativo que se entrega al proveedor (ciclo de vida RF-COM-02).
 */
public class DetalleOcTicketDialog extends JDialog {

    private static final int ANCHO = 46;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final String token;
    private final OrdenCompra oc;
    private final Proveedor proveedor;
    private final List<DetalleOrdenCompra> detalles;
    private final Map<Integer, String> nombres;
    private JTextArea ta;
    private JPanel headIzq;          // título + pill de estado (se refresca al enviar)
    private boolean estadoCambiado = false;

    public DetalleOcTicketDialog(Window owner, String token, OrdenCompra oc,
                                 Proveedor proveedor, Map<Integer, String> nombresProductos) {
        super(owner, "Detalle de la orden", ModalityType.APPLICATION_MODAL);
        this.token     = token;
        this.oc        = oc;
        this.proveedor = proveedor;
        this.nombres   = nombresProductos;
        this.detalles  = ComprasController.listarDetallesOrden(token, oc.getId());

        setResizable(false);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(oc), BorderLayout.NORTH);

        ta = new JTextArea(render(oc, proveedor, detalles, nombres));
        ta.setFont(GalaxTheme.FUENTE_MONO);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_PANEL);
        ta.setBorder(new EmptyBorder(10, 16, 10, 16));
        JScrollPane sp = new JScrollPane(ta,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        add(sp, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 10));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar PDF");
        btnExportar.addActionListener(e -> exportar());
        JButton btnCerrar = GalaxTheme.botonSecundario("Cerrar");
        btnCerrar.addActionListener(e -> dispose());
        pie.add(btnExportar);
        pie.add(btnCerrar);
        add(pie, BorderLayout.SOUTH);

        int alto = Math.min(560, 210 + (detalles.size() * 2 + 12) * 17);
        setSize(430, alto);
        setLocationRelativeTo(owner);
    }

    /** true si la OC cambió de estado dentro del diálogo (la lista debe recargarse). */
    public boolean fueEstadoCambiado() { return estadoCambiado; }

    /** Franja burdeos + título "OC-n°" + badge de estado + cerrar. */
    private JComponent construirCabecera(OrdenCompra oc) {
        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel franja = new JPanel();
        franja.setBackground(GalaxTheme.ACCION_PRIMARIA);
        franja.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4));
        franja.setPreferredSize(new Dimension(10, 4));
        norte.add(franja);

        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(GalaxTheme.FONDO_PANEL);
        head.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(11, 16, 11, 16)));
        headIzq = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        headIzq.setOpaque(false);
        JLabel titulo = new JLabel(String.format("Orden de compra OC-%04d", oc.getId()));
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        headIzq.add(titulo);
        headIzq.add(Componentes.pill(EstadosOc.etiqueta(oc.getEstado()),
            EstadosOc.fg(oc.getEstado()), EstadosOc.bg(oc.getEstado())));
        head.add(headIzq, BorderLayout.WEST);
        JLabel cerrar = new JLabel("✕");
        cerrar.setFont(GalaxTheme.FUENTE_BODY);
        cerrar.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        cerrar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        cerrar.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { dispose(); }
        });
        head.add(cerrar, BorderLayout.EAST);
        norte.add(head);
        return norte;
    }

    /** Texto monoespaciado del ticket (46 columnas, como el comprobante del POS). */
    private String render(OrdenCompra oc, Proveedor prov,
                          List<DetalleOrdenCompra> detalles, Map<Integer, String> nombres) {
        final String sep = "─".repeat(ANCHO);
        StringBuilder sb = new StringBuilder();
        sb.append(centrar("GALAX")).append("\n");
        sb.append(centrar("Minimarket · Trujillo, Perú")).append("\n");
        sb.append(centrar("ORDEN DE COMPRA")).append("\n");
        sb.append(sep).append("\n");
        sb.append("Orden   : ").append(String.format("OC-%04d", oc.getId())).append("\n");
        if (oc.getFechaEmision() != null)
            sb.append("Emitida : ").append(oc.getFechaEmision().format(FMT)).append("\n");
        if (prov != null) {
            sb.append("Proveedor: ").append(recortar(prov.getRazonSocial(), ANCHO - 11)).append("\n");
            sb.append("RUC     : ").append(prov.getRuc()).append("\n");
        }
        sb.append("Estado  : ").append(EstadosOc.etiqueta(oc.getEstado())).append("\n");
        sb.append(sep).append("\n");
        sb.append(String.format("%-5s%-28s%13s", "CANT", "PRODUCTO", "SUBTOTAL")).append("\n");
        for (DetalleOrdenCompra d : detalles) {
            String nombre = nombres.getOrDefault(d.getIdProducto(), "Producto " + d.getIdProducto());
            String subtotal = Fmt.dec(d.getCostoUnitario()
                .multiply(java.math.BigDecimal.valueOf(d.getCantidad())));
            sb.append(String.format("%-5d%-28s%13s",
                d.getCantidad(), recortar(nombre, 27), subtotal)).append("\n");
            sb.append(String.format("     @ %s · recibido %d/%d",
                Fmt.dec(d.getCostoUnitario()), d.getCantidadRecibida(), d.getCantidad())).append("\n");
        }
        sb.append(sep).append("\n");
        String total = Fmt.soles(oc.getTotal());
        sb.append(String.format("%-24s%22s", "TOTAL", total)).append("\n");
        if (oc.getObservacion() != null && !oc.getObservacion().isBlank()) {
            sb.append(sep).append("\n");
            sb.append("Obs.: ").append(oc.getObservacion()).append("\n");
        }
        return sb.toString();
    }

    private static String centrar(String s) {
        int pad = Math.max(0, (ANCHO - s.length()) / 2);
        return " ".repeat(pad) + s;
    }

    // ── Exportar (documento operativo para el proveedor) ─────────────────────

    private void exportar() {
        Doc doc = new Doc(String.format("Orden de compra OC-%04d", oc.getId()))
            .meta("Proveedor", proveedor != null ? proveedor.getRazonSocial() + " · RUC " + proveedor.getRuc() : "—")
            .meta("Fecha de emisión", oc.getFechaEmision() != null ? oc.getFechaEmision().format(FMT) : "—")
            .meta("Estado", EstadosOc.etiqueta(oc.getEstado()));
        List<String[]> filas = new java.util.ArrayList<>();
        for (DetalleOrdenCompra d : detalles) {
            String nombre = nombres.getOrDefault(d.getIdProducto(), "Producto " + d.getIdProducto());
            String subtotal = Fmt.dec(d.getCostoUnitario().multiply(java.math.BigDecimal.valueOf(d.getCantidad())));
            filas.add(new String[]{nombre, String.valueOf(d.getCantidad()), Fmt.dec(d.getCostoUnitario()), subtotal});
        }
        doc.tabla(new String[]{"Producto", "Cant.", "Costo unit.", "Subtotal"}, filas)
           .par("Total de la orden", Fmt.soles(oc.getTotal()));
        if (oc.getObservacion() != null && !oc.getObservacion().isBlank())
            doc.par("Observación", oc.getObservacion());

        boolean generado = ExportadorErp.exportarDesde(this,
            String.format("orden_compra_oc_%04d", oc.getId()), doc);

        // El PDF ES el documento al proveedor: exportar una OC APROBADA la marca ENVIADA.
        if (generado && OrdenCompra.APROBADA.equals(oc.getEstado())) {
            if (ComprasController.marcarEnviada(token, oc.getId()).fueExitoso()) {
                oc.setEstado(OrdenCompra.ENVIADA);
                estadoCambiado = true;
                refrescarEstado();
            }
        }
    }

    /** Actualiza el pill de la cabecera y el texto del ticket tras el cambio de estado. */
    private void refrescarEstado() {
        headIzq.remove(1);
        headIzq.add(Componentes.pill(EstadosOc.etiqueta(oc.getEstado()),
            EstadosOc.fg(oc.getEstado()), EstadosOc.bg(oc.getEstado())));
        headIzq.revalidate();
        headIzq.repaint();
        ta.setText(render(oc, proveedor, detalles, nombres));
    }

    private static String recortar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}

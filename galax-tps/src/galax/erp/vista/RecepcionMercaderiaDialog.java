package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.LineaRecepcion;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Proveedor;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * RecepcionMercaderiaDialog — registro de la recepción de mercadería contra una OC
 * (RF-COM-03), espejo 1:1 de galax_recepcion_mercaderia.html: badge azul con el
 * número de OC, fecha de recepción editable, tabla con badge "Perecible" y campos
 * de lote/vencimiento por línea, aviso ámbar dinámico si la recepción quedará
 * parcial y panel de resultado ("se recalcula el costo promedio…").
 *
 * Prellena cada línea con lo PENDIENTE (pedido − recibido); admite recepción
 * parcial. Al confirmar, ComprasController.registrarRecepcion lo aplica TODO en
 * una sola transacción: entrada de stock (núcleo compartido con M2) + detalle de
 * recepción + cantidad_recibida + estado de la OC + CxP si el proveedor es a
 * crédito (vence a 30 días).
 */
public class RecepcionMercaderiaDialog extends JDialog {

    private static final Color LABEL    = GalaxTheme.ACCION_SECUNDARIA;
    private static final Color AMBAR_BG = new Color(0xFA, 0xEE, 0xDA);
    private static final Color AMBAR_FG = new Color(0x85, 0x4F, 0x0B);
    private static final Color AZUL_BG  = new Color(0xE8, 0xF1, 0xF8);
    private static final Color AZUL_FG  = new Color(0x1B, 0x6C, 0xA8);
    private static final Color VERDE_BG = new Color(0xE6, 0xF2, 0xEB);
    private static final Color VERDE_FG = new Color(0x1F, 0x6B, 0x3B);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    /** Formato fijo del número de lote: L-AAAA-NNN (ej. L-2026-001). */
    private static final String FORMATO_LOTE = "^L-\\d{4}-\\d{3}$";

    private final String token;
    private final OrdenCompra oc;
    private final Proveedor proveedor;
    private boolean registrado = false;

    private final List<DetalleOrdenCompra> detalles;
    private final List<Producto> productos;
    private JTextField[] txtCantidad;
    private JTextField[] txtLote;
    private JTextField[] txtVenc;
    private JTextField txtFechaRecepcion;
    private JPanel panelAlerta, panelBadgeResultado;
    private JLabel lblAlerta, labelError;

    public RecepcionMercaderiaDialog(Window owner, String token, OrdenCompra oc, Proveedor proveedor) {
        super(owner, "Registrar recepción", ModalityType.APPLICATION_MODAL);
        this.token     = token;
        this.oc        = oc;
        this.proveedor = proveedor;
        this.detalles  = ComprasController.listarDetallesOrden(token, oc.getId());
        this.productos = InventarioController.listarProductos(token);

        setSize(640, Math.max(470, Math.min(620, 330 + detalles.size() * 46)));
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        recalcularResultado();
    }

    // ── Cabecera: franja + título + badge azul OC + cerrar ──────────────────

    private JComponent construirCabecera() {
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
            new EmptyBorder(11, 18, 11, 18)));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        izq.setOpaque(false);
        JLabel titulo = new JLabel("Registrar recepción");
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        izq.add(titulo);
        izq.add(Componentes.pill(String.format("OC-%04d", oc.getId()), AZUL_FG, AZUL_BG));
        head.add(izq, BorderLayout.WEST);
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

    // ── Cuerpo ───────────────────────────────────────────────────────────────

    private JComponent construirCuerpo() {
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(13, 18, 8, 18));

        // Proveedor + fecha de recepción
        JPanel colProv = new JPanel();
        colProv.setLayout(new BoxLayout(colProv, BoxLayout.Y_AXIS));
        colProv.setOpaque(false);
        JLabel capProv = new JLabel("Proveedor");
        capProv.setFont(GalaxTheme.FUENTE_CAPTION);
        capProv.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        capProv.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel valProv = new JLabel(proveedor != null ? proveedor.getRazonSocial() : "—");
        valProv.setFont(GalaxTheme.FUENTE_BODY);
        valProv.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        valProv.setAlignmentX(Component.LEFT_ALIGNMENT);
        colProv.add(capProv);
        colProv.add(Box.createRigidArea(new Dimension(0, 3)));
        colProv.add(valProv);

        JPanel colFecha = new JPanel();
        colFecha.setLayout(new BoxLayout(colFecha, BoxLayout.Y_AXIS));
        colFecha.setOpaque(false);
        JLabel capFecha = new JLabel("Fecha de recepción");
        capFecha.setFont(GalaxTheme.FUENTE_CAPTION);
        capFecha.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        capFecha.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtFechaRecepcion = new JTextField(LocalDate.now().format(FMT));
        GalaxTheme.estilizarCampo(txtFechaRecepcion);
        txtFechaRecepcion.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtFechaRecepcion.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        colFecha.add(capFecha);
        colFecha.add(Box.createRigidArea(new Dimension(0, 3)));
        colFecha.add(txtFechaRecepcion);

        JPanel filaCab = new JPanel(new BorderLayout(12, 0));
        filaCab.setOpaque(false);
        filaCab.setAlignmentX(Component.LEFT_ALIGNMENT);
        colFecha.setPreferredSize(new Dimension(150, 56));
        filaCab.add(colProv, BorderLayout.CENTER);
        filaCab.add(colFecha, BorderLayout.EAST);
        filaCab.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        cuerpo.add(filaCab);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        cuerpo.add(construirTablaLineas());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 11)));

        // Aviso ámbar dinámico (solo si quedará parcial)
        panelAlerta = new JPanel(new BorderLayout());
        panelAlerta.setBackground(AMBAR_BG);
        panelAlerta.setBorder(new EmptyBorder(10, 12, 10, 12));
        panelAlerta.setAlignmentX(Component.LEFT_ALIGNMENT);
        panelAlerta.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        lblAlerta = new JLabel();
        lblAlerta.setFont(GalaxTheme.FUENTE_CAPTION);
        lblAlerta.setForeground(AMBAR_FG);
        panelAlerta.add(lblAlerta, BorderLayout.CENTER);
        panelAlerta.setVisible(false);
        cuerpo.add(panelAlerta);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 9)));

        // Panel gris: recalculo de costo promedio + badge de resultado
        JPanel panelInfo = new JPanel(new BorderLayout(10, 0));
        panelInfo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panelInfo.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true),
            new EmptyBorder(9, 12, 9, 12)));
        panelInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        panelInfo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        String infoTxt = "Al confirmar se recalcula el costo promedio de los productos recibidos."
            + (esCredito()
                ? " Proveedor a crédito: se generará una cuenta por pagar por lo recibido (vence en 30 días)."
                : " Proveedor al contado: se registrará el egreso por el monto recibido.");
        JLabel lblInfo = new JLabel("<html>" + infoTxt + "</html>");
        lblInfo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblInfo.setForeground(LABEL);
        panelInfo.add(lblInfo, BorderLayout.CENTER);
        panelBadgeResultado = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        panelBadgeResultado.setOpaque(false);
        panelInfo.add(panelBadgeResultado, BorderLayout.EAST);
        cuerpo.add(panelInfo);

        labelError = new JLabel(" ");
        labelError.setFont(GalaxTheme.FUENTE_CAPTION);
        labelError.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelError.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 7)));
        cuerpo.add(labelError);
        cuerpo.add(Box.createVerticalGlue());
        return cuerpo;
    }

    /** Tabla del mockup: Producto (badge Perecible) · Pedido · Recibe ahora · Lote/venc. · Costo. */
    private JComponent construirTablaLineas() {
        JPanel tabla = new JPanel(new GridBagLayout());
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = new Insets(0, 0, 0, 0);

        String[] headers = {"Producto", "Pedido", "Recibe ahora", "Lote / vencimiento", "Costo"};
        int[] widths = {200, 52, 84, 190, 64};
        for (int c = 0; c < headers.length; c++) {
            g.gridx = c; g.gridy = 0; g.weightx = c == 0 ? 1.0 : 0;
            JLabel lbl = new JLabel(headers[c]);
            lbl.setFont(GalaxTheme.FUENTE_CAPTION);
            lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lbl.setOpaque(true);
            lbl.setBackground(GalaxTheme.FONDO_ALTERNO);
            lbl.setBorder(new EmptyBorder(7, 8, 7, 8));
            lbl.setPreferredSize(new Dimension(widths[c], 30));
            if (c == 1 || c == 2 || c == 4) lbl.setHorizontalAlignment(SwingConstants.RIGHT);
            tabla.add(lbl, g);
        }

        txtCantidad = new JTextField[detalles.size()];
        txtLote     = new JTextField[detalles.size()];
        txtVenc     = new JTextField[detalles.size()];

        for (int i = 0; i < detalles.size(); i++) {
            DetalleOrdenCompra d = detalles.get(i);
            Producto prod = productoDe(d.getIdProducto());
            boolean esPerecible = prod != null && prod.isEsPerecible();
            int pendiente = d.getCantidad() - d.getCantidadRecibida();
            g.gridy = i + 1;

            // Producto (+ badge Perecible como en el mockup)
            g.gridx = 0; g.weightx = 1.0;
            JPanel celProd = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            celProd.setOpaque(false);
            celProd.setBorder(new EmptyBorder(8, 8, 8, 4));
            JLabel lblProd = new JLabel(prod != null ? prod.getNombre() : "ID " + d.getIdProducto());
            lblProd.setFont(GalaxTheme.FUENTE_BODY);
            celProd.add(lblProd);
            if (esPerecible) celProd.add(Componentes.pill("Perecible", AMBAR_FG, AMBAR_BG));
            tabla.add(celProd, g);

            // Pedido
            g.gridx = 1; g.weightx = 0;
            JLabel lblPedido = new JLabel(String.valueOf(d.getCantidad()), SwingConstants.RIGHT);
            lblPedido.setFont(GalaxTheme.FUENTE_BODY);
            lblPedido.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lblPedido.setBorder(new EmptyBorder(8, 4, 8, 8));
            lblPedido.setToolTipText("Recibido hasta hoy: " + d.getCantidadRecibida());
            tabla.add(lblPedido, g);

            // Recibe ahora (prellenado con lo pendiente)
            g.gridx = 2;
            txtCantidad[i] = new JTextField(String.valueOf(pendiente));
            txtCantidad[i].setFont(GalaxTheme.FUENTE_BODY);
            txtCantidad[i].setHorizontalAlignment(SwingConstants.RIGHT);
            txtCantidad[i].setEnabled(pendiente > 0);
            txtCantidad[i].getDocument().addDocumentListener(new SimpleDoc(this::recalcularResultado));
            JPanel celRecibe = new JPanel(new BorderLayout());
            celRecibe.setOpaque(false);
            celRecibe.setBorder(new EmptyBorder(5, 4, 5, 8));
            celRecibe.add(txtCantidad[i], BorderLayout.CENTER);
            tabla.add(celRecibe, g);

            // Lote / vencimiento (solo perecibles)
            g.gridx = 3;
            JPanel celLote = new JPanel(new GridLayout(1, 2, 5, 0));
            celLote.setOpaque(false);
            celLote.setBorder(new EmptyBorder(5, 4, 5, 8));
            if (esPerecible) {
                txtLote[i] = new JTextField();
                txtLote[i].setFont(GalaxTheme.FUENTE_CAPTION);
                txtLote[i].putClientProperty("JTextField.placeholderText", "L-2026-001");
                txtVenc[i] = new JTextField();
                txtVenc[i].setFont(GalaxTheme.FUENTE_CAPTION);
                txtVenc[i].putClientProperty("JTextField.placeholderText", "dd/MM/yyyy");
                celLote.add(txtLote[i]);
                celLote.add(txtVenc[i]);
            } else {
                JLabel lblNo = new JLabel("No perecible");
                lblNo.setFont(GalaxTheme.FUENTE_CAPTION);
                lblNo.setForeground(GalaxTheme.TEXTO_TERCIARIO);
                celLote.add(lblNo);
            }
            tabla.add(celLote, g);

            // Costo (referencia con la que ingresará el stock)
            g.gridx = 4;
            JLabel lblCosto = new JLabel(Fmt.dec(costoDe(d)), SwingConstants.RIGHT);
            lblCosto.setFont(GalaxTheme.FUENTE_BODY);
            lblCosto.setBorder(new EmptyBorder(8, 4, 8, 8));
            tabla.add(lblCosto, g);
        }

        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        wrap.add(tabla, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        int alto = Math.min(240, 32 + detalles.size() * 44);
        sp.setPreferredSize(new Dimension(10, alto));
        sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, alto));
        return sp;
    }

    private JComponent construirPie() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnRegistrar = GalaxTheme.botonPrimario("Confirmar recepción");
        btnRegistrar.addActionListener(e -> registrar());
        p.add(btnCancelar);
        p.add(btnRegistrar);
        return p;
    }

    // ── Resultado dinámico (parcial / total) ─────────────────────────────────

    /** Recalcula el aviso ámbar y el badge "Resultado" según lo que se recibe ahora. */
    private void recalcularResultado() {
        boolean parcial = false;
        String detalleAlerta = null;
        for (int i = 0; i < detalles.size(); i++) {
            DetalleOrdenCompra d = detalles.get(i);
            int pendiente = d.getCantidad() - d.getCantidadRecibida();
            if (pendiente <= 0) continue;
            int recibe = parseEntero(txtCantidad[i].getText());
            int resto = pendiente - Math.max(0, Math.min(recibe, pendiente));
            if (resto > 0) {
                parcial = true;
                if (detalleAlerta == null) {
                    Producto prod = productoDe(d.getIdProducto());
                    detalleAlerta = "<html>" + (prod != null ? prod.getNombre() : "Producto")
                        + ": recibes <b>" + Math.max(0, recibe) + " de " + pendiente
                        + "</b>. La orden quedará <b>Recibida parcial</b> (faltan "
                        + resto + " u por recibir).</html>";
                }
            }
        }
        panelAlerta.setVisible(parcial);
        if (parcial) lblAlerta.setText(detalleAlerta);

        panelBadgeResultado.removeAll();
        panelBadgeResultado.add(parcial
            ? Componentes.pill("Resultado: Recibida parcial", AZUL_FG, AZUL_BG)
            : Componentes.pill("Resultado: Recibida total", VERDE_FG, VERDE_BG));
        panelBadgeResultado.revalidate();
        panelBadgeResultado.repaint();
    }

    // ── Confirmación ─────────────────────────────────────────────────────────

    private void registrar() {
        LocalDate fecha;
        try { fecha = LocalDate.parse(txtFechaRecepcion.getText().trim(), FMT); }
        catch (Exception ex) { labelError.setText("Fecha de recepción inválida. Use dd/MM/yyyy."); return; }
        if (fecha.isAfter(LocalDate.now())) {
            labelError.setText("La fecha de recepción no puede ser futura."); return;
        }

        List<LineaRecepcion> lineas = new ArrayList<>();
        for (int i = 0; i < detalles.size(); i++) {
            DetalleOrdenCompra d = detalles.get(i);
            int pendiente = d.getCantidad() - d.getCantidadRecibida();
            if (pendiente <= 0) continue;
            int cant = parseEntero(txtCantidad[i].getText());
            if (cant < 0) { labelError.setText("Las cantidades no pueden ser negativas."); return; }
            if (cant == 0) continue;
            if (cant > pendiente) {
                labelError.setText("No puede recibir más de lo pendiente ("
                    + pendiente + " u) en " + nombreDe(d) + "."); return;
            }

            Producto prod = productoDe(d.getIdProducto());
            boolean esPerecible = prod != null && prod.isEsPerecible();
            String numeroLote = null;
            LocalDate fechaVenc = null;
            if (esPerecible) {
                numeroLote = txtLote[i].getText().trim();
                String strVenc = txtVenc[i].getText().trim();
                if (numeroLote.isEmpty() || strVenc.isEmpty()) {
                    labelError.setText(nombreDe(d) + " es perecible: requiere n° de lote y vencimiento.");
                    return;
                }
                if (!numeroLote.matches(FORMATO_LOTE)) {
                    labelError.setText("N° de lote inválido en " + nombreDe(d)
                        + ". Formato: L-AAAA-NNN (ej. L-2026-001).");
                    return;
                }
                try { fechaVenc = LocalDate.parse(strVenc, FMT); }
                catch (Exception ex) {
                    labelError.setText("Vencimiento inválido en " + nombreDe(d) + ". Use dd/MM/yyyy.");
                    return;
                }
            }
            lineas.add(new LineaRecepcion(d.getId(), d.getIdProducto(), cant,
                costoDe(d), numeroLote, fechaVenc));
        }

        if (lineas.isEmpty()) {
            labelError.setText("Ingrese al menos una línea con cantidad mayor a cero.");
            return;
        }

        // Fecha retroactiva solo si difiere de hoy (si es hoy, la BD pone now()).
        LocalDateTime fechaRecepcion = fecha.equals(LocalDate.now()) ? null : fecha.atStartOfDay();
        ResultadoCompras res = ComprasController.registrarRecepcion(
            token, oc.getId(), null, lineas, null, fechaRecepcion);

        if (res.fueExitoso()) {
            registrado = true;
            dispose();
        } else {
            labelError.setText(res.getMensaje());
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Producto productoDe(int idProducto) {
        return productos.stream().filter(p -> p.getId() == idProducto).findFirst().orElse(null);
    }

    private String nombreDe(DetalleOrdenCompra d) {
        Producto p = productoDe(d.getIdProducto());
        return p != null ? p.getNombre() : "ID " + d.getIdProducto();
    }

    /** Costo con el que ingresa el stock: el PACTADO en la OC (el precio lo puso el
     *  proveedor); solo si falta se cae al costo promedio vigente. */
    private BigDecimal costoDe(DetalleOrdenCompra d) {
        if (d.getCostoUnitario() != null && d.getCostoUnitario().signum() > 0)
            return d.getCostoUnitario();
        Producto p = productoDe(d.getIdProducto());
        return p != null ? p.getCostoPromedio() : BigDecimal.ZERO;
    }

    private boolean esCredito() {
        return proveedor != null && Proveedor.COND_CREDITO.equals(proveedor.getCondicionPago());
    }

    private int parseEntero(String s) {
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return -1; }
    }

    public boolean fueRegistrado() { return registrado; }

    /** DocumentListener compacto que delega en un Runnable. */
    private static class SimpleDoc implements DocumentListener {
        private final Runnable accion;
        SimpleDoc(Runnable accion) { this.accion = accion; }
        public void insertUpdate(DocumentEvent e)  { accion.run(); }
        public void removeUpdate(DocumentEvent e)  { accion.run(); }
        public void changedUpdate(DocumentEvent e) { accion.run(); }
    }
}

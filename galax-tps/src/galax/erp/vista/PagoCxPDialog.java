package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.CuentaPorPagar;
import galax.erp.vista.componentes.ToggleSegmentado;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * PagoCxPDialog — registro de un pago total o parcial de una cuenta por pagar
 * (RF-COM-04), espejo 1:1 de galax_pago_cxp.html: subtítulo "proveedor · OC-n°",
 * caja resumen Monto total | Ya pagado | Saldo, monto prefijado al saldo, fecha
 * editable, método de pago como toggle Efectivo/Transferencia y un preview verde
 * dinámico ("Saldo S/ X → S/ Y · La cuenta quedará Pagada/Parcial").
 * ComprasController.registrarPago descuenta el saldo y recalcula el estado en
 * una sola transacción.
 */
public class PagoCxPDialog extends JDialog {

    private static final Color LABEL     = GalaxTheme.ACCION_SECUNDARIA;
    private static final Color VERDE_BG  = new Color(0xE8, 0xF3, 0xEC);
    private static final Color VERDE_BD  = new Color(0xB7, 0xDC, 0xC4);
    private static final Color VERDE_FG  = new Color(0x1F, 0x6B, 0x3B);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final CuentaPorPagar cxp;
    private boolean registrado = false;
    private String mensajeResultado = "";

    private JTextField txtMonto, txtFecha;
    private ToggleSegmentado toggleMetodo;
    private JLabel lblPreview, labelError;
    private JPanel panelPreview;

    public PagoCxPDialog(Window owner, String token, CuentaPorPagar cxp, String nombreProveedor) {
        super(owner, "Registrar pago", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.cxp   = cxp;

        setSize(440, 430);
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(nombreProveedor), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        actualizarPreview();
    }

    // ── Cabecera: franja + título + subtítulo "proveedor · OC-n°" + cerrar ──

    private JComponent construirCabecera(String nombreProveedor) {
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
        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel titulo = new JLabel("Registrar pago");
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel sub = new JLabel(nombreProveedor + " · OC-" + cxp.getIdOrden());
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        izq.add(titulo);
        izq.add(sub);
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

        // Caja resumen: Monto total | Ya pagado | Saldo
        BigDecimal yaPagado = cxp.getMonto().subtract(cxp.getSaldo());
        JPanel resumen = new JPanel(new GridLayout(1, 3));
        resumen.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        resumen.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true), new EmptyBorder(9, 11, 9, 11)));
        resumen.setAlignmentX(Component.LEFT_ALIGNMENT);
        resumen.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        resumen.add(dato("Monto total", Fmt.soles(cxp.getMonto()), SwingConstants.LEFT, GalaxTheme.TEXTO_PRINCIPAL));
        resumen.add(dato("Ya pagado", Fmt.soles(yaPagado), SwingConstants.CENTER, GalaxTheme.TEXTO_PRINCIPAL));
        resumen.add(dato("Saldo", Fmt.soles(cxp.getSaldo()), SwingConstants.RIGHT, GalaxTheme.ACCION_PRIMARIA));
        cuerpo.add(resumen);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 14)));

        // Monto del pago + Fecha
        txtMonto = new JTextField(cxp.getSaldo().setScale(2, RoundingMode.HALF_UP).toPlainString());
        GalaxTheme.estilizarCampo(txtMonto);
        txtMonto.getDocument().addDocumentListener(new SimpleDoc(this::actualizarPreview));
        JLabel hintMonto = hint("No puede superar el saldo.");

        txtFecha = new JTextField(LocalDate.now().format(FMT));
        GalaxTheme.estilizarCampo(txtFecha);

        JPanel fila1 = new JPanel(new GridLayout(1, 2, 10, 0));
        fila1.setOpaque(false);
        fila1.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila1.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        fila1.add(campoConEtiqueta("Monto del pago (S/) *", txtMonto, hintMonto));
        fila1.add(campoConEtiqueta("Fecha *", txtFecha, null));
        cuerpo.add(fila1);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 13)));

        // Método de pago (toggle)
        toggleMetodo = new ToggleSegmentado("Efectivo", "Transferencia");
        toggleMetodo.setAlignmentX(Component.LEFT_ALIGNMENT);
        toggleMetodo.setMaximumSize(new Dimension(240, 34));
        cuerpo.add(campoConEtiqueta("Método de pago *", toggleMetodo, null));
        cuerpo.add(Box.createRigidArea(new Dimension(0, 13)));

        // Preview verde dinámico
        panelPreview = new JPanel(new BorderLayout());
        panelPreview.setBackground(VERDE_BG);
        panelPreview.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(VERDE_BD, 1, true), new EmptyBorder(9, 11, 9, 11)));
        panelPreview.setAlignmentX(Component.LEFT_ALIGNMENT);
        panelPreview.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        lblPreview = new JLabel();
        lblPreview.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPreview.setForeground(VERDE_FG);
        panelPreview.add(lblPreview, BorderLayout.CENTER);
        cuerpo.add(panelPreview);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel lblInfo = new JLabel("El pago se reflejará como egreso en el flujo de caja del período.");
        lblInfo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblInfo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(lblInfo);

        labelError = new JLabel(" ");
        labelError.setFont(GalaxTheme.FUENTE_CAPTION);
        labelError.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelError.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 7)));
        cuerpo.add(labelError);
        cuerpo.add(Box.createVerticalGlue());
        return cuerpo;
    }

    private JComponent construirPie() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnPagar = GalaxTheme.botonPrimario("Registrar pago");
        btnPagar.addActionListener(e -> pagar());
        p.add(btnCancelar);
        p.add(btnPagar);
        return p;
    }

    // ── Preview dinámico ─────────────────────────────────────────────────────

    private void actualizarPreview() {
        BigDecimal monto = parseMonto();
        if (monto == null || monto.signum() <= 0) {
            lblPreview.setText("Ingrese un monto válido.");
            return;
        }
        BigDecimal nuevoSaldo = cxp.getSaldo().subtract(monto);
        if (nuevoSaldo.signum() < 0) {
            lblPreview.setText("El monto supera el saldo pendiente.");
            return;
        }
        boolean quedaPagada = nuevoSaldo.signum() == 0;
        lblPreview.setText("Saldo " + Fmt.soles(cxp.getSaldo()) + " → " + Fmt.soles(nuevoSaldo)
            + "  ·  La cuenta quedará " + (quedaPagada ? "Pagada" : "Parcial") + ".");
    }

    // ── Confirmación ─────────────────────────────────────────────────────────

    private void pagar() {
        BigDecimal monto = parseMonto();
        if (monto == null || monto.signum() <= 0) { labelError.setText("Ingrese un monto válido."); return; }
        if (monto.compareTo(cxp.getSaldo()) > 0) {
            labelError.setText("El monto supera el saldo pendiente (" + Fmt.soles(cxp.getSaldo()) + ")."); return;
        }
        LocalDate fecha;
        try { fecha = LocalDate.parse(txtFecha.getText().trim(), FMT); }
        catch (Exception ex) { labelError.setText("Fecha inválida. Use dd/MM/yyyy."); return; }

        String metodo = "Transferencia".equals(toggleMetodo.getSeleccion()) ? "TRANSFERENCIA" : "EFECTIVO";
        ResultadoCompras res = ComprasController.registrarPago(token, cxp.getId(), monto, metodo, fecha);
        if (res.fueExitoso()) {
            registrado = true;
            mensajeResultado = res.getMensaje();
            dispose();
        } else {
            labelError.setText(res.getMensaje());
        }
    }

    private BigDecimal parseMonto() {
        try { return new BigDecimal(txtMonto.getText().trim().replace(",", ".")); }
        catch (Exception ex) { return null; }
    }

    // ── Helpers de construcción ──────────────────────────────────────────────

    private JPanel dato(String titulo, String valor, int alineacion, Color colorValor) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.setAlignmentX(alineacion == SwingConstants.RIGHT ? Component.RIGHT_ALIGNMENT
            : alineacion == SwingConstants.CENTER ? Component.CENTER_ALIGNMENT : Component.LEFT_ALIGNMENT);
        JLabel v = new JLabel(valor);
        v.setFont(GalaxTheme.FUENTE_BODY);
        v.setForeground(colorValor);
        v.setAlignmentX(t.getAlignmentX());
        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0, 2)));
        p.add(v);
        return p;
    }

    private JLabel hint(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        return l;
    }

    private JPanel campoConEtiqueta(String etiqueta, JComponent campo, JLabel hint) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(etiqueta);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(LABEL);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createRigidArea(new Dimension(0, 4)));
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        p.add(campo);
        if (hint != null) {
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(Box.createRigidArea(new Dimension(0, 3)));
            p.add(hint);
        }
        return p;
    }

    public boolean fueRegistrado() { return registrado; }

    /** Mensaje del controlador para el pie de la lista (saldo resultante). */
    public String getMensajeResultado() { return mensajeResultado; }

    /** DocumentListener compacto que delega en un Runnable. */
    private static class SimpleDoc implements DocumentListener {
        private final Runnable accion;
        SimpleDoc(Runnable accion) { this.accion = accion; }
        public void insertUpdate(DocumentEvent e)  { accion.run(); }
        public void removeUpdate(DocumentEvent e)  { accion.run(); }
        public void changedUpdate(DocumentEvent e) { accion.run(); }
    }
}

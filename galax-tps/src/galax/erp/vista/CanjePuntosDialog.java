package galax.erp.vista;

import galax.erp.controlador.FidelizacionController;
import galax.erp.dominio.Cliente;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * CanjePuntosDialog (ERP) — canje de puntos de fidelización en el POS (RF-VEN-01, F7).
 *
 * Espejo de galax_pos_canje_puntos: muestra el saldo del cliente, deja elegir cuántos
 * puntos canjear con su equivalencia en soles (puntos / puntos_por_sol_canje), valida
 * el máximo (ni más que el saldo, ni que el descuento supere el total del ticket) y
 * previsualiza el efecto sobre el total y el saldo. Devuelve los puntos a canjear y el
 * descuento en soles; el descuento se aplica al cobrar (no toca BD aquí).
 */
public class CanjePuntosDialog extends JDialog {

    private final Cliente cliente;
    private final BigDecimal totalTicket;
    private final int equiv;        // puntos que equivalen a 'solesCanje'
    private final BigDecimal solesCanje;  // soles de descuento que valen 'equiv' puntos (N puntos = S/ M)
    private final int maxPuntos;    // min(saldo, floor(total * equiv / solesCanje))

    private JTextField campoPuntos;
    private JLabel lblEquivale, lblTotalRes, lblSaldoRes, lblAviso;
    private JButton btnAplicar;

    private int puntosCanjeados = 0;
    private BigDecimal descuento = BigDecimal.ZERO;

    public CanjePuntosDialog(Frame owner, Cliente cliente, BigDecimal totalTicket,
                             FidelizacionController.Config cfg) {
        super(owner, "Canjear puntos", true);
        this.cliente = cliente;
        this.totalTicket = totalTicket;
        this.equiv = Math.max(1, cfg.puntosPorSolCanje);
        this.solesCanje = (cfg.solesPorCanje == null || cfg.solesPorCanje.signum() <= 0)
            ? BigDecimal.ONE : cfg.solesPorCanje;
        // Máximo de puntos cuyo valor no supere el total: total = puntos/equiv * solesCanje.
        int porTotal = totalTicket.multiply(BigDecimal.valueOf(equiv))
            .divide(solesCanje, 0, RoundingMode.DOWN).intValue();
        this.maxPuntos = Math.min(cliente.getSaldoPuntos(), porTotal);

        setSize(440, 430);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        getRootPane().registerKeyboardAction(e -> dispose(),
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        SwingUtilities.invokeLater(campoPuntos::requestFocusInWindow);
        recalcular();
    }

    private JPanel construirCabecera() {
        JPanel cont = new JPanel(new BorderLayout());
        cont.setBackground(GalaxTheme.FONDO_PANEL);
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        cont.add(acento, BorderLayout.NORTH);

        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE), new EmptyBorder(12, 18, 12, 18)));
        JPanel datos = new JPanel();
        datos.setLayout(new BoxLayout(datos, BoxLayout.Y_AXIS));
        datos.setOpaque(false);
        JLabel titulo = new JLabel("Canjear puntos");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel sub = new JLabel(cliente.getNombresApellidos()
            + (cliente.getDni() != null ? "  ·  DNI " + cliente.getDni() : ""));
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        datos.add(titulo); datos.add(sub);
        enc.add(datos, BorderLayout.WEST);
        cont.add(enc, BorderLayout.CENTER);
        return cont;
    }

    private JPanel construirCuerpo() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(new EmptyBorder(16, 18, 8, 18));

        // Saldo disponible
        JPanel cajaSaldo = new JPanel(new BorderLayout());
        cajaSaldo.setBackground(new Color(0xFB, 0xF1, 0xDF));
        cajaSaldo.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0xE8, 0xCF, 0x9A), 1, true), new EmptyBorder(9, 12, 9, 12)));
        cajaSaldo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        cajaSaldo.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sIzq = new JLabel("Saldo disponible");
        sIzq.setFont(GalaxTheme.FUENTE_BODY);
        sIzq.setForeground(new Color(0x85, 0x4F, 0x0B));
        JLabel sDer = new JLabel(cliente.getSaldoPuntos() + " pts · vale " + soles(valorDe(cliente.getSaldoPuntos())));
        sDer.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        sDer.setForeground(new Color(0x85, 0x4F, 0x0B));
        cajaSaldo.add(sIzq, BorderLayout.WEST);
        cajaSaldo.add(sDer, BorderLayout.EAST);
        p.add(cajaSaldo);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        // Campo de puntos a canjear
        JLabel lbl = new JLabel("Puntos a canjear:");
        lbl.setFont(GalaxTheme.FUENTE_BODY);
        lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lbl);
        p.add(Box.createRigidArea(new Dimension(0, 6)));

        JPanel fila = new JPanel(new BorderLayout(10, 0));
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoPuntos = new JTextField(String.valueOf(maxPuntos > 0 ? maxPuntos : 0));
        GalaxTheme.estilizarCampo(campoPuntos);
        campoPuntos.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        lblEquivale = new JLabel("= - S/ 0.00", SwingConstants.RIGHT);
        lblEquivale.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblEquivale.setForeground(GalaxTheme.EXITO);
        lblEquivale.setPreferredSize(new Dimension(120, 0));
        fila.add(campoPuntos, BorderLayout.CENTER);
        fila.add(lblEquivale, BorderLayout.EAST);
        p.add(fila);
        p.add(Box.createRigidArea(new Dimension(0, 5)));

        JLabel info = new JLabel("Máximo " + maxPuntos + " pts (tu saldo y el total del ticket).");
        info.setFont(GalaxTheme.FUENTE_CAPTION);
        info.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        info.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(info);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        // Previsualización del efecto
        JPanel caja = new JPanel();
        caja.setLayout(new BoxLayout(caja, BoxLayout.Y_AXIS));
        caja.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        caja.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true), new EmptyBorder(10, 12, 10, 12)));
        caja.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblTotalRes = filaInfo(caja, "Total del ticket");
        caja.add(Box.createRigidArea(new Dimension(0, 6)));
        lblSaldoRes = filaInfo(caja, "Saldo de puntos");
        p.add(caja);
        p.add(Box.createRigidArea(new Dimension(0, 8)));

        lblAviso = new JLabel(" ");
        lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
        lblAviso.setForeground(GalaxTheme.ACCION_CRITICA);
        lblAviso.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lblAviso);

        campoPuntos.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { recalcular(); }
            @Override public void removeUpdate(DocumentEvent e) { recalcular(); }
            @Override public void changedUpdate(DocumentEvent e) { recalcular(); }
        });
        return p;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE), new EmptyBorder(11, 18, 11, 18)));
        JButton cancelar = GalaxTheme.botonSecundario("Cancelar (Esc)");
        cancelar.addActionListener(e -> dispose());
        btnAplicar = GalaxTheme.botonPrimario("Aplicar canje");
        btnAplicar.addActionListener(e -> aplicar());
        pie.add(cancelar);
        pie.add(btnAplicar);
        return pie;
    }

    // ── Lógica ────────────────────────────────────────────────────────────────
    private void recalcular() {
        int p = parsePuntos();
        descuento = valorDe(Math.max(0, p));
        lblEquivale.setText("= - " + soles(descuento));
        lblTotalRes.setText(prevTotal(descuento));
        lblSaldoRes.setText(prevSaldo(Math.max(0, p)));

        String aviso = null;
        if (maxPuntos <= 0) aviso = "No hay puntos canjeables para este ticket.";
        else if (p < 0)     aviso = "Ingrese un número de puntos válido.";
        else if (p > cliente.getSaldoPuntos()) aviso = "Supera el saldo disponible del cliente.";
        else if (descuento.compareTo(totalTicket) > 0) aviso = "El descuento no puede superar el total del ticket.";
        lblAviso.setText(aviso == null ? " " : aviso);
        boolean ok = aviso == null && p > 0;
        btnAplicar.setEnabled(ok);
        btnAplicar.setText(ok ? "Aplicar canje · - " + soles(descuento) : "Aplicar canje");
    }

    private void aplicar() {
        int p = parsePuntos();
        if (p <= 0 || p > maxPuntos) return;
        puntosCanjeados = p;
        descuento = valorDe(p);
        dispose();
    }

    private int parsePuntos() {
        try { return Integer.parseInt(campoPuntos.getText().trim()); }
        catch (NumberFormatException e) { return -1; }
    }

    /** Valor en soles de n puntos = n / puntos_por_sol_canje · soles_por_canje (2 dec., a favor del negocio). */
    private BigDecimal valorDe(int n) {
        return BigDecimal.valueOf(n).multiply(solesCanje)
            .divide(BigDecimal.valueOf(equiv), 2, RoundingMode.DOWN);
    }

    private String prevTotal(BigDecimal desc) {
        BigDecimal nuevo = totalTicket.subtract(desc).max(BigDecimal.ZERO);
        return soles(totalTicket) + "  →  " + soles(nuevo);
    }

    private String prevSaldo(int p) {
        int nuevo = Math.max(0, cliente.getSaldoPuntos() - p);
        return cliente.getSaldoPuntos() + "  →  " + nuevo + " pts";
    }

    private JLabel filaInfo(JPanel cont, String etiqueta) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(etiqueta);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JLabel v = new JLabel(" ");
        v.setFont(GalaxTheme.FUENTE_BODY);
        v.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        row.add(l, BorderLayout.WEST);
        row.add(v, BorderLayout.EAST);
        cont.add(row);
        return v;
    }

    private static String soles(BigDecimal v) { return "S/ " + String.format("%.2f", v); }

    // ── Resultado ──────────────────────────────────────────────────────────────
    public int getPuntosCanjeados() { return puntosCanjeados; }
    public BigDecimal getDescuento() { return descuento != null ? descuento : BigDecimal.ZERO; }
    public boolean seAplico() { return puntosCanjeados > 0; }
}

package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.CuentaPorPagar;
import galax.erp.dominio.Pago;
import galax.erp.dominio.Proveedor;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * CuentasPorPagarView — lista de cuentas por pagar (RF-COM-04) con registro de pagos
 * totales o parciales. Administrador y Gerente.
 */
public class CuentasPorPagarView extends JFrame {

    private final String token;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private List<CuentaPorPagar> cxpsCargadas;
    private List<Proveedor> proveedores;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public CuentasPorPagarView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Cuentas por pagar");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(980, 600);
        setMinimumSize(new Dimension(820, 460));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirTabla(), BorderLayout.CENTER);
        cuerpo.add(construirBotonesAccion(), BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        JLabel status = GalaxTheme.crearStatusBar(
            "  Doble clic para ver pagos  ·  Seleccione y pulse «Registrar pago»  ·  Esc cerrar");
        add(status, BorderLayout.SOUTH);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (!isActive() || e.getID() != java.awt.event.KeyEvent.KEY_PRESSED) return false;
            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) { dispose(); return true; }
            return false;
        });

        proveedores = ComprasController.listarProveedores(token);
        cargarTabla();
        setVisible(true);
    }

    private JPanel construirEncabezado() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 24, 14, 24)));
        JLabel acento = new JLabel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setOpaque(true);
        acento.setPreferredSize(new Dimension(0, 3));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel titulo = new JLabel("Cuentas por pagar");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar");
        btnRefrescar.addActionListener(e -> cargarTabla());
        header.add(titulo, BorderLayout.WEST);
        header.add(btnRefrescar, BorderLayout.EAST);
        p.add(acento, BorderLayout.NORTH);
        p.add(header, BorderLayout.CENTER);
        return p;
    }

    private JScrollPane construirTabla() {
        String[] cols = {"ID CxP", "OC", "Monto (S/)", "Saldo (S/)", "Emisión", "Vencimiento", "Estado"};
        modeloTabla = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(26);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(55);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(60);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(6).setPreferredWidth(80);

        // Color de fila según estado
        tabla.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                if (!sel) {
                    String estado = (String) t.getValueAt(r, 6);
                    if ("PAGADA".equals(estado)) comp.setForeground(GalaxTheme.EXITO);
                    else if ("PARCIAL".equals(estado)) comp.setForeground(GalaxTheme.ADVERTENCIA);
                    else comp.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                }
                return comp;
            }
        });

        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) verPagos();
            }
        });

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        return scroll;
    }

    private JPanel construirBotonesAccion() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        p.setOpaque(false);
        JButton btnPagos = GalaxTheme.botonGhost("Ver pagos");
        btnPagos.addActionListener(e -> verPagos());
        JButton btnPagar = GalaxTheme.botonPrimario("Registrar pago");
        btnPagar.addActionListener(e -> abrirPago());
        p.add(btnPagos);
        p.add(btnPagar);
        return p;
    }

    private void cargarTabla() {
        modeloTabla.setRowCount(0);
        cxpsCargadas = ComprasController.listarCxP(token);
        for (CuentaPorPagar c : cxpsCargadas) {
            modeloTabla.addRow(new Object[]{
                c.getId(),
                "OC-" + c.getIdOrden(),
                "S/ " + c.getMonto().setScale(2),
                "S/ " + c.getSaldo().setScale(2),
                c.getFechaEmision() != null ? c.getFechaEmision().format(FMT) : "—",
                c.getFechaVencimiento() != null ? c.getFechaVencimiento().format(FMT) : "—",
                c.getEstado()
            });
        }
    }

    private void verPagos() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una cuenta."); return; }
        CuentaPorPagar cxp = cxpsCargadas.get(fila);
        List<Pago> pagos = ComprasController.listarPagosDeCxP(token, cxp.getId());

        if (pagos.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Esta cuenta aún no tiene pagos registrados.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Pagos de CxP-").append(cxp.getId())
          .append("  (OC-").append(cxp.getIdOrden()).append(")\n")
          .append("Monto: S/ ").append(cxp.getMonto().setScale(2))
          .append("  Saldo: S/ ").append(cxp.getSaldo().setScale(2)).append("\n\n");
        for (Pago pg : pagos) {
            sb.append("  • ").append(pg.getFecha().format(FMT))
              .append("  S/ ").append(pg.getMonto().setScale(2))
              .append("  ").append(pg.getMetodo()).append("\n");
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setFont(GalaxTheme.FUENTE_MONO);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(460, 200));
        JOptionPane.showMessageDialog(this, sp, "Pagos realizados", JOptionPane.PLAIN_MESSAGE);
    }

    private void abrirPago() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una cuenta."); return; }
        CuentaPorPagar cxp = cxpsCargadas.get(fila);
        if (cxp.getEstado().equals(CuentaPorPagar.PAGADA)) {
            JOptionPane.showMessageDialog(this, "Esta cuenta ya está completamente pagada.",
                "Sin saldo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        PagoCxPDialog dlg = new PagoCxPDialog(this, token, cxp);
        dlg.setVisible(true);
        if (dlg.fueRegistrado()) cargarTabla();
    }

    // ══════════════════════════════════════════════════════════════════════
    //   Dialog de pago
    // ══════════════════════════════════════════════════════════════════════

    static class PagoCxPDialog extends JDialog {

        private final String token;
        private final CuentaPorPagar cxp;
        private boolean registrado = false;

        private JTextField txtMonto;
        private JComboBox<String> cboMetodo;

        PagoCxPDialog(JFrame padre, String token, CuentaPorPagar cxp) {
            super(padre, "Registrar pago — CxP-" + cxp.getId(), true);
            this.token = token;
            this.cxp   = cxp;
            setSize(400, 260);
            setResizable(false);
            setLocationRelativeTo(padre);
            getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
            setLayout(new BorderLayout());
            add(construirFormulario(), BorderLayout.CENTER);
            add(construirBotones(), BorderLayout.SOUTH);
        }

        private JPanel construirFormulario() {
            JPanel p = new JPanel(new GridBagLayout());
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(new EmptyBorder(20, 24, 10, 24));
            GridBagConstraints g = new GridBagConstraints();
            g.fill = GridBagConstraints.HORIZONTAL;
            g.insets = new Insets(6, 4, 6, 4);

            // Info
            g.gridx = 0; g.gridy = 0; g.gridwidth = 2;
            JLabel lblInfo = new JLabel("OC-" + cxp.getIdOrden() +
                "  |  Monto: S/ " + cxp.getMonto().setScale(2) +
                "  |  Saldo: S/ " + cxp.getSaldo().setScale(2));
            lblInfo.setFont(GalaxTheme.FUENTE_BODY);
            lblInfo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            p.add(lblInfo, g);

            g.gridwidth = 1; g.gridy = 1; g.gridx = 0; g.weightx = 0.35;
            JLabel lblMonto = new JLabel("Monto a pagar (S/) *");
            lblMonto.setFont(GalaxTheme.FUENTE_BODY);
            p.add(lblMonto, g);
            g.gridx = 1; g.weightx = 0.65;
            txtMonto = new JTextField(cxp.getSaldo().setScale(2).toPlainString(), 12);
            txtMonto.setFont(GalaxTheme.FUENTE_BODY);
            p.add(txtMonto, g);

            g.gridy = 2; g.gridx = 0; g.weightx = 0.35;
            JLabel lblMetodo = new JLabel("Método de pago *");
            lblMetodo.setFont(GalaxTheme.FUENTE_BODY);
            p.add(lblMetodo, g);
            g.gridx = 1; g.weightx = 0.65;
            cboMetodo = new JComboBox<>(new String[]{"EFECTIVO", "TRANSFERENCIA"});
            cboMetodo.setFont(GalaxTheme.FUENTE_BODY);
            p.add(cboMetodo, g);

            return p;
        }

        private JPanel construirBotones() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
            JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
            btnCancelar.addActionListener(e -> dispose());
            JButton btnPagar = GalaxTheme.botonPrimario("Registrar pago");
            btnPagar.addActionListener(e -> pagar());
            p.add(btnCancelar);
            p.add(btnPagar);
            return p;
        }

        private void pagar() {
            BigDecimal monto;
            try {
                monto = new BigDecimal(txtMonto.getText().trim().replace(",", "."));
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Ingrese un monto válido.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            String metodo = (String) cboMetodo.getSelectedItem();
            ResultadoCompras res = ComprasController.registrarPago(token, cxp.getId(), monto, metodo);
            if (res.fueExitoso()) {
                registrado = true;
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Pago registrado", JOptionPane.INFORMATION_MESSAGE);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        boolean fueRegistrado() { return registrado; }
    }
}

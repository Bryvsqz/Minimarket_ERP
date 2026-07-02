package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.CuentaPorPagar;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;

/**
 * PagoCxPDialog — registro de un pago total o parcial de una cuenta por pagar
 * (RF-COM-04), espejo de galax_pago_cxp.html. Modal; lo abre CuentasPorPagarPanel.
 * ComprasController.registrarPago descuenta el saldo y recalcula el estado en una
 * sola transacción.
 */
public class PagoCxPDialog extends JDialog {

    private final String token;
    private final CuentaPorPagar cxp;
    private boolean registrado = false;

    private JTextField txtMonto;
    private JComboBox<String> cboMetodo;

    public PagoCxPDialog(Window owner, String token, CuentaPorPagar cxp) {
        super(owner, "Registrar pago — CxP-" + cxp.getId(), ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.cxp   = cxp;
        setSize(400, 260);
        setResizable(false);
        setLocationRelativeTo(owner);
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

    public boolean fueRegistrado() { return registrado; }
}

package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.Proveedor;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * ProveedorEditorDialog — alta / edición de un proveedor (RF-COM-01), espejo de
 * galax_proveedor_dialogo_edicion.html. Modal; lo abre ProveedoresPanel dentro de
 * la shell. El RUC no se cambia al editar (clave de negocio).
 */
public class ProveedorEditorDialog extends JDialog {

    private final String token;
    private final Proveedor proveedor; // null = nuevo
    private boolean guardado = false;

    private JTextField txtRuc, txtRazon, txtContacto, txtTelefono;
    private JComboBox<String> cboCond, cboEstado;

    public ProveedorEditorDialog(Window owner, String token, Proveedor proveedor) {
        super(owner, proveedor == null ? "Nuevo proveedor" : "Editar proveedor",
              ModalityType.APPLICATION_MODAL);
        this.token     = token;
        this.proveedor = proveedor;
        setSize(480, 370);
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
        g.insets = new Insets(5, 4, 5, 4);

        txtRuc      = campo(11);
        txtRazon    = campo(40);
        txtContacto = campo(40);
        txtTelefono = campo(20);
        cboCond     = new JComboBox<>(new String[]{Proveedor.COND_CONTADO, Proveedor.COND_CREDITO});
        cboEstado   = new JComboBox<>(new String[]{Proveedor.ESTADO_ACTIVO, Proveedor.ESTADO_INACTIVO});

        if (proveedor != null) {
            txtRuc.setText(proveedor.getRuc());
            txtRuc.setEditable(false); // RUC no se cambia
            txtRazon.setText(proveedor.getRazonSocial());
            txtContacto.setText(proveedor.getContacto() != null ? proveedor.getContacto() : "");
            txtTelefono.setText(proveedor.getTelefono() != null ? proveedor.getTelefono() : "");
            cboCond.setSelectedItem(proveedor.getCondicionPago());
            cboEstado.setSelectedItem(proveedor.getEstado());
        }

        int fila = 0;
        agregar(p, g, "RUC (11 dígitos)", txtRuc, fila++);
        agregar(p, g, "Razón social *", txtRazon, fila++);
        agregar(p, g, "Contacto", txtContacto, fila++);
        agregar(p, g, "Teléfono", txtTelefono, fila++);
        agregar(p, g, "Condición de pago", cboCond, fila++);
        if (proveedor != null) agregar(p, g, "Estado", cboEstado, fila++);
        return p;
    }

    private void agregar(JPanel p, GridBagConstraints g, String etiqueta, JComponent campo, int fila) {
        g.gridx = 0; g.gridy = fila; g.weightx = 0.3;
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_BODY);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        p.add(lbl, g);
        g.gridx = 1; g.weightx = 0.7;
        campo.setFont(GalaxTheme.FUENTE_BODY);
        p.add(campo, g);
    }

    private JPanel construirBotones() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> guardar());
        p.add(btnCancelar);
        p.add(btnGuardar);
        return p;
    }

    private void guardar() {
        ResultadoCompras res;
        if (proveedor == null) {
            res = ComprasController.crearProveedor(token,
                txtRuc.getText(), txtRazon.getText(),
                txtContacto.getText(), txtTelefono.getText(),
                (String) cboCond.getSelectedItem());
        } else {
            res = ComprasController.actualizarProveedor(token, proveedor.getId(),
                txtRazon.getText(), txtContacto.getText(), txtTelefono.getText(),
                (String) cboCond.getSelectedItem(), (String) cboEstado.getSelectedItem());
        }
        if (res.fueExitoso()) {
            guardado = true;
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Listo", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private JTextField campo(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setFont(GalaxTheme.FUENTE_BODY);
        return tf;
    }

    public boolean fueGuardado() { return guardado; }
}

package galax.view.admin;

import galax.controller.InventarioController;
import galax.model.dao.ProductoDAO;
import galax.model.entities.Producto;
import galax.util.GalaxTheme;
import galax.util.Validator;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * EditarProductoDialog - Edita los atributos editables de un producto
 * existente (HU-12 rediseño).
 *
 * Campos editables: código de barras, nombre, categoría, precio venta,
 * precio compra, stock, stock mínimo.
 *
 * Campos no editables: ID (mostrado), margen (calculado y mostrado en tiempo
 * real al cambiar precio venta o compra).
 *
 * La categoría se muestra como combo editable con todas las existentes;
 * si el admin escribe una nueva, se acepta y queda registrada al guardar.
 */
public class EditarProductoDialog extends JDialog {

    private final String token;
    private final int idProducto;
    private final Producto producto;

    private JTextField fCodigo, fNombre;
    private JComboBox<String> cmbCategoria;
    private JTextField fPrecioVenta, fPrecioCompra;
    private JTextField fStock, fStockMinimo;
    private JLabel lblMargen;

    private boolean exitoso = false;
    private String mensajeResultado = null;

    public EditarProductoDialog(JFrame parent, String token, int idProducto) {
        super(parent, "Editar producto", true);
        this.token = token;
        this.idProducto = idProducto;
        this.producto = ProductoDAO.buscarPorId(idProducto);

        setSize(520, 560);
        setLocationRelativeTo(parent);
        setResizable(false);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        if (producto == null) {
            add(new JLabel("Producto no encontrado.", SwingConstants.CENTER), BorderLayout.CENTER);
            return;
        }
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBotonera(), BorderLayout.SOUTH);
        actualizarMargen();
    }

    private JPanel construirCuerpo() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(20, 25, 10, 25));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.gridx = 0; gbc.gridy = 0;

        // Título
        JLabel titulo = new JLabel("Editar producto - ID " + producto.getId());
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        gbc.gridwidth = 2;
        panel.add(titulo, gbc);
        gbc.gridwidth = 1;

        gbc.gridy++;
        panel.add(etiqueta("Código de barras:"), gbc);
        gbc.gridx = 1;
        fCodigo = campoTexto(producto.getCodigoBarras());
        panel.add(fCodigo, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Nombre:"), gbc);
        gbc.gridx = 1;
        fNombre = campoTexto(producto.getNombre());
        panel.add(fNombre, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Categoría:"), gbc);
        gbc.gridx = 1;
        // Combo editable con las categorías existentes + la propia del producto
        List<String> cats = ProductoDAO.listarCategorias();
        cmbCategoria = new JComboBox<>(cats.toArray(new String[0]));
        cmbCategoria.setEditable(true);
        cmbCategoria.setSelectedItem(producto.getCategoria());
        cmbCategoria.setFont(GalaxTheme.FUENTE_BODY);
        cmbCategoria.setPreferredSize(new Dimension(220, 36));
        panel.add(cmbCategoria, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Precio venta (S/):"), gbc);
        gbc.gridx = 1;
        fPrecioVenta = campoTexto(String.format("%.2f", producto.getPrecioVenta()));
        fPrecioVenta.getDocument().addDocumentListener(actualizarMargenListener());
        panel.add(fPrecioVenta, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Precio compra (S/):"), gbc);
        gbc.gridx = 1;
        fPrecioCompra = campoTexto(String.format("%.2f", producto.getPrecioCompra()));
        fPrecioCompra.getDocument().addDocumentListener(actualizarMargenListener());
        panel.add(fPrecioCompra, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Margen (auto):"), gbc);
        gbc.gridx = 1;
        lblMargen = new JLabel("0.0 %");
        lblMargen.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblMargen.setForeground(GalaxTheme.ACCION_PRIMARIA);
        panel.add(lblMargen, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Stock:"), gbc);
        gbc.gridx = 1;
        fStock = campoTexto(String.valueOf(producto.getStock()));
        panel.add(fStock, gbc);

        gbc.gridx = 0; gbc.gridy++;
        panel.add(etiqueta("Stock mínimo:"), gbc);
        gbc.gridx = 1;
        fStockMinimo = campoTexto(String.valueOf(producto.getStockMinimo()));
        panel.add(fStockMinimo, gbc);

        return panel;
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return l;
    }

    private JTextField campoTexto(String valor) {
        JTextField f = new JTextField(valor);
        GalaxTheme.estilizarCampo(f);
        f.setPreferredSize(new Dimension(220, 34));
        return f;
    }

    private JPanel construirBotonera() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar cambios");
        btnGuardar.addActionListener(e -> guardar());
        panel.add(btnCancelar);
        panel.add(btnGuardar);
        return panel;
    }

    /**
     * DocumentListener que actualiza el margen en tiempo real al cambiar
     * precio venta o precio compra.
     */
    private javax.swing.event.DocumentListener actualizarMargenListener() {
        return new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { actualizarMargen(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { actualizarMargen(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizarMargen(); }
        };
    }

    private void actualizarMargen() {
        try {
            double pv = Double.parseDouble(fPrecioVenta.getText().trim().replace(',', '.'));
            double pc = Double.parseDouble(fPrecioCompra.getText().trim().replace(',', '.'));
            if (pc > 0) {
                double margen = ((pv - pc) / pc) * 100.0;
                lblMargen.setText(String.format("%.1f %%", margen));
                lblMargen.setForeground(margen >= 0 ? GalaxTheme.EXITO : GalaxTheme.ACCION_CRITICA);
            } else {
                lblMargen.setText("-");
                lblMargen.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            }
        } catch (Exception ex) {
            lblMargen.setText("-");
        }
    }

    private void guardar() {
        try {
            String codigo = fCodigo.getText().trim();
            String nombre = fNombre.getText().trim();
            String categoria = ((String) cmbCategoria.getEditor().getItem()).trim();
            String tPv = fPrecioVenta.getText().trim().replace(',', '.');
            String tPc = fPrecioCompra.getText().trim().replace(',', '.');
            String tSt = fStock.getText().trim();
            String tSm = fStockMinimo.getText().trim();

            if (!Validator.esDecimalValido(tPv) || !Validator.esDecimalValido(tPc)) {
                mensajeResultado = "Precios inválidos. Use formato numérico (ej. 12.50).";
                JOptionPane.showMessageDialog(this, mensajeResultado, "Datos inválidos",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            if (!Validator.esEnteroValido(tSt) || !Validator.esEnteroValido(tSm)) {
                mensajeResultado = "Stock y stock mínimo deben ser números enteros >= 0.";
                JOptionPane.showMessageDialog(this, mensajeResultado, "Datos inválidos",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }

            InventarioController.ResultadoInventario r =
                InventarioController.editarProducto(token, idProducto,
                    codigo, nombre, categoria,
                    Double.parseDouble(tPv), Double.parseDouble(tPc),
                    Integer.parseInt(tSt), Integer.parseInt(tSm));
            mensajeResultado = r.getMensaje();
            if (r.fueExitoso()) {
                exitoso = true;
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, r.getMensaje(),
                    "No se pudo guardar", JOptionPane.WARNING_MESSAGE);
            }
        } catch (Exception ex) {
            mensajeResultado = ex.getMessage();
            JOptionPane.showMessageDialog(this, ex.getMessage(),
                "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    public boolean fueExitoso() { return exitoso; }
    public String getMensajeResultado() { return mensajeResultado; }
}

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
 * IngresoMercaderiaDialog - Registra el ingreso de mercadería tras una
 * compra a proveedor (HU-GALAX-12 rediseño).
 *
 * Cambios respecto a la versión anterior:
 *   - Combo de productos incluye una opción "(+ Nuevo producto...)" que
 *     desbloquea los campos para crear uno desde cero. La creación
 *     queda en el catálogo, así el próximo ingreso ya lo encuentra.
 *   - Las categorías se eligen de un combo editable con todas las
 *     existentes. Si el admin escribe una nueva, se acepta.
 *   - Se elimina el campo "Referencia opcional".
 */
public class IngresoMercaderiaDialog extends JDialog {

    private static final String OPCION_NUEVO = "(+ Nuevo producto...)";

    private final String token;
    private JComboBox<ItemProducto> comboProducto;
    private JTextField campoCantidad;
    private JTextField campoCosto;

    // Campos extra que solo se activan al crear un producto nuevo
    private JLabel lblNuevo;
    private JTextField campoCodigoNuevo, campoNombreNuevo, campoPrecioVentaNuevo, campoStockMinNuevo;
    private JComboBox<String> comboCategoriaNuevo;

    private boolean exitoso = false;
    private String mensajeResultado = null;

    public IngresoMercaderiaDialog(JFrame parent, String token,
                                    Integer idPreseleccionado, String nombrePreseleccionado) {
        super(parent, "Registrar ingreso de mercadería", true);
        this.token = token;

        setSize(580, 720);
        setLocationRelativeTo(parent);
        setResizable(true);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        // Envolver el cuerpo en un JScrollPane porque el panel cambia de
        // tamaño según el producto sea nuevo o existente, y antes los
        // campos finales (cantidad y precio de compra) quedaban cortados.
        JScrollPane scroll = new JScrollPane(construirCuerpo(idPreseleccionado));
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        scroll.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        scroll.getViewport().setBackground(GalaxTheme.FONDO_PRINCIPAL);

        add(scroll, BorderLayout.CENTER);
        add(construirBotonera(), BorderLayout.SOUTH);

        actualizarVisibilidadCamposNuevos();
    }

    private JPanel construirCuerpo(Integer idPreseleccionado) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(20, 30, 10, 30));

        JLabel titulo = new JLabel("Ingreso de proveedor");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        titulo.setBorder(new EmptyBorder(0, 0, 14, 0));
        panel.add(titulo);

        // ---- Selector de producto (incluye Nuevo producto...) ----
        panel.add(etiquetaCampo("Producto:"));
        comboProducto = new JComboBox<>();
        comboProducto.addItem(new ItemProducto(null)); // representa "Nuevo producto..."
        for (Producto p : ProductoDAO.listarActivos()) {
            comboProducto.addItem(new ItemProducto(p));
        }
        comboProducto.setFont(GalaxTheme.FUENTE_BODY);
        comboProducto.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        comboProducto.setAlignmentX(Component.LEFT_ALIGNMENT);
        comboProducto.addActionListener(e -> actualizarVisibilidadCamposNuevos());
        if (idPreseleccionado != null) {
            for (int i = 0; i < comboProducto.getItemCount(); i++) {
                ItemProducto it = comboProducto.getItemAt(i);
                if (it.producto != null && it.producto.getId() == idPreseleccionado) {
                    comboProducto.setSelectedIndex(i);
                    break;
                }
            }
        }
        panel.add(comboProducto);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));

        // ---- Campos solo visibles al crear nuevo producto ----
        lblNuevo = new JLabel("Datos del nuevo producto:");
        lblNuevo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblNuevo.setForeground(GalaxTheme.ACCION_PRIMARIA);
        lblNuevo.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(lblNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));

        panel.add(etiquetaCampo("Código de barras:"));
        campoCodigoNuevo = nuevoCampo();
        panel.add(campoCodigoNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        panel.add(etiquetaCampo("Nombre:"));
        campoNombreNuevo = nuevoCampo();
        panel.add(campoNombreNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        panel.add(etiquetaCampo("Categoría:"));
        List<String> cats = ProductoDAO.listarCategorias();
        comboCategoriaNuevo = new JComboBox<>(cats.toArray(new String[0]));
        comboCategoriaNuevo.setEditable(true);
        comboCategoriaNuevo.setFont(GalaxTheme.FUENTE_BODY);
        comboCategoriaNuevo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        comboCategoriaNuevo.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(comboCategoriaNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        panel.add(etiquetaCampo("Precio venta (S/):"));
        campoPrecioVentaNuevo = nuevoCampo();
        panel.add(campoPrecioVentaNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        panel.add(etiquetaCampo("Stock mínimo:"));
        campoStockMinNuevo = nuevoCampo();
        campoStockMinNuevo.setText("5");
        panel.add(campoStockMinNuevo);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));

        // ---- Datos del ingreso (siempre visibles) ----
        JLabel lblIngreso = new JLabel("Datos del ingreso:");
        lblIngreso.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblIngreso.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblIngreso.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(lblIngreso);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));

        panel.add(etiquetaCampo("Cantidad ingresada:"));
        campoCantidad = nuevoCampo();
        panel.add(campoCantidad);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        panel.add(etiquetaCampo("Precio compra unitario (S/):"));
        campoCosto = nuevoCampo();
        panel.add(campoCosto);

        return panel;
    }

    private JLabel etiquetaCampo(String texto) {
        JLabel lbl = new JLabel(texto);
        lbl.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        lbl.setBorder(new EmptyBorder(0, 0, 4, 0));
        return lbl;
    }

    private JTextField nuevoCampo() {
        JTextField f = new JTextField();
        GalaxTheme.estilizarCampo(f);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        return f;
    }

    private void actualizarVisibilidadCamposNuevos() {
        boolean nuevo = esNuevoProducto();
        lblNuevo.setVisible(nuevo);
        campoCodigoNuevo.setVisible(nuevo);
        campoNombreNuevo.setVisible(nuevo);
        comboCategoriaNuevo.setVisible(nuevo);
        campoPrecioVentaNuevo.setVisible(nuevo);
        campoStockMinNuevo.setVisible(nuevo);
        revalidate();
        repaint();
    }

    private boolean esNuevoProducto() {
        ItemProducto sel = (ItemProducto) comboProducto.getSelectedItem();
        return sel == null || sel.producto == null;
    }

    private JPanel construirBotonera() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());

        JButton btnGuardar = GalaxTheme.botonPrimario("Registrar ingreso");
        btnGuardar.addActionListener(e -> guardar());

        panel.add(btnCancelar);
        panel.add(btnGuardar);
        return panel;
    }

    private void guardar() {
        String txtCant = campoCantidad.getText().trim();
        String txtCosto = campoCosto.getText().trim().replace(',', '.');
        if (!Validator.esEnteroValido(txtCant)) {
            mensajeResultado = "La cantidad debe ser un número entero positivo.";
            JOptionPane.showMessageDialog(this, mensajeResultado, "Cantidad inválida",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cantidad = Integer.parseInt(txtCant);
        if (!Validator.esDecimalValido(txtCosto)) {
            mensajeResultado = "El precio de compra debe ser un número válido.";
            JOptionPane.showMessageDialog(this, mensajeResultado, "Costo inválido",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        double costo = Double.parseDouble(txtCosto);

        if (esNuevoProducto()) {
            crearYRegistrar(cantidad, costo);
        } else {
            registrarEnExistente(cantidad, costo);
        }
    }

    private void crearYRegistrar(int cantidad, double costo) {
        String codigo = campoCodigoNuevo.getText().trim();
        String nombre = campoNombreNuevo.getText().trim();
        String categoria = ((String) comboCategoriaNuevo.getEditor().getItem()).trim();
        String txtPv = campoPrecioVentaNuevo.getText().trim().replace(',', '.');
        String txtSm = campoStockMinNuevo.getText().trim();

        if (codigo.isEmpty() || nombre.isEmpty() || categoria.isEmpty()) {
            mensajeResultado = "Complete código, nombre y categoría del producto nuevo.";
            JOptionPane.showMessageDialog(this, mensajeResultado, "Datos incompletos",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!Validator.esDecimalValido(txtPv)) {
            mensajeResultado = "Precio de venta inválido.";
            JOptionPane.showMessageDialog(this, mensajeResultado, "Datos inválidos",
                JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!Validator.esEnteroValido(txtSm)) {
            mensajeResultado = "Stock mínimo inválido.";
            JOptionPane.showMessageDialog(this, mensajeResultado, "Datos inválidos",
                JOptionPane.WARNING_MESSAGE);
            return;
        }

        InventarioController.ResultadoInventario r = InventarioController.crearProducto(
            token, codigo, nombre, categoria,
            Double.parseDouble(txtPv), costo,
            cantidad, Integer.parseInt(txtSm));
        mensajeResultado = r.getMensaje();
        if (r.fueExitoso()) {
            exitoso = true;
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo crear el producto", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void registrarEnExistente(int cantidad, double costo) {
        ItemProducto sel = (ItemProducto) comboProducto.getSelectedItem();
        InventarioController.ResultadoInventario r =
            InventarioController.registrarIngreso(token, sel.producto.getId(), cantidad, costo);
        mensajeResultado = r.getMensaje();
        if (r.fueExitoso()) {
            exitoso = true;
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo registrar el ingreso", JOptionPane.WARNING_MESSAGE);
        }
    }

    public boolean fueExitoso() { return exitoso; }
    public String getMensajeResultado() { return mensajeResultado; }

    private static class ItemProducto {
        final Producto producto;
        ItemProducto(Producto p) { this.producto = p; }
        @Override public String toString() {
            return producto == null ? OPCION_NUEVO
                : producto.getNombre() + "  (Stock: " + producto.getStock() + ")";
        }
    }
}

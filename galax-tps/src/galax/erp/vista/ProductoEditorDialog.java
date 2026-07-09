package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * ProductoEditorDialog — alta/edición de un producto del catálogo (Núcleo). Estilo de
 * los mockups (barra de acento burdeos, campos etiquetados, pie con Cancelar/Guardar),
 * coherente con PromocionEditorDialog. Reemplaza el antiguo formulario JOptionPane.
 *
 * En edición el código de barras se muestra en solo lectura (la actualización del ERP
 * no lo cambia). El costo promedio también es de solo lectura: es un dato DERIVADO que
 * se recalcula en cada recepción de OC (InventarioController.aplicarEntradaStock).
 * El estado (ACTIVO/INACTIVO) no se toca aquí: se alterna con doble clic en la tabla
 * del catálogo.
 */
public class ProductoEditorDialog extends JDialog {

    private final String token;
    private final Producto original;   // null en alta
    private final List<Categoria> categorias;
    private final Runnable onSaved;

    private JTextField txtCodigo;
    private JTextField txtNombre;
    private JComboBox<ItemCat> cmbCategoria;
    private JTextField txtPrecio;
    private JTextField txtCosto;
    private JTextField txtStockMin;
    private JCheckBox chkPerecible;
    private JCheckBox chkSinCodigo;   // solo en alta: productos a granel/caseros sin código de barras

    public ProductoEditorDialog(Window owner, String token, Producto original,
                                List<Categoria> categorias, Runnable onSaved) {
        super(owner, original == null ? "Nuevo producto" : "Editar producto",
              ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.original = original;
        this.categorias = categorias;
        this.onSaved = onSaved;

        setSize(460, 520);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        construir();
    }

    private void construir() {
        setLayout(new BorderLayout());
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        add(acento, BorderLayout.NORTH);

        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(16, 18, 8, 18));

        cuerpo.add(etiqueta("Código de barras *"));
        txtCodigo = campo(original == null ? "" : original.getCodigoBarras());
        if (original != null) {
            txtCodigo.setEditable(false);
            txtCodigo.setBackground(GalaxTheme.FONDO_ALTERNO);
            txtCodigo.setToolTipText("El código de barras no se modifica al editar.");
        }
        cuerpo.add(txtCodigo);
        if (original == null) {
            // Productos sueltos/caseros perecibles (ajos, dulces naturales) sin código de barras:
            // se les genera un código interno único (INT-…) y se gestionan por lote/vencimiento.
            chkSinCodigo = new JCheckBox("Sin código de barras (producto a granel / casero)");
            chkSinCodigo.setFont(GalaxTheme.FUENTE_CAPTION);
            chkSinCodigo.setOpaque(false);
            chkSinCodigo.setAlignmentX(Component.LEFT_ALIGNMENT);
            chkSinCodigo.addActionListener(e -> {
                boolean sin = chkSinCodigo.isSelected();
                txtCodigo.setText("");
                txtCodigo.setEnabled(!sin);
                txtCodigo.putClientProperty("JTextField.placeholderText",
                    sin ? "Se generará un código interno automáticamente" : null);
                if (sin && chkPerecible != null) chkPerecible.setSelected(true);
            });
            cuerpo.add(Box.createRigidArea(new Dimension(0, 5)));
            cuerpo.add(chkSinCodigo);
        }
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        cuerpo.add(etiqueta("Nombre *"));
        txtNombre = campo(original == null ? "" : original.getNombre());
        cuerpo.add(txtNombre);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        cuerpo.add(etiqueta("Categoría *"));
        cmbCategoria = new JComboBox<>();
        for (Categoria c : categorias) cmbCategoria.addItem(new ItemCat(c.getId(), c.getNombre()));
        cmbCategoria.setFont(GalaxTheme.FUENTE_BODY);
        cmbCategoria.setAlignmentX(Component.LEFT_ALIGNMENT);
        cmbCategoria.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        if (original != null) seleccionarCat(original.getIdCategoria());
        cuerpo.add(cmbCategoria);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        JPanel fila = filaDoble();
        txtPrecio = campoCorto();
        txtCosto = campoCorto();
        if (original != null) {
            txtPrecio.setText(original.getPrecioVenta().setScale(2).toPlainString());
            txtCosto.setText(original.getCostoPromedio().toPlainString());
        } else {
            txtCosto.setText("0.00");
        }
        // Dato derivado: el costo promedio se recalcula solo en la recepción de OC.
        txtCosto.setEditable(false);
        txtCosto.setBackground(GalaxTheme.FONDO_ALTERNO);
        txtCosto.setToolTipText("Dato derivado: se recalcula en cada recepción de mercadería.");
        fila.add(bloque("Precio venta (S/) *", txtPrecio));
        fila.add(bloque("Costo promedio (S/)", txtCosto));
        cuerpo.add(fila);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        cuerpo.add(etiqueta("Stock mínimo"));
        txtStockMin = campoCorto();
        txtStockMin.setText(original == null ? "0" : String.valueOf(original.getStockMinimo()));
        cuerpo.add(txtStockMin);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        chkPerecible = new JCheckBox("Es perecible (gestiona lotes y vencimiento — FEFO)");
        chkPerecible.setFont(GalaxTheme.FUENTE_BODY);
        chkPerecible.setOpaque(false);
        chkPerecible.setAlignmentX(Component.LEFT_ALIGNMENT);
        chkPerecible.setSelected(original != null && original.isEsPerecible());
        cuerpo.add(chkPerecible);

        cuerpo.add(Box.createVerticalGlue());
        add(cuerpo, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        JButton cancelar = GalaxTheme.botonSecundario("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton guardar = GalaxTheme.botonPrimario(original == null ? "Crear producto" : "Guardar cambios");
        guardar.addActionListener(e -> guardar());
        pie.add(cancelar);
        pie.add(guardar);
        return pie;
    }

    private void guardar() {
        String nombre = txtNombre.getText().trim();
        ItemCat cat = (ItemCat) cmbCategoria.getSelectedItem();
        if (cat == null) { avisar("Seleccione una categoría."); return; }
        BigDecimal precio;
        int stockMin;
        try {
            precio = new BigDecimal(txtPrecio.getText().trim());
            stockMin = txtStockMin.getText().isBlank() ? 0 : Integer.parseInt(txtStockMin.getText().trim());
        } catch (NumberFormatException ex) {
            avisar("Precio o stock mínimo con formato inválido.");
            return;
        }
        // El costo promedio no se edita aquí: se conserva el vigente (o 0 en el alta).
        BigDecimal costo = original != null ? original.getCostoPromedio() : BigDecimal.ZERO;

        // Código de barras: si el producto es a granel/casero, se genera uno interno único.
        String codigo = txtCodigo.getText().trim();
        if (original == null && chkSinCodigo != null && chkSinCodigo.isSelected()) {
            codigo = "INT-" + System.currentTimeMillis();
        }

        ResultadoInventario r;
        if (original == null) {
            r = InventarioController.crearProducto(token, codigo, nombre,
                cat.id, precio, costo, stockMin, chkPerecible.isSelected());
        } else {
            r = InventarioController.actualizarProducto(token, original.getId(), nombre, cat.id,
                precio, costo, stockMin, chkPerecible.isSelected(), null);
        }

        if (r.fueExitoso()) {
            if (onSaved != null) onSaved.run();
            dispose();
        } else {
            avisar(r.getMensaje());
        }
    }

    private void avisar(String msg) {
        JOptionPane.showMessageDialog(this, msg, getTitle(), JOptionPane.WARNING_MESSAGE);
    }

    private void seleccionarCat(int idCat) {
        for (int i = 0; i < cmbCategoria.getItemCount(); i++)
            if (cmbCategoria.getItemAt(i).id == idCat) { cmbCategoria.setSelectedIndex(i); return; }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────

    private JPanel filaDoble() {
        JPanel f = new JPanel(new GridLayout(1, 2, 10, 0));
        f.setOpaque(false);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        return f;
    }

    private JPanel bloque(String etq, JComponent campo) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(etiqueta(etq));
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(campo);
        return p;
    }

    private JLabel etiqueta(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(new Color(0x49, 0x50, 0x57));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 0, 4, 3));
        return l;
    }

    private JTextField campo(String val) {
        JTextField f = new JTextField(val);
        GalaxTheme.estilizarCampo(f);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    private JTextField campoCorto() {
        JTextField f = new JTextField();
        GalaxTheme.estilizarCampo(f);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    /** Item del combo de categorías (id + nombre legible). */
    private static class ItemCat {
        final int id; final String nombre;
        ItemCat(int id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }
}

package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Proveedor;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * OrdenCompraEditorDialog — editor de una OC nueva (RF-COM-02), espejo de
 * galax_orden_compra_editor.html. Modal; lo abre OrdenesCompraPanel dentro de la
 * shell. La regla del umbral la aplica ComprasController.crearOrden: sobre el
 * umbral queda PENDIENTE_APROBACION (la resuelve el Gerente), debajo se aprueba sola.
 */
public class OrdenCompraEditorDialog extends JDialog {

    private final String token;
    private final List<Proveedor> proveedores;
    private boolean guardado = false;

    private JComboBox<String> cboProveedor;
    private DefaultTableModel modeloLineas;
    private JTable tablaLineas;
    private List<Producto> productos;

    public OrdenCompraEditorDialog(Window owner, String token, List<Proveedor> proveedores) {
        super(owner, "Nueva orden de compra", ModalityType.APPLICATION_MODAL);
        this.token       = token;
        this.proveedores = proveedores;
        this.productos   = InventarioController.listarProductos(token);
        setSize(750, 520);
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBotones(), BorderLayout.SOUTH);
    }

    private JPanel construirCuerpo() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(new EmptyBorder(16, 20, 8, 20));

        // Selección de proveedor
        JPanel cabecera = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        cabecera.setOpaque(false);
        String[] noms = proveedores.stream().map(pr -> pr.getId() + " — " + pr.getRazonSocial())
            .toArray(String[]::new);
        cboProveedor = new JComboBox<>(noms);
        cboProveedor.setFont(GalaxTheme.FUENTE_BODY);
        cboProveedor.setPreferredSize(new Dimension(340, 28));
        cabecera.add(new JLabel("Proveedor:"));
        cabecera.add(cboProveedor);
        p.add(cabecera, BorderLayout.NORTH);

        // Tabla de líneas
        String[] cols = {"Producto", "Cantidad"};
        modeloLineas = new DefaultTableModel(cols, 0);
        tablaLineas = new JTable(modeloLineas);
        tablaLineas.setFont(GalaxTheme.FUENTE_BODY);
        tablaLineas.setRowHeight(26);
        tablaLineas.getColumnModel().getColumn(0).setPreferredWidth(420);
        tablaLineas.getColumnModel().getColumn(1).setPreferredWidth(80);
        // Combo de productos en la columna 0
        String[] nombresProductos = productos.stream().map(pr -> pr.getId() + " — " + pr.getNombre())
            .toArray(String[]::new);
        JComboBox<String> comboProd = new JComboBox<>(nombresProductos);
        comboProd.setFont(GalaxTheme.FUENTE_BODY);
        tablaLineas.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(comboProd));

        JScrollPane scroll = new JScrollPane(tablaLineas);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));

        JPanel panelLineas = new JPanel(new BorderLayout(0, 6));
        panelLineas.setOpaque(false);

        JPanel ctrlLineas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        ctrlLineas.setOpaque(false);
        JButton btnAgregar = GalaxTheme.botonSecundario("+ Agregar línea");
        btnAgregar.addActionListener(e -> {
            if (!productos.isEmpty()) {
                Producto pr = productos.get(0);
                modeloLineas.addRow(new Object[]{pr.getId() + " — " + pr.getNombre(), 1});
            }
        });
        JButton btnEliminar = GalaxTheme.botonGhost("Eliminar línea");
        btnEliminar.addActionListener(e -> {
            int fila = tablaLineas.getSelectedRow();
            if (fila >= 0) modeloLineas.removeRow(fila);
        });
        ctrlLineas.add(btnAgregar);
        ctrlLineas.add(btnEliminar);

        panelLineas.add(scroll, BorderLayout.CENTER);
        panelLineas.add(ctrlLineas, BorderLayout.SOUTH);
        p.add(panelLineas, BorderLayout.CENTER);

        // Aviso umbral
        BigDecimal umbral = ComprasController.obtenerUmbralPublico(token);
        JLabel lblAviso = new JLabel("Órdenes superiores a S/ " + umbral.setScale(2)
            + " requieren aprobación del Gerente. Precio de referencia: costo promedio actual.");
        lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
        lblAviso.setForeground(GalaxTheme.ADVERTENCIA);
        p.add(lblAviso, BorderLayout.SOUTH);

        return p;
    }

    private JPanel construirBotones() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Crear orden");
        btnGuardar.addActionListener(e -> crear());
        p.add(btnCancelar);
        p.add(btnGuardar);
        return p;
    }

    private void crear() {
        if (tablaLineas.isEditing()) tablaLineas.getCellEditor().stopCellEditing();
        int idxProv = cboProveedor.getSelectedIndex();
        if (idxProv < 0 || proveedores.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Seleccione un proveedor."); return;
        }
        int idProveedor = proveedores.get(idxProv).getId();

        List<int[]> lineas = new ArrayList<>();
        for (int i = 0; i < modeloLineas.getRowCount(); i++) {
            Object val = modeloLineas.getValueAt(i, 0);
            if (val == null) continue;
            String strProd = val.toString();
            int idProd;
            try { idProd = Integer.parseInt(strProd.split(" — ")[0].trim()); }
            catch (Exception ex) { continue; }
            Object cantObj = modeloLineas.getValueAt(i, 1);
            int cant = 1;
            try { cant = Integer.parseInt(cantObj.toString()); } catch (Exception ex) {}
            lineas.add(new int[]{idProd, cant});
        }
        if (lineas.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Agregue al menos una línea."); return;
        }

        ResultadoCompras res = ComprasController.crearOrden(token, idProveedor, lineas);
        if (res.fueExitoso()) {
            guardado = true;
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Orden creada", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean fueGuardado() { return guardado; }
}

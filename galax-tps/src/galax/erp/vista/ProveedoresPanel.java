package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * ProveedoresPanel — pestaña "Proveedores" del módulo Compras (Must RF-COM-01),
 * espejo de galax_proveedores_lista.html. Panel in-shell: reemplaza al antiguo
 * JFrame ProveedoresView. Administrador: alta y edición (diálogo modal
 * {@link ProveedorEditorDialog}); Gerente: solo consulta.
 *
 * La búsqueda es EN VIVO: se carga el maestro una vez y se filtra en memoria por
 * razón social o RUC, igual que el Catálogo de Inventario.
 */
public class ProveedoresPanel extends JPanel {

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JLabel labelMensaje;

    /** Maestro completo cargado una vez; se filtra en memoria al escribir. */
    private List<Proveedor> todos = new ArrayList<>();
    /** Proveedores visibles, alineados 1:1 con las filas de la tabla. */
    private final List<Proveedor> filtrados = new ArrayList<>();

    public ProveedoresPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(labelMensaje, BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Maestro de proveedores");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        campoBusqueda = new JTextField();
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText", "Buscar por razón social o RUC…");
        campoBusqueda.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filtrar(); }
            public void removeUpdate(DocumentEvent e) { filtrar(); }
            public void changedUpdate(DocumentEvent e) { filtrar(); }
        });

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        if (esAdmin) {
            JButton btnEditar = GalaxTheme.botonSecundario("Editar");
            btnEditar.addActionListener(e -> editarSeleccionado());
            derecha.add(btnEditar);

            JButton btnNuevo = GalaxTheme.botonPrimario("Nuevo proveedor");
            btnNuevo.addActionListener(e -> abrirEditor(null));
            derecha.add(btnNuevo);
        }

        barra.add(titulo, BorderLayout.WEST);
        barra.add(campoBusqueda, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"ID", "RUC", "Razón social", "Contacto", "Teléfono", "Cond. pago", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {45, 105, 260, 130, 95, 90, 80};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        if (esAdmin) {
            tabla.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) editarSeleccionado();
                }
            });
        }

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
        todos = ComprasController.listarProveedores(token);
        filtrar();
    }

    private void filtrar() {
        String q = campoBusqueda.getText().trim().toLowerCase();
        modeloTabla.setRowCount(0);
        filtrados.clear();
        for (Proveedor p : todos) {
            if (!q.isEmpty()
                && !p.getRazonSocial().toLowerCase().contains(q)
                && !p.getRuc().contains(q)) continue;
            filtrados.add(p);
            modeloTabla.addRow(new Object[]{
                p.getId(), p.getRuc(), p.getRazonSocial(),
                p.getContacto() != null ? p.getContacto() : "—",
                p.getTelefono() != null ? p.getTelefono() : "—",
                p.getCondicionPago(), p.getEstado()
            });
        }
        labelMensaje.setText(filtrados.size() + " de " + todos.size() + " proveedor(es)"
            + (esAdmin ? "  ·  doble clic para editar" : "  ·  solo consulta"));
    }

    private void editarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filtrados.size()) {
            labelMensaje.setText("Seleccione un proveedor primero.");
            return;
        }
        abrirEditor(filtrados.get(fila));
    }

    private void abrirEditor(Proveedor proveedor) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        ProveedorEditorDialog dlg = new ProveedorEditorDialog(owner, token, proveedor);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) cargar();
    }
}

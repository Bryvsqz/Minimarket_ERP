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
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ProveedoresPanel — pestaña "Proveedores" del módulo Compras (Must RF-COM-01),
 * espejo 1:1 de galax_proveedores_lista.html: búsqueda en vivo + filtro por estado
 * (Activos por defecto) + tabla Razón social · RUC · Pago · Prod. · Estado (badge)
 * · Acción (editar / inactivar-reactivar). La edición es por doble clic o por el
 * icono ✎; los proveedores no se eliminan: se inactivan (borrado lógico).
 * Administrador: alta, edición y estado; Gerente: solo consulta.
 */
public class ProveedoresPanel extends JPanel {

    private static final Color VERDE_BG = new Color(0xE6, 0xF2, 0xEB);
    private static final Color VERDE_FG = new Color(0x1F, 0x6B, 0x3B);
    private static final Color GRIS_BG  = new Color(0xF1, 0xF2, 0xF4);

    private static final int COL_ESTADO = 4;
    private static final int COL_ACCION = 5;

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JComboBox<String> cboEstado;
    private JLabel labelMensaje;

    /** Maestro completo cargado una vez; se filtra en memoria al escribir. */
    private List<Proveedor> todos = new ArrayList<>();
    /** Proveedores visibles, alineados 1:1 con las filas de la tabla. */
    private final List<Proveedor> filtrados = new ArrayList<>();
    /** Nº de productos vinculados por proveedor (columna "Prod."). */
    private Map<Integer, Integer> conteoProductos = Map.of();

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

    /** Barra del mockup: búsqueda (flexible) + filtro de estado + Nuevo proveedor. */
    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(8, 0));
        barra.setOpaque(false);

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
        cboEstado = new JComboBox<>(new String[]{"Activos", "Inactivos", "Todos"});
        cboEstado.setFont(GalaxTheme.FUENTE_BODY);
        cboEstado.addActionListener(e -> filtrar());
        derecha.add(cboEstado);
        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("Nuevo proveedor");
            btnNuevo.addActionListener(e -> abrirEditor(null));
            derecha.add(btnNuevo);
        }

        barra.add(campoBusqueda, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"Razón social", "RUC", "Pago", "Prod.", "Estado", "Acción"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {260, 100, 75, 50, 80, 64};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        // Filas inactivas en gris (como el mockup); Prod. centrado.
        DefaultTableCellRenderer base = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int fila, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
                boolean inactivo = fila < filtrados.size()
                    && Proveedor.ESTADO_INACTIVO.equals(filtrados.get(fila).getEstado());
                c.setForeground(inactivo ? GalaxTheme.TEXTO_TERCIARIO : GalaxTheme.TEXTO_PRINCIPAL);
                setHorizontalAlignment(col == 3 ? SwingConstants.CENTER : SwingConstants.LEFT);
                return c;
            }
        };
        for (int i = 0; i <= 3; i++) tabla.getColumnModel().getColumn(i).setCellRenderer(base);
        tabla.getColumnModel().getColumn(COL_ESTADO).setCellRenderer(new EstadoRenderer());
        tabla.getColumnModel().getColumn(COL_ACCION).setCellRenderer(new AccionRenderer());

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila < 0 || fila >= filtrados.size() || !esAdmin) return;
                int col = tabla.columnAtPoint(e.getPoint());
                if (col == COL_ACCION) {
                    accionEnFila(fila, e);
                } else if (e.getClickCount() == 2) {
                    abrirEditor(filtrados.get(fila));
                }
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    /** Columna Acción: activo → ✎ (editar) y ⊘ (inactivar); inactivo → ↺ (reactivar). */
    private void accionEnFila(int fila, MouseEvent e) {
        Proveedor p = filtrados.get(fila);
        if (Proveedor.ESTADO_INACTIVO.equals(p.getEstado())) {
            cambiarEstado(p, Proveedor.ESTADO_ACTIVO);
            return;
        }
        Rectangle celda = tabla.getCellRect(fila, COL_ACCION, false);
        boolean sobreInactivar = e.getX() > celda.x + celda.width - 30;   // icono de la derecha
        if (sobreInactivar) cambiarEstado(p, Proveedor.ESTADO_INACTIVO);
        else abrirEditor(p);
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
        todos = ComprasController.listarProveedores(token);
        conteoProductos = ComprasController.contarProductosPorProveedor(token);
        filtrar();
    }

    private void filtrar() {
        String q = campoBusqueda.getText().trim().toLowerCase();
        String modo = (String) cboEstado.getSelectedItem();
        modeloTabla.setRowCount(0);
        filtrados.clear();
        int activos = 0;
        for (Proveedor p : todos) {
            if (Proveedor.ESTADO_ACTIVO.equals(p.getEstado())) activos++;
            if ("Activos".equals(modo)   && !Proveedor.ESTADO_ACTIVO.equals(p.getEstado()))   continue;
            if ("Inactivos".equals(modo) && !Proveedor.ESTADO_INACTIVO.equals(p.getEstado())) continue;
            if (!q.isEmpty()
                && !p.getRazonSocial().toLowerCase().contains(q)
                && !p.getRuc().contains(q)) continue;
            filtrados.add(p);
            modeloTabla.addRow(new Object[]{
                p.getRazonSocial(), p.getRuc(),
                Proveedor.COND_CREDITO.equals(p.getCondicionPago()) ? "Crédito" : "Contado",
                conteoProductos.getOrDefault(p.getId(), 0),
                p.getEstado(), ""
            });
        }
        labelMensaje.setText(todos.size() + " proveedor(es)  ·  " + activos + " activo(s)  ·  "
            + (todos.size() - activos) + " inactivo(s)   •   los proveedores no se eliminan: "
            + "se inactivan para conservar trazabilidad");
    }

    private void cambiarEstado(Proveedor p, String nuevoEstado) {
        ComprasController.ResultadoCompras res =
            ComprasController.cambiarEstadoProveedor(token, p.getId(), nuevoEstado);
        if (res.fueExitoso()) cargar();
        labelMensaje.setText(res.getMensaje());
    }

    private void abrirEditor(Proveedor proveedor) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        ProveedorEditorDialog dlg = new ProveedorEditorDialog(owner, token, proveedor);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) cargar();
    }

    // ── Renderers ────────────────────────────────────────────────────────────

    /** Badge de estado: "Activo" verde / "Inactivo" gris, como el mockup. */
    private class EstadoRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            boolean activo = Proveedor.ESTADO_ACTIVO.equals(v);
            JLabel pill = Componentes.pill(activo ? "Activo" : "Inactivo",
                activo ? VERDE_FG : GalaxTheme.TEXTO_SECUNDARIO,
                activo ? VERDE_BG : GRIS_BG);
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            wrap.add(pill);
            return wrap;
        }
    }

    /** Iconos de acción (solo admin): ✎ editar · ⊘ inactivar / ↺ reactivar. */
    private class AccionRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 7));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            if (esAdmin && fila < filtrados.size()) {
                boolean activo = Proveedor.ESTADO_ACTIVO.equals(filtrados.get(fila).getEstado());
                if (activo) {
                    wrap.add(icono("✎", "Editar"));
                    wrap.add(icono("⊘", "Inactivar"));
                } else {
                    wrap.add(icono("↺", "Reactivar"));
                }
            }
            return wrap;
        }

        private JLabel icono(String glifo, String tooltip) {
            JLabel l = new JLabel(glifo);
            l.setFont(new Font("Segoe UI", Font.PLAIN, 14));
            l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            l.setToolTipText(tooltip);
            return l;
        }
    }
}

package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * CatalogoPanel — pestaña "Catálogo" del módulo Inventario (Núcleo; hereda el TPS
 * InventarioView/EditarProductoDialog). Administrador: CRUD completo; Cajero/Gerente:
 * solo consulta. Panel in-shell (no abre ventanas para navegar); el alta y la edición
 * usan un diálogo modal ({@link ProductoEditorDialog}) con el estilo de los mockups.
 *
 * La búsqueda es EN VIVO: se carga el catálogo una vez y se filtra en memoria mientras
 * se escribe (por nombre o código), igual que Clientes/Promociones en Ventas. Todos
 * los atributos van como columna; el estado se alterna con doble clic.
 */
public class CatalogoPanel extends JPanel {

    private static final int COL_ESTADO = 9;

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JLabel labelMensaje;

    private List<Categoria> categorias;
    /** Catálogo completo cargado una vez; se filtra en memoria al escribir. */
    private List<Producto> todos = new ArrayList<>();
    /** Productos visibles, alineados 1:1 con las filas de la tabla (tras el filtro). */
    private final List<Producto> filtrados = new ArrayList<>();

    public CatalogoPanel(String token) {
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

        categorias = InventarioController.listarCategorias(token);
        cargar();
    }

    // ── Construcción ─────────────────────────────────────────────────────────

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Catálogo de productos");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        campoBusqueda = new JTextField();
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText", "Buscar por nombre o código de barras…");
        campoBusqueda.getDocument().addDocumentListener(new SimpleDoc(this::filtrar));

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        if (esAdmin) {
            JButton btnEditar = GalaxTheme.botonSecundario("Editar");
            btnEditar.addActionListener(e -> editarSeleccionado());
            derecha.add(btnEditar);

            JButton btnNuevo = GalaxTheme.botonPrimario("Nuevo producto");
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
            new Object[]{"ID", "Código", "Nombre", "Categoría", "Precio venta",
                         "Costo prom.", "Stock", "Stock mín.", "Perecible", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {45, 105, 220, 110, 95, 95, 65, 75, 75, 90};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        tabla.getColumnModel().getColumn(COL_ESTADO).setCellRenderer(new EstadoRenderer());

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2) return;
                int fila = tabla.rowAtPoint(e.getPoint());
                int col  = tabla.columnAtPoint(e.getPoint());
                if (fila < 0 || fila >= filtrados.size()) return;
                tabla.setRowSelectionInterval(fila, fila);
                if (!esAdmin) return;
                if (col == COL_ESTADO) cambiarEstado();      // doble clic en Estado → alterna
                else abrirEditor(filtrados.get(fila));       // doble clic en el resto → edita
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Carga el catálogo completo desde la BD (una vez / tras un alta o edición). */
    private void cargar() {
        todos = InventarioController.listarProductos(token);
        filtrar();
    }

    /** Filtra en memoria por el texto escrito (nombre o código); no vuelve a la BD. */
    private void filtrar() {
        String q = campoBusqueda.getText().trim().toLowerCase();
        modeloTabla.setRowCount(0);
        filtrados.clear();
        for (Producto p : todos) {
            if (!q.isEmpty()
                && !p.getNombre().toLowerCase().contains(q)
                && !p.getCodigoBarras().toLowerCase().contains(q)) continue;
            filtrados.add(p);
            modeloTabla.addRow(new Object[]{
                p.getId(), p.getCodigoBarras(), p.getNombre(),
                nombreCategoria(p.getIdCategoria()), Fmt.soles(p.getPrecioVenta()),
                Fmt.soles(p.getCostoPromedio()), p.getStock(), p.getStockMinimo(),
                p.isEsPerecible() ? "Sí" : "No", p.getEstado()
            });
        }
        mostrarInfo(filtrados.size() + " de " + todos.size() + " producto(s)"
            + (esAdmin ? "  ·  doble clic para editar; doble clic en Estado para activar/inactivar" : ""));
    }

    private void editarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filtrados.size()) { mostrarError("Seleccione un producto primero."); return; }
        abrirEditor(filtrados.get(fila));
    }

    /** Abre el editor modal (null = nuevo). Al guardar recarga el catálogo desde la BD. */
    private void abrirEditor(Producto p) {
        if (categorias.isEmpty()) { mostrarError("No hay categorías disponibles."); return; }
        Window owner = SwingUtilities.getWindowAncestor(this);
        new ProductoEditorDialog(owner, token, p, categorias, this::cargar).setVisible(true);
    }

    private void cambiarEstado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filtrados.size()) { mostrarError("Seleccione un producto primero."); return; }
        Producto p = filtrados.get(fila);
        String nuevoEstado = p.getEstado().equals("ACTIVO") ? "INACTIVO" : "ACTIVO";

        int conf = JOptionPane.showConfirmDialog(this,
            "¿Cambiar estado de \"" + p.getNombre() + "\" a " + nuevoEstado + "?",
            "Confirmar", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;

        // Reenvía los valores actuales del POJO + el nuevo estado (no se pierden datos).
        ResultadoInventario r = InventarioController.actualizarProducto(
            token, p.getId(), p.getNombre(), p.getIdCategoria(), p.getPrecioVenta(),
            p.getCostoPromedio(), p.getStockMinimo(), p.isEsPerecible(), nuevoEstado);

        if (r.fueExitoso()) { mostrarInfo(r.getMensaje()); cargar(); }
        else mostrarError(r.getMensaje());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String nombreCategoria(int idCat) {
        return categorias.stream()
            .filter(c -> c.getId() == idCat)
            .map(Categoria::getNombre)
            .findFirst().orElse("ID " + idCat);
    }

    private void mostrarInfo(String msg) {
        labelMensaje.setText(msg);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
    }
    private void mostrarError(String msg) {
        labelMensaje.setText("✗  " + msg);
        labelMensaje.setForeground(new Color(0xC62828));
    }

    /** DocumentListener mínimo que dispara un Runnable en cualquier cambio. */
    private static class SimpleDoc implements DocumentListener {
        private final Runnable r;
        SimpleDoc(Runnable r) { this.r = r; }
        public void insertUpdate(DocumentEvent e) { r.run(); }
        public void removeUpdate(DocumentEvent e) { r.run(); }
        public void changedUpdate(DocumentEvent e) { r.run(); }
    }

    /** Pill de estado (Activo/Inactivo). */
    private class EstadoRenderer extends JLabel implements TableCellRenderer {
        private Color bg = GalaxTheme.FONDO_PANEL;
        private Color fondoCelda = GalaxTheme.FONDO_PANEL;
        EstadoRenderer() {
            setOpaque(false);
            setBorder(new EmptyBorder(0, 4, 0, 4));
        }
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                                                                 boolean foco, int row, int col) {
            boolean activo = "ACTIVO".equals(val);
            setText(activo ? "Activo" : "Inactivo");
            setFont(new Font("Segoe UI", Font.PLAIN, 11));
            setForeground(activo ? new Color(0x1F, 0x6B, 0x3B) : GalaxTheme.TEXTO_SECUNDARIO);
            bg = activo ? new Color(0xE8, 0xF3, 0xEC) : new Color(0xF1, 0xF2, 0xF4);
            fondoCelda = sel ? t.getSelectionBackground() : t.getBackground();
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondoCelda);
            g2.fillRect(0, 0, getWidth(), getHeight());
            FontMetrics fm = g2.getFontMetrics(getFont());
            int tw = fm.stringWidth(getText()) + 22;
            int th = fm.getHeight() + 2;
            int y = (getHeight() - th) / 2;
            g2.setColor(bg);
            g2.fillRoundRect(4, y, Math.min(tw, getWidth() - 8), th, th, th);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}

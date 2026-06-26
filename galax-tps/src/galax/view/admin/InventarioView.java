package galax.view.admin;

import galax.controller.InventarioController;
import galax.model.entities.HistorialPrecio;
import galax.model.entities.MovimientoStock;
import galax.model.entities.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * InventarioView - Pantalla principal del módulo de inventario.
 *
 * Cubre las interfaces de HU-10, HU-11 y HU-12.
 *
 * Layout:
 *   - Encabezado con título y botón "Volver"
 *   - Barra de búsqueda + botones de acción a la derecha
 *   - Tabla principal con todos los productos del catálogo
 *   - Las filas con stock bajo se resaltan en color ámbar (HU-11)
 *   - Doble click en una fila abre el historial de movimientos
 */
public class InventarioView extends JFrame {

    private final String token;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JLabel labelMensaje;
    private TableRowSorter<DefaultTableModel> sorter;

    public InventarioView(String token) {
        this.token = token;

        setTitle("TPS Galax - Módulo de Inventario");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1180, 720);
        setMinimumSize(new Dimension(1080, 640));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
        cargarProductos();
    }

    // --------------------------------------------------------------------
    //   Construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Módulo de Inventario", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));

        // -------- Barra superior: búsqueda (fila 1) + botones (fila 2) --------
        // Dos filas para evitar que los botones se superpongan con la búsqueda
        // cuando el ancho de la ventana es reducido.
        JPanel barraAcciones = new JPanel();
        barraAcciones.setLayout(new BoxLayout(barraAcciones, BoxLayout.Y_AXIS));
        barraAcciones.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // Fila 1: campo de búsqueda
        JPanel panelBusqueda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        panelBusqueda.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JLabel lblBuscar = new JLabel("Buscar producto");
        lblBuscar.setFont(GalaxTheme.FUENTE_CAPTION);
        lblBuscar.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        campoBusqueda = new JTextField(32);
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText",
            "Código, nombre o categoría…");
        campoBusqueda.addKeyListener(new KeyAdapter() {
            @Override public void keyReleased(KeyEvent e) { aplicarFiltro(); }
        });
        panelBusqueda.add(lblBuscar);
        panelBusqueda.add(campoBusqueda);

        // Fila 2: botones de acción
        JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        panelBotones.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JButton btnActualizar = GalaxTheme.botonPrimario("Editar producto  ·  F2");
        btnActualizar.addActionListener(e -> abrirEditarProducto());

        JButton btnIngreso = GalaxTheme.botonPrimario("Registrar ingreso  ·  F3");
        btnIngreso.addActionListener(e -> abrirRegistrarIngreso());

        JButton btnAlertas = GalaxTheme.botonSecundario("Alertas  ·  F4");
        btnAlertas.addActionListener(e -> abrirAlertas());

        JButton btnEliminar = GalaxTheme.botonCritico("Eliminar  ·  Supr");
        btnEliminar.addActionListener(e -> eliminarProducto());

        JButton btnPrecios = GalaxTheme.botonSecundario("Precios  ·  F6");
        btnPrecios.addActionListener(e -> abrirHistorialPrecios());

        JButton btnRefrescar = GalaxTheme.botonGhost("Refrescar  ·  F5");
        btnRefrescar.addActionListener(e -> cargarProductos());

        panelBotones.add(btnActualizar);
        panelBotones.add(btnIngreso);
        panelBotones.add(btnAlertas);
        panelBotones.add(btnEliminar);
        panelBotones.add(btnPrecios);
        panelBotones.add(btnRefrescar);

        barraAcciones.add(panelBusqueda);
        barraAcciones.add(panelBotones);

        // -------- Tabla de productos --------
        // Rediseño HU-12: sin columna "Estado", con "P. Compra" y "Margen %".
        modelo = new DefaultTableModel(
            new Object[]{"ID", "Código", "Producto", "Categoría",
                         "P. Venta", "P. Compra", "Margen %", "Stock", "Mínimo"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        estilizarTabla();

        sorter = new TableRowSorter<>(modelo);
        tabla.setRowSorter(sorter);

        // Doble click abre el historial del producto
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) abrirHistorial();
            }
        });

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(GalaxTheme.FONDO_PANEL);

        // Card que envuelve la tabla
        JPanel cardTabla = new JPanel(new BorderLayout());
        cardTabla.setBackground(GalaxTheme.FONDO_PANEL);
        cardTabla.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        cardTabla.add(scroll, BorderLayout.CENTER);

        cuerpo.add(barraAcciones, BorderLayout.NORTH);
        cuerpo.add(cardTabla, BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirBarraInferior() {
        labelMensaje = GalaxTheme.crearStatusBar(
            "Doble click en una fila para ver historial de movimientos.");
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(labelMensaje, BorderLayout.CENTER);
        return wrap;
    }

    private void estilizarTabla() {
        // La mayoría del estilo viene de los defaults globales de FlatLaf
        // (GalaxTheme.aplicarDefaults). Aquí solo ajustamos lo específico:
        tabla.setRowHeight(30);
        tabla.setShowGrid(false);
        tabla.setFillsViewportHeight(true);
        tabla.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);

        JTableHeader header = tabla.getTableHeader();
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));

        // Renderer que resalta filas con stock bajo en color ámbar (HU-11)
        DefaultTableCellRenderer rendererStock = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                                                          boolean foc, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                int modelRow = tabla.convertRowIndexToModel(row);
                try {
                    // Stock está en col 7 y mínimo en col 8 tras el rediseño HU-12
                    int stock = Integer.parseInt(modelo.getValueAt(modelRow, 7).toString());
                    int minimo = Integer.parseInt(modelo.getValueAt(modelRow, 8).toString());
                    boolean stockBajo = minimo > 0 && stock <= minimo;
                    if (stockBajo && !sel) {
                        c.setBackground(new Color(255, 248, 230));
                        c.setForeground(GalaxTheme.ADVERTENCIA);
                    } else if (!sel) {
                        // Permitir que el alternateRowColor de FlatLaf se aplique
                        c.setBackground(row % 2 == 0
                            ? GalaxTheme.FONDO_PANEL : GalaxTheme.FONDO_ALTERNO);
                        c.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                    }
                } catch (Exception ignored) { }
                return c;
            }
        };
        // Aplicar a todas las columnas
        for (int i = 0; i < tabla.getColumnCount(); i++) {
            tabla.getColumnModel().getColumn(i).setCellRenderer(rendererStock);
        }
        // F2 override: JTable intercepts F2 internally (start editing) before
        // WHEN_IN_FOCUSED_WINDOW fires, so we bind it directly on the table.
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(
            KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "act");
        tabla.getActionMap().put("act", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirEditarProducto(); }
        });
    }

    // --------------------------------------------------------------------
    //   Carga y filtrado de datos
    // --------------------------------------------------------------------

    /**
     * Lee todos los productos del catálogo y los vuelca en la tabla.
     * Se llama al abrir la vista y tras cada operación que modifica el stock.
     */
    private void cargarProductos() {
        modelo.setRowCount(0);
        List<Producto> productos = InventarioController.listarTodos(token);
        for (Producto p : productos) {
            double margen = (p.getPrecioCompra() > 0)
                ? ((p.getPrecioVenta() - p.getPrecioCompra()) / p.getPrecioCompra()) * 100.0
                : 0;
            modelo.addRow(new Object[]{
                p.getId(),
                p.getCodigoBarras(),
                p.getNombre(),
                p.getCategoria(),
                String.format("S/ %.2f", p.getPrecioVenta()),
                String.format("S/ %.2f", p.getPrecioCompra()),
                String.format("%.1f%%", margen),
                p.getStock(),
                p.getStockMinimo()
            });
        }
        mensaje(productos.size() + " productos en el catálogo. Filas en ámbar = stock bajo.",
                GalaxTheme.TEXTO_SECUNDARIO);
    }

    /**
     * Aplica un filtro de búsqueda case-insensitive sobre código y nombre.
     */
    private void aplicarFiltro() {
        String texto = campoBusqueda.getText().trim();
        if (texto.isEmpty()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(texto), 1, 2, 3));
        }
    }

    // --------------------------------------------------------------------
    //   Atajos de teclado para uso ágil
    // --------------------------------------------------------------------

    /**
     * Registra atajos a nivel ventana para que el administrador no
     * dependa del mouse al gestionar inventario.
     *   F2 >> actualizar stock del producto seleccionado
     *   F3 >> registrar ingreso de mercadería
     *   F4 >> ver alertas de stock
     *   F5 >> refrescar tabla
     *   Ctrl+F >> poner foco en el campo de búsqueda
     *   Esc >> cerrar la ventana
     */
    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "act");
        am.put("act", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirEditarProducto(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F3, 0), "ing");
        am.put("ing", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirRegistrarIngreso(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F4, 0), "ale");
        am.put("ale", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirAlertas(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F5, 0), "ref");
        am.put("ref", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarProductos(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F6, 0), "prec");
        am.put("prec", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirHistorialPrecios(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F,
            java.awt.event.InputEvent.CTRL_DOWN_MASK), "find");
        am.put("find", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                campoBusqueda.requestFocusInWindow(); campoBusqueda.selectAll();
            }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "elim");
        am.put("elim", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { eliminarProducto(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // --------------------------------------------------------------------
    //   Diálogos de acción
    // --------------------------------------------------------------------

    /**
     * Abre el diálogo de actualización de stock (HU-10).
     */
    private void abrirEditarProducto() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un producto de la tabla para editarlo.",
                    GalaxTheme.ACCION_CRITICA);
            return;
        }
        int modelRow = tabla.convertRowIndexToModel(fila);
        int idProducto = (int) modelo.getValueAt(modelRow, 0);

        EditarProductoDialog d = new EditarProductoDialog(this, token, idProducto);
        d.setVisible(true);
        if (d.fueExitoso()) {
            cargarProductos();
            mensaje(d.getMensajeResultado(), GalaxTheme.EXITO);
        } else if (d.getMensajeResultado() != null) {
            mensaje(d.getMensajeResultado(), GalaxTheme.ACCION_CRITICA);
        }
    }

    /**
     * Elimina permanentemente el producto seleccionado (selección única).
     * Pide confirmación con un diálogo de advertencia antes de proceder.
     */
    private void eliminarProducto() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un producto de la tabla para eliminar.",
                GalaxTheme.ACCION_CRITICA);
            return;
        }
        int modelRow = tabla.convertRowIndexToModel(fila);
        int idProducto = (int) modelo.getValueAt(modelRow, 0);
        String nombre = (String) modelo.getValueAt(modelRow, 2);
        int stockActual = (int) modelo.getValueAt(modelRow, 7);

        String advertenciaStock = stockActual > 0
            ? "\n\nATENCIÓN: este producto aún tiene " + stockActual + " unidad(es) en stock."
            : "";

        int conf = JOptionPane.showConfirmDialog(this,
            "Se eliminará permanentemente '" + nombre + "' del catálogo.\n"
            + "Esta acción NO se puede deshacer." + advertenciaStock
            + "\n\n¿Está seguro?",
            "Confirmar eliminación", JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        if (conf != JOptionPane.YES_OPTION) return;

        InventarioController.ResultadoInventario r =
            InventarioController.eliminarProducto(token, idProducto);
        if (r.fueExitoso()) {
            cargarProductos();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo eliminar", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * Abre el diálogo de registro de ingreso de mercadería (HU-12).
     */
    private void abrirRegistrarIngreso() {
        int fila = tabla.getSelectedRow();
        Integer idSeleccionado = null;
        String nombreSeleccionado = null;
        if (fila >= 0) {
            int modelRow = tabla.convertRowIndexToModel(fila);
            idSeleccionado = (int) modelo.getValueAt(modelRow, 0);
            nombreSeleccionado = (String) modelo.getValueAt(modelRow, 2);
        }

        IngresoMercaderiaDialog d = new IngresoMercaderiaDialog(
            this, token, idSeleccionado, nombreSeleccionado);
        d.setVisible(true);
        if (d.fueExitoso()) {
            cargarProductos();
            mensaje(d.getMensajeResultado(), GalaxTheme.EXITO);
        } else if (d.getMensajeResultado() != null) {
            mensaje(d.getMensajeResultado(), GalaxTheme.ACCION_CRITICA);
        }
    }

    /**
     * Abre el panel de alertas de stock (HU-11).
     */
    private void abrirAlertas() {
        AlertasStockDialog d = new AlertasStockDialog(this, token);
        d.setVisible(true);
        // Al cerrar, recargamos por si el admin configuró umbrales
        cargarProductos();
    }

    /**
     * Abre el historial de movimientos del producto seleccionado.
     */
    private void abrirHistorial() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un producto para ver su historial.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int modelRow = tabla.convertRowIndexToModel(fila);
        int idProducto = (int) modelo.getValueAt(modelRow, 0);
        String nombre = (String) modelo.getValueAt(modelRow, 2);

        List<MovimientoStock> movimientos = InventarioController.historial(token, idProducto);

        if (movimientos.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "No hay movimientos registrados para " + nombre + ".",
                "Historial - " + nombre, JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        DefaultTableModel m = new DefaultTableModel(
            new Object[]{"Fecha", "Tipo", "Stock ant.", "Stock nvo.", "Variación", "Usuario", "Ref."}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (MovimientoStock mv : movimientos) {
            String var = (mv.getVariacion() > 0 ? "+" : "") + mv.getVariacion();
            m.addRow(new Object[]{
                mv.getFechaHora().format(fmt),
                mv.getTipo(),
                mv.getStockAnterior(),
                mv.getStockNuevo(),
                var,
                mv.getNombreUsuario(),
                mv.getReferencia()
            });
        }
        JTable t = new JTable(m);
        t.setFont(GalaxTheme.FUENTE_BODY);
        t.setRowHeight(26);
        JScrollPane scroll = new JScrollPane(t);
        scroll.setPreferredSize(new Dimension(720, 360));

        JOptionPane.showMessageDialog(this, scroll,
            "Historial de movimientos - " + nombre,
            JOptionPane.PLAIN_MESSAGE);
    }

    /**
     * Muestra el historial de cambios de precio del producto seleccionado.
     */
    private void abrirHistorialPrecios() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un producto para ver su historial de precios.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int modelRow = tabla.convertRowIndexToModel(fila);
        int idProducto = (int) modelo.getValueAt(modelRow, 0);
        String nombre   = (String) modelo.getValueAt(modelRow, 2);

        List<HistorialPrecio> historial =
            InventarioController.historialPrecios(token, idProducto);

        if (historial.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "No hay cambios de precio registrados para '" + nombre + "'.\n"
                + "Los cambios se registran automáticamente al editar el producto.",
                "Historial de precios - " + nombre, JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        DefaultTableModel m = new DefaultTableModel(
            new Object[]{"Fecha", "P. Venta ant.", "P. Venta nvo.", "P. Compra ant.",
                         "P. Compra nvo.", "Admin"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (HistorialPrecio h : historial) {
            m.addRow(new Object[]{
                h.getFechaHora().format(fmt),
                String.format("S/ %.2f", h.getPrecioVentaAnterior()),
                String.format("S/ %.2f", h.getPrecioVentaNuevo()),
                String.format("S/ %.2f", h.getPrecioCompraAnterior()),
                String.format("S/ %.2f", h.getPrecioCompraNuevo()),
                h.getNombreAdmin()
            });
        }

        JTable t = new JTable(m);
        t.setFont(GalaxTheme.FUENTE_BODY);
        t.setRowHeight(26);
        t.setShowGrid(false);
        t.setBackground(GalaxTheme.FONDO_PANEL);
        // Sombrear en amarillo las filas donde el precio de venta subió,
        // en azul claro donde bajó, para detectar tendencias de un vistazo
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val,
                    boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(tbl, val, sel, foc, row, col);
                if (!sel) {
                    HistorialPrecio hp = historial.get(row);
                    if (hp.getPrecioVentaNuevo() > hp.getPrecioVentaAnterior()) {
                        setBackground(new Color(255, 250, 220)); // amarillo: precio subió
                    } else if (hp.getPrecioVentaNuevo() < hp.getPrecioVentaAnterior()) {
                        setBackground(new Color(220, 240, 255)); // azul: precio bajó
                    } else {
                        setBackground(GalaxTheme.FONDO_PANEL);
                    }
                    setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                }
                return this;
            }
        });

        JScrollPane scroll = new JScrollPane(t);
        scroll.setPreferredSize(new Dimension(720, 300));

        JPanel contenido = new JPanel(new BorderLayout(0, 8));
        contenido.add(scroll, BorderLayout.CENTER);
        JLabel leyenda = new JLabel(
            "  Amarillo = precio subió   |   Azul = precio bajó   |   " + historial.size() + " cambio(s) registrado(s)");
        leyenda.setFont(GalaxTheme.FUENTE_BODY);
        leyenda.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        contenido.add(leyenda, BorderLayout.SOUTH);

        JOptionPane.showMessageDialog(this, contenido,
            "Historial de precios - " + nombre, JOptionPane.PLAIN_MESSAGE);
    }

    // --------------------------------------------------------------------
    //   Mensajes
    // --------------------------------------------------------------------

    private void mensaje(String texto, Color color) {
        String hex = String.format("#%02x%02x%02x",
            color.getRed(), color.getGreen(), color.getBlue());
        labelMensaje.setText("<html><span style='color:" + hex + "; font-size:14px;'>●</span> "
            + escapeHtml(texto) + "</html>");
        labelMensaje.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

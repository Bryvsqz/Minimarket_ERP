package galax.erp.vista;

import galax.erp.dominio.Producto;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

/**
 * BusquedaProductoDialog (ERP) — búsqueda manual de productos EN VIVO para el POS.
 *
 * Reemplaza el viejo flujo "escribir el nombre exacto + Enter": carga una vez el
 * catálogo activo y FILTRA en memoria mientras el cajero escribe (por nombre o
 * código de barras). Enter/doble clic agrega el producto resaltado. Devuelve el
 * Producto elegido (o null si se cancela) vía {@link #getSeleccionado()}.
 */
public class BusquedaProductoDialog extends JDialog {

    private final List<Producto> todos;
    private final List<Producto> filtrados = new ArrayList<>();
    private final DefaultTableModel modelo;
    private final JTable tabla;
    private final JTextField campoFiltro;

    private Producto seleccionado = null;

    public BusquedaProductoDialog(Frame owner, List<Producto> productos) {
        super(owner, "Búsqueda manual de producto", true);
        this.todos = productos != null ? productos : new ArrayList<>();

        setSize(540, 460);
        setMinimumSize(new Dimension(480, 380));
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        // ── Barra superior: campo de filtro ──
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setBackground(GalaxTheme.FONDO_PANEL);
        top.setBorder(new EmptyBorder(18, 20, 8, 20));

        JLabel lbl = new JLabel("Escriba nombre o código; los resultados se filtran al instante:");
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        top.add(lbl, BorderLayout.NORTH);

        campoFiltro = new JTextField();
        GalaxTheme.estilizarCampo(campoFiltro);
        campoFiltro.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        top.add(campoFiltro, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        // ── Tabla de resultados ──
        modelo = new DefaultTableModel(new Object[]{"Producto", "Precio", "Stock"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(300);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(70);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, GalaxTheme.BORDE_SUTIL));
        JPanel centro = new JPanel(new BorderLayout());
        centro.setBackground(GalaxTheme.FONDO_PANEL);
        centro.setBorder(new EmptyBorder(0, 20, 0, 20));
        centro.add(scroll, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        // ── Botones ──
        JPanel sur = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        sur.setBackground(GalaxTheme.FONDO_PANEL);
        sur.setBorder(new EmptyBorder(12, 20, 16, 20));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar (Esc)");
        btnCancelar.addActionListener(e -> { seleccionado = null; dispose(); });
        JButton btnAgregar = GalaxTheme.botonPrimario("Agregar (Enter)");
        btnAgregar.addActionListener(e -> confirmar(tabla.getSelectedRow()));
        sur.add(btnCancelar);
        sur.add(btnAgregar);
        add(sur, BorderLayout.SOUTH);

        cablearInteraccion();
        filtrar();
        SwingUtilities.invokeLater(campoFiltro::requestFocusInWindow);
    }

    // ── Interacción: filtro en vivo, navegación con teclado, doble clic ──
    private void cablearInteraccion() {
        campoFiltro.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filtrar(); }
            @Override public void removeUpdate(DocumentEvent e) { filtrar(); }
            @Override public void changedUpdate(DocumentEvent e) { filtrar(); }
        });

        // Flecha abajo desde el campo → pasa el foco a la tabla.
        campoFiltro.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_DOWN && modelo.getRowCount() > 0) {
                    tabla.requestFocusInWindow();
                    tabla.setRowSelectionInterval(0, 0);
                } else if (e.getKeyCode() == KeyEvent.VK_ENTER) {
                    confirmar(tabla.getSelectedRow() >= 0 ? tabla.getSelectedRow() : 0);
                }
            }
        });

        // Doble clic en la tabla agrega.
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) confirmar(tabla.getSelectedRow());
            }
        });

        // Enter dentro de la tabla agrega; Esc cierra (toda la ventana).
        tabla.getInputMap(JComponent.WHEN_FOCUSED)
             .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "agregar");
        tabla.getActionMap().put("agregar", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { confirmar(tabla.getSelectedRow()); }
        });
        getRootPane().registerKeyboardAction(e -> { seleccionado = null; dispose(); },
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private void filtrar() {
        String q = campoFiltro.getText().trim().toLowerCase();
        filtrados.clear();
        modelo.setRowCount(0);
        for (Producto p : todos) {
            boolean coincide = q.isEmpty()
                || p.getNombre().toLowerCase().contains(q)
                || (p.getCodigoBarras() != null && p.getCodigoBarras().toLowerCase().contains(q));
            if (!coincide) continue;
            filtrados.add(p);
            modelo.addRow(new Object[]{
                p.getNombre(),
                String.format("S/ %.2f", p.getPrecioVenta()),
                p.getStock()
            });
        }
        if (!filtrados.isEmpty()) tabla.setRowSelectionInterval(0, 0);
    }

    private void confirmar(int fila) {
        if (fila < 0 || fila >= filtrados.size()) return;
        seleccionado = filtrados.get(fila);
        dispose();
    }

    /** Producto elegido por el cajero, o null si canceló. */
    public Producto getSeleccionado() { return seleccionado; }
}

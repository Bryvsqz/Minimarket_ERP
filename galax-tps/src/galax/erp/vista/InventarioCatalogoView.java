package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.List;

/**
 * InventarioCatalogoView — gestión del catálogo de productos (RF-INV-00).
 * Administrador: CRUD completo (crear, editar, cambiar estado).
 * Cajero / Gerente: solo consulta.
 * Atajos: F3 buscar, F4 nuevo, F2 editar, F5 cambiar estado, Esc cerrar.
 */
public class InventarioCatalogoView extends JFrame {

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JLabel labelMensaje;

    // Ficha derecha
    private JLabel lblNombre;
    private JLabel lblCodigo;
    private JLabel lblCategoria;
    private JLabel lblPrecioVenta;
    private JLabel lblCosto;
    private JLabel lblStock;
    private JLabel lblStockMin;
    private JLabel lblPerecible;
    private JLabel lblEstado;

    private List<Categoria> categorias;

    public InventarioCatalogoView(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

        setTitle("GALAX ERP — Catálogo de productos");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1200, 700);
        setMinimumSize(new Dimension(1000, 580));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            construirPanelLista(), construirPanelFicha());
        split.setResizeWeight(0.65);
        split.setDividerSize(1);
        split.setBorder(null);
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(split, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Buscar  ·  F4 Nuevo  ·  F2 Editar  ·  F5 Cambiar estado");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        categorias = InventarioController.listarCategorias(token);
        registrarAtajos();
        cargarProductos();
    }

    // ── Paneles ──────────────────────────────────────────────────────────────

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));

        JLabel titulo = new JLabel("Catálogo de productos");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        acciones.setOpaque(false);
        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("F4  Nuevo producto");
            btnNuevo.addActionListener(e -> abrirFormularioNuevo());
            acciones.add(btnNuevo);
        }
        JButton btnCerrar = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnCerrar.addActionListener(e -> dispose());
        acciones.add(btnCerrar);

        enc.add(titulo, BorderLayout.WEST);
        enc.add(acciones, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelLista() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        JPanel filaBusq = new JPanel(new BorderLayout(8, 0));
        filaBusq.setOpaque(false);
        campoBusqueda = new JTextField();
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.setToolTipText("Buscar por nombre o código de barras");
        campoBusqueda.addActionListener(e -> cargarProductos());
        JButton btnBuscar = GalaxTheme.botonSecundario("F3  Buscar");
        btnBuscar.addActionListener(e -> cargarProductos());
        filaBusq.add(campoBusqueda, BorderLayout.CENTER);
        filaBusq.add(btnBuscar, BorderLayout.EAST);
        p.add(filaBusq, BorderLayout.NORTH);

        modeloTabla = new DefaultTableModel(
            new Object[]{"ID", "Código", "Nombre", "Categoría", "Precio", "Stock", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(30);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tabla.setSelectionBackground(new Color(0xE8F5E9));
        tabla.setGridColor(GalaxTheme.BORDE_SUTIL);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        tabla.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {45, 100, 240, 120, 75, 55, 70};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) mostrarFicha();
        });

        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return p;
    }

    private JPanel construirPanelFicha() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(20, 22, 20, 22)));

        JLabel tit = new JLabel("Ficha del producto");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tit.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(tit);
        p.add(Box.createRigidArea(new Dimension(0, 18)));

        lblNombre    = fichaValor("—");
        lblCodigo    = fichaValor("—");
        lblCategoria = fichaValor("—");
        lblPrecioVenta = fichaValor("—");
        lblCosto     = fichaValor("—");
        lblStock     = fichaValor("—");
        lblStockMin  = fichaValor("—");
        lblPerecible = fichaValor("—");
        lblEstado    = fichaValor("—");

        p.add(fichaFila("Nombre:", lblNombre));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Código de barras:", lblCodigo));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Categoría:", lblCategoria));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Precio venta (S/):", lblPrecioVenta));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Costo promedio (S/):", lblCosto));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Stock actual:", lblStock));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Stock mínimo:", lblStockMin));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Perecible:", lblPerecible));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(fichaFila("Estado:", lblEstado));
        p.add(Box.createRigidArea(new Dimension(0, 24)));

        if (esAdmin) {
            JPanel botones = new JPanel(new GridLayout(1, 2, 8, 0));
            botones.setOpaque(false);
            botones.setAlignmentX(Component.LEFT_ALIGNMENT);
            botones.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            JButton btnEdit = GalaxTheme.botonPrimario("F2  Editar");
            btnEdit.addActionListener(e -> abrirFormularioEdicion());
            JButton btnEst = GalaxTheme.botonSecundario("F5  Cambiar estado");
            btnEst.addActionListener(e -> cambiarEstado());
            botones.add(btnEdit);
            botones.add(btnEst);
            p.add(botones);
        }
        return p;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void cargarProductos() {
        String filtro = campoBusqueda.getText().trim().toLowerCase();
        modeloTabla.setRowCount(0);
        List<Producto> lista = InventarioController.listarProductos(token);
        int cargados = 0;
        for (Producto p : lista) {
            if (!filtro.isEmpty() &&
                !p.getNombre().toLowerCase().contains(filtro) &&
                !p.getCodigoBarras().toLowerCase().contains(filtro)) continue;
            String cat = nombreCategoria(p.getIdCategoria());
            modeloTabla.addRow(new Object[]{
                p.getId(), p.getCodigoBarras(), p.getNombre(),
                cat, "S/ " + p.getPrecioVenta().setScale(2), p.getStock(), p.getEstado()
            });
            cargados++;
        }
        limpiarFicha();
        mostrarExito("Productos: " + cargados);
    }

    private void mostrarFicha() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { limpiarFicha(); return; }
        lblNombre.setText((String) modeloTabla.getValueAt(fila, 2));
        lblCodigo.setText((String) modeloTabla.getValueAt(fila, 1));
        lblCategoria.setText((String) modeloTabla.getValueAt(fila, 3));
        lblPrecioVenta.setText((String) modeloTabla.getValueAt(fila, 4));
        // Costo, perecible, stock mínimo no están en la tabla; se muestran genérico
        lblStock.setText(String.valueOf(modeloTabla.getValueAt(fila, 5)));
        lblEstado.setText((String) modeloTabla.getValueAt(fila, 6));
        lblCosto.setText("—");
        lblStockMin.setText("—");
        lblPerecible.setText("—");
    }

    private void limpiarFicha() {
        for (JLabel l : new JLabel[]{lblNombre, lblCodigo, lblCategoria, lblPrecioVenta,
                                     lblCosto, lblStock, lblStockMin, lblPerecible, lblEstado})
            if (l != null) l.setText("—");
    }

    private void abrirFormularioNuevo() {
        if (categorias.isEmpty()) {
            mostrarError("No hay categorías disponibles.");
            return;
        }
        JTextField fCod   = camp("");
        JTextField fNom   = camp("");
        JComboBox<String> cbCat = comboCategorias();
        JTextField fPV    = camp("");
        JTextField fCosto = camp("0.00");
        JTextField fStMin = camp("0");
        JCheckBox  chkPer = new JCheckBox("Es perecible");

        JPanel form = new JPanel(new GridLayout(14, 1, 4, 4));
        form.add(new JLabel("Código de barras:")); form.add(fCod);
        form.add(new JLabel("Nombre:"));           form.add(fNom);
        form.add(new JLabel("Categoría:"));        form.add(cbCat);
        form.add(new JLabel("Precio venta S/:"));  form.add(fPV);
        form.add(new JLabel("Costo promedio S/:")); form.add(fCosto);
        form.add(new JLabel("Stock mínimo:"));     form.add(fStMin);
        form.add(chkPer);

        int res = JOptionPane.showConfirmDialog(this, form,
            "Nuevo producto", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        try {
            int idCat = categorias.get(cbCat.getSelectedIndex()).getId();
            BigDecimal pv    = new BigDecimal(fPV.getText().trim());
            BigDecimal costo = new BigDecimal(fCosto.getText().trim());
            int stMin = Integer.parseInt(fStMin.getText().trim());

            ResultadoInventario r = InventarioController.crearProducto(
                token, fCod.getText().trim(), fNom.getText().trim(),
                idCat, pv, costo, stMin, chkPer.isSelected());

            if (r.fueExitoso()) { mostrarExito(r.getMensaje()); cargarProductos(); }
            else mostrarError(r.getMensaje());
        } catch (NumberFormatException ex) {
            mostrarError("Precio, costo o stock mínimo con formato inválido.");
        }
    }

    private void abrirFormularioEdicion() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mostrarError("Seleccione un producto primero."); return; }
        int id = (int) modeloTabla.getValueAt(fila, 0);

        JTextField fNom   = camp((String) modeloTabla.getValueAt(fila, 2));
        JComboBox<String> cbCat = comboCategorias();
        JTextField fPV    = camp(precioRaw(fila));
        JTextField fCosto = camp("0.00");
        JTextField fStMin = camp("0");
        JCheckBox  chkPer = new JCheckBox("Es perecible");

        JPanel form = new JPanel(new GridLayout(12, 1, 4, 4));
        form.add(new JLabel("Nombre:"));           form.add(fNom);
        form.add(new JLabel("Categoría:"));        form.add(cbCat);
        form.add(new JLabel("Precio venta S/:"));  form.add(fPV);
        form.add(new JLabel("Costo promedio S/:")); form.add(fCosto);
        form.add(new JLabel("Stock mínimo:"));     form.add(fStMin);
        form.add(chkPer);

        int res = JOptionPane.showConfirmDialog(this, form,
            "Editar producto", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        try {
            int idCat = categorias.get(cbCat.getSelectedIndex()).getId();
            BigDecimal pv    = new BigDecimal(fPV.getText().trim());
            BigDecimal costo = new BigDecimal(fCosto.getText().trim());
            int stMin = Integer.parseInt(fStMin.getText().trim());

            ResultadoInventario r = InventarioController.actualizarProducto(
                token, id, fNom.getText().trim(), idCat, pv, costo, stMin,
                chkPer.isSelected(), null);

            if (r.fueExitoso()) { mostrarExito(r.getMensaje()); cargarProductos(); }
            else mostrarError(r.getMensaje());
        } catch (NumberFormatException ex) {
            mostrarError("Precio, costo o stock mínimo con formato inválido.");
        }
    }

    private void cambiarEstado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mostrarError("Seleccione un producto primero."); return; }
        int id = (int) modeloTabla.getValueAt(fila, 0);
        String estadoActual = (String) modeloTabla.getValueAt(fila, 6);
        String nuevoEstado = estadoActual.equals("ACTIVO") ? "INACTIVO" : "ACTIVO";

        int conf = JOptionPane.showConfirmDialog(this,
            "¿Cambiar estado a " + nuevoEstado + "?", "Confirmar",
            JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;

        ResultadoInventario r = InventarioController.actualizarProducto(
            token, id,
            (String) modeloTabla.getValueAt(fila, 2),
            idCategoriaDeFila(fila),
            precioDeFilaBD(fila),
            BigDecimal.ZERO, 0, false, nuevoEstado);

        if (r.fueExitoso()) { mostrarExito(r.getMensaje()); cargarProductos(); }
        else mostrarError(r.getMensaje());
    }

    // ── Helpers UI ───────────────────────────────────────────────────────────

    private JComboBox<String> comboCategorias() {
        String[] nombres = categorias.stream().map(Categoria::getNombre).toArray(String[]::new);
        return new JComboBox<>(nombres);
    }

    private JTextField camp(String val) {
        JTextField f = new JTextField(val);
        GalaxTheme.estilizarCampo(f);
        return f;
    }

    private String nombreCategoria(int idCat) {
        return categorias.stream()
            .filter(c -> c.getId() == idCat)
            .map(Categoria::getNombre)
            .findFirst().orElse("ID " + idCat);
    }

    private String precioRaw(int fila) {
        String s = (String) modeloTabla.getValueAt(fila, 4);
        return s.replace("S/ ", "");
    }

    private BigDecimal precioDeFilaBD(int fila) {
        try { return new BigDecimal(precioRaw(fila)); }
        catch (Exception e) { return BigDecimal.ONE; }
    }

    private int idCategoriaDeFila(int fila) {
        String nomCat = (String) modeloTabla.getValueAt(fila, 3);
        return categorias.stream()
            .filter(c -> c.getNombre().equals(nomCat))
            .mapToInt(Categoria::getId)
            .findFirst().orElse(1);
    }

    private JPanel fichaFila(String etiqueta, JLabel valor) {
        JPanel row = new JPanel(new GridLayout(2, 1, 0, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        row.add(lbl);
        row.add(valor);
        return row;
    }

    private JLabel fichaValor(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return l;
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        am.put("buscar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarProductos(); }
        });
        if (esAdmin) {
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "nuevo");
            am.put("nuevo", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirFormularioNuevo(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "editar");
            am.put("editar", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirFormularioEdicion(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "estado");
            am.put("estado", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { cambiarEstado(); }
            });
        }
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    private void mostrarExito(String msg) {
        labelMensaje.setText("  ✓  " + msg);
        labelMensaje.setForeground(new Color(0x2E7D32));
    }
    private void mostrarError(String msg) {
        labelMensaje.setText("  ✗  " + msg);
        labelMensaje.setForeground(new Color(0xC62828));
    }
}

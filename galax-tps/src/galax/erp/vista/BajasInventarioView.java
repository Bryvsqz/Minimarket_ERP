package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.BajaInventario;
import galax.erp.dominio.Lote;
import galax.erp.dominio.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * BajasInventarioView — registro y auditoría de bajas de inventario (RF-INV-03).
 * Espejo de galax_bajas_lista.html + galax_baja_registro.html.
 *
 * Panel izquierdo: formulario para registrar una baja (producto, lote opcional,
 * cantidad, motivo: VENCIDO / DANADO / MERMA).
 * Panel derecho: historial de bajas registradas en el sistema.
 *
 * Solo administrador y gerente pueden registrar bajas.
 * Atajos: F3 buscar producto, F9 registrar baja, F5 refrescar historial, Esc cerrar.
 */
public class BajasInventarioView extends JFrame {

    private final String token;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Formulario
    private JTextField  campoProducto;
    private JLabel      lblNombreProducto;
    private JLabel      lblStockActual;
    private JLabel      lblCostoPromedio;
    private JTextField  campoQty;
    private JComboBox<String> cbMotivo;
    private JComboBox<String> cbLote;
    private JLabel      labelMensaje;

    // Historial
    private DefaultTableModel modeloHistorial;

    // Estado
    private Producto productoActual;
    private List<Lote> lotesDelProducto;

    public BajasInventarioView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Bajas de inventario");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(960, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            construirPanelFormulario(), construirPanelHistorial());
        split.setResizeWeight(0.42);
        split.setDividerSize(1);
        split.setBorder(null);
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(split, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Buscar producto  ·  F9 Registrar baja  ·  F5 Refrescar historial");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargarHistorial();
    }

    // ── Paneles ──────────────────────────────────────────────────────────────

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Bajas de inventario");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnCerrar = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnCerrar.addActionListener(e -> dispose());
        enc.add(titulo, BorderLayout.WEST);
        enc.add(btnCerrar, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelFormulario() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(20, 22, 20, 22)));

        seccion(p, "BUSCAR PRODUCTO");

        JPanel filaBusq = new JPanel(new BorderLayout(8, 0));
        filaBusq.setOpaque(false);
        filaBusq.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaBusq.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoProducto = campo("");
        campoProducto.setToolTipText("Nombre o código de barras — Enter o F3");
        campoProducto.addActionListener(e -> buscarProducto());
        JButton btnBuscar = GalaxTheme.botonSecundario("F3  Buscar");
        btnBuscar.addActionListener(e -> buscarProducto());
        filaBusq.add(campoProducto, BorderLayout.CENTER);
        filaBusq.add(btnBuscar, BorderLayout.EAST);
        p.add(filaBusq);
        p.add(Box.createRigidArea(new Dimension(0, 12)));

        lblNombreProducto = fichaValor("—");
        lblStockActual    = fichaValor("—");
        lblCostoPromedio  = fichaValor("—");

        p.add(fichaFila("Producto:", lblNombreProducto));
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        p.add(fichaFila("Stock actual:", lblStockActual));
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        p.add(fichaFila("Costo prom. (S/):", lblCostoPromedio));
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        JSeparator sep = new JSeparator();
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setForeground(GalaxTheme.BORDE);
        p.add(sep);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        seccion(p, "DATOS DE LA BAJA");

        // Lote (solo si el producto es perecible)
        JLabel lblLote = new JLabel("Lote (perecibles):");
        lblLote.setFont(GalaxTheme.FUENTE_CAPTION);
        lblLote.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblLote.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lblLote);
        p.add(Box.createRigidArea(new Dimension(0, 3)));
        cbLote = new JComboBox<>(new String[]{"— sin lote —"});
        cbLote.setFont(GalaxTheme.FUENTE_BODY);
        cbLote.setAlignmentX(Component.LEFT_ALIGNMENT);
        cbLote.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        cbLote.setEnabled(false);
        p.add(cbLote);
        p.add(Box.createRigidArea(new Dimension(0, 8)));

        p.add(campoRow("Cantidad:", campoQty = campo("1")));
        p.add(Box.createRigidArea(new Dimension(0, 8)));

        JLabel lblMot = new JLabel("Motivo:");
        lblMot.setFont(GalaxTheme.FUENTE_CAPTION);
        lblMot.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblMot.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lblMot);
        p.add(Box.createRigidArea(new Dimension(0, 3)));
        cbMotivo = new JComboBox<>(new String[]{"VENCIDO", "DANADO", "MERMA"});
        cbMotivo.setFont(GalaxTheme.FUENTE_BODY);
        cbMotivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        cbMotivo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        p.add(cbMotivo);
        p.add(Box.createRigidArea(new Dimension(0, 24)));

        JButton btnRegistrar = GalaxTheme.botonPrimario("F9  Registrar baja");
        btnRegistrar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRegistrar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnRegistrar.addActionListener(e -> registrarBaja());
        p.add(btnRegistrar);

        return p;
    }

    private JPanel construirPanelHistorial() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel tit = new JLabel("Historial de bajas");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnRef = GalaxTheme.botonSecundario("F5  Refrescar");
        btnRef.addActionListener(e -> cargarHistorial());
        header.add(tit, BorderLayout.WEST);
        header.add(btnRef, BorderLayout.EAST);
        p.add(header, BorderLayout.NORTH);

        modeloHistorial = new DefaultTableModel(
            new Object[]{"Producto", "Lote", "Cant.", "Motivo", "Costo/u.", "Responsable", "Fecha"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tablaHistorial = new JTable(modeloHistorial);
        tablaHistorial.setFont(GalaxTheme.FUENTE_BODY);
        tablaHistorial.setRowHeight(28);
        tablaHistorial.setBackground(GalaxTheme.FONDO_PANEL);
        tablaHistorial.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tablaHistorial.setGridColor(GalaxTheme.BORDE_SUTIL);
        tablaHistorial.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tablaHistorial.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        tablaHistorial.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {150, 70, 45, 70, 70, 90, 120};
        for (int i = 0; i < anchos.length; i++)
            tablaHistorial.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        p.add(new JScrollPane(tablaHistorial), BorderLayout.CENTER);
        return p;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void buscarProducto() {
        String texto = campoProducto.getText().trim();
        if (texto.isEmpty()) { mostrarError("Ingrese un nombre o código."); return; }

        List<Producto> encontrados = InventarioController.buscarProductos(token, texto);
        if (encontrados.isEmpty()) {
            mostrarError("No se encontraron productos.");
            productoActual = null;
            limpiarInfoProducto();
            return;
        }
        Producto p;
        if (encontrados.size() == 1) {
            p = encontrados.get(0);
        } else {
            String[] opciones = encontrados.stream()
                .map(pr -> pr.getCodigoBarras() + " — " + pr.getNombre())
                .toArray(String[]::new);
            String sel = (String) JOptionPane.showInputDialog(this,
                "Seleccione el producto:", "Seleccionar producto",
                JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
            if (sel == null) return;
            int idx = 0;
            for (int i = 0; i < opciones.length; i++)
                if (opciones[i].equals(sel)) { idx = i; break; }
            p = encontrados.get(idx);
        }

        productoActual = p;
        lblNombreProducto.setText(p.getNombre());
        lblStockActual.setText(String.valueOf(p.getStock()));
        lblCostoPromedio.setText("S/ " + p.getCostoPromedio().setScale(2));

        // Cargar lotes si es perecible
        cbLote.removeAllItems();
        cbLote.addItem("— sin lote —");
        cbLote.setEnabled(false);
        if (p.isEsPerecible()) {
            lotesDelProducto = InventarioController.listarLotesFEFO(token, p.getId());
            for (Lote l : lotesDelProducto) {
                cbLote.addItem("Lote " + l.getNumeroLote() +
                    " · vence " + l.getFechaVencimiento() +
                    " · stock " + l.getStockLote());
            }
            cbLote.setEnabled(true);
        } else {
            lotesDelProducto = null;
        }

        mostrarExito("Producto cargado: " + p.getNombre());
    }

    private void limpiarInfoProducto() {
        lblNombreProducto.setText("—");
        lblStockActual.setText("—");
        lblCostoPromedio.setText("—");
        cbLote.removeAllItems();
        cbLote.addItem("— sin lote —");
        cbLote.setEnabled(false);
    }

    private void registrarBaja() {
        if (productoActual == null) {
            mostrarError("Seleccione un producto primero (F3).");
            return;
        }
        int cantidad;
        try {
            cantidad = Integer.parseInt(campoQty.getText().trim());
        } catch (NumberFormatException ex) {
            mostrarError("Cantidad inválida.");
            return;
        }
        String motivo = (String) cbMotivo.getSelectedItem();

        // Resolver id del lote si fue seleccionado
        Integer idLote = null;
        if (cbLote.isEnabled() && cbLote.getSelectedIndex() > 0 && lotesDelProducto != null) {
            int idx = cbLote.getSelectedIndex() - 1; // -1 por el item "— sin lote —"
            if (idx >= 0 && idx < lotesDelProducto.size())
                idLote = lotesDelProducto.get(idx).getId();
        }

        ResultadoInventario r = InventarioController.registrarBaja(
            token, productoActual.getId(), idLote, cantidad, motivo);

        if (r.fueExitoso()) {
            // Actualizar stock mostrado
            int stockNuevo = Math.max(0, productoActual.getStock() - cantidad);
            lblStockActual.setText(String.valueOf(stockNuevo));
            productoActual.setStock(stockNuevo);
            campoQty.setText("1");
            cargarHistorial();
            mostrarExito(r.getMensaje());
        } else {
            mostrarError(r.getMensaje());
        }
    }

    private void cargarHistorial() {
        modeloHistorial.setRowCount(0);
        List<BajaInventario> bajas = InventarioController.listarBajas(token);
        for (BajaInventario b : bajas) {
            modeloHistorial.addRow(new Object[]{
                b.getNombreProducto(),
                b.getIdLote() != null ? "Lote " + b.getIdLote() : "—",
                b.getCantidad(),
                b.getMotivo(),
                "S/ " + b.getCostoUnitario().setScale(2),
                b.getNombreResponsable(),
                b.getFechaHora() != null ? b.getFechaHora().format(FMT) : "—"
            });
        }
        mostrarExito("Historial: " + bajas.size() + " registros");
    }

    // ── Helpers UI ───────────────────────────────────────────────────────────

    private void seccion(JPanel p, String texto) {
        JLabel lbl = new JLabel(texto);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lbl);
        p.add(Box.createRigidArea(new Dimension(0, 6)));
    }

    private JPanel campoRow(String etiqueta, JTextField f) {
        JPanel row = new JPanel(new GridLayout(2, 1, 0, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        row.add(lbl);
        row.add(f);
        return row;
    }

    private JTextField campo(String val) {
        JTextField f = new JTextField(val);
        GalaxTheme.estilizarCampo(f);
        return f;
    }

    private JPanel fichaFila(String etiqueta, JLabel valor) {
        JPanel row = new JPanel(new GridLayout(2, 1, 0, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 46));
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
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        am.put("buscar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { buscarProducto(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "baja");
        am.put("baja", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { registrarBaja(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refrescar");
        am.put("refrescar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarHistorial(); }
        });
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

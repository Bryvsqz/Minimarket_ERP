package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * IngresoMercaderiaView (ERP) — registro de ingreso de mercadería con soporte
 * de lotes y vencimiento (Must RF-INV-01). Espejo de galax_ingreso_mercaderia_lote.html.
 *
 * Si el producto es perecible, el formulario solicita número de lote y fecha de
 * vencimiento; si no, esos campos quedan deshabilitados.
 *
 * Atajos: F3 buscar producto, F9 confirmar ingreso, F5 limpiar, Esc cerrar.
 */
public class IngresoMercaderiaView extends JFrame {

    private final String token;
    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // ── Campos del formulario ─────────────────────────────────────────────────
    private JTextField campoProducto;
    private JLabel     lblNombreProducto;
    private JLabel     lblStockActual;
    private JLabel     lblPerecible;
    private JLabel     lblCategoria;
    private JTextField campoQty;
    private JTextField campoCosto;
    private JTextField campoNumLote;
    private JTextField campoFechaVenc;
    private JLabel     labelMensaje;

    // Historial de ingresos recientes en la sesión
    private DefaultTableModel modeloHistorial;

    // Producto seleccionado actualmente
    private Producto productoActual;

    public IngresoMercaderiaView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Ingreso de mercadería");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1080, 680);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            construirPanelFormulario(), construirPanelHistorial());
        split.setResizeWeight(0.5);
        split.setDividerSize(1);
        split.setBorder(null);
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(split, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Buscar producto  ·  F9 Registrar ingreso  ·  F5 Limpiar");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
    }

    // ── Paneles ──────────────────────────────────────────────────────────────

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Ingreso de mercadería");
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

        // Sección: buscar producto
        JLabel secBusq = new JLabel("PRODUCTO");
        secBusq.setFont(GalaxTheme.FUENTE_CAPTION);
        secBusq.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        secBusq.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(secBusq);
        p.add(Box.createRigidArea(new Dimension(0, 6)));

        JPanel filaBusq = new JPanel(new BorderLayout(8, 0));
        filaBusq.setOpaque(false);
        filaBusq.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaBusq.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoProducto = new JTextField();
        GalaxTheme.estilizarCampo(campoProducto);
        campoProducto.setToolTipText("Nombre o código de barras — Enter o F3");
        campoProducto.addActionListener(e -> buscarProducto());
        JButton btnBuscar = GalaxTheme.botonSecundario("F3  Buscar");
        btnBuscar.addActionListener(e -> buscarProducto());
        filaBusq.add(campoProducto, BorderLayout.CENTER);
        filaBusq.add(btnBuscar, BorderLayout.EAST);
        p.add(filaBusq);
        p.add(Box.createRigidArea(new Dimension(0, 12)));

        // Info del producto seleccionado
        lblNombreProducto = fichaValor("—");
        lblStockActual    = fichaValor("—");
        lblPerecible      = fichaValor("—");
        lblCategoria      = fichaValor("—");

        p.add(fichaFila("Producto seleccionado:", lblNombreProducto));
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        p.add(fichaFila("Stock actual:", lblStockActual));
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        p.add(fichaFila("Perecible:", lblPerecible));
        p.add(Box.createRigidArea(new Dimension(0, 16)));

        // Separador
        JSeparator sep = new JSeparator();
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setForeground(GalaxTheme.BORDE);
        p.add(sep);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        // Sección: detalles del ingreso
        JLabel secDet = new JLabel("DETALLES DEL INGRESO");
        secDet.setFont(GalaxTheme.FUENTE_CAPTION);
        secDet.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        secDet.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(secDet);
        p.add(Box.createRigidArea(new Dimension(0, 8)));

        p.add(campoRow("Cantidad (u.):", campoQty = campo("1")));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(campoRow("Costo unitario (S/):", campoCosto = campo("0.00")));
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        // Sección: lote (solo para perecibles)
        JLabel secLote = new JLabel("LOTE (perecibles)");
        secLote.setFont(GalaxTheme.FUENTE_CAPTION);
        secLote.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        secLote.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(secLote);
        p.add(Box.createRigidArea(new Dimension(0, 8)));

        campoNumLote   = campo("");
        campoFechaVenc = campo("");
        campoNumLote.setToolTipText("Ej: LOT-2026-001");
        campoFechaVenc.setToolTipText("Formato: dd/MM/yyyy");
        campoNumLote.setEnabled(false);
        campoFechaVenc.setEnabled(false);

        p.add(campoRow("N.° de lote:", campoNumLote));
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(campoRow("Fecha de vencimiento:", campoFechaVenc));
        p.add(Box.createRigidArea(new Dimension(0, 24)));

        JButton btnRegistrar = GalaxTheme.botonPrimario("F9  Registrar ingreso");
        btnRegistrar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRegistrar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnRegistrar.addActionListener(e -> registrarIngreso());
        p.add(btnRegistrar);

        return p;
    }

    private JPanel construirPanelHistorial() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        JLabel tit = new JLabel("Ingresos de esta sesión");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        p.add(tit, BorderLayout.NORTH);

        modeloHistorial = new DefaultTableModel(
            new Object[]{"Producto", "Cant.", "Costo/u.", "Lote", "Venc."}, 0) {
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
        int[] anchos = {160, 50, 70, 80, 80};
        for (int i = 0; i < anchos.length; i++)
            tablaHistorial.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        p.add(new JScrollPane(tablaHistorial), BorderLayout.CENTER);
        return p;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void buscarProducto() {
        String texto = campoProducto.getText().trim();
        if (texto.isEmpty()) { mostrarError("Ingrese un nombre o código de barras."); return; }

        List<Producto> encontrados = InventarioController.buscarProductos(token, texto);
        if (encontrados.isEmpty()) {
            mostrarError("No se encontraron productos con \"" + texto + "\".");
            productoActual = null;
            limpiarInfoProducto();
            return;
        }
        if (encontrados.size() == 1) {
            seleccionarProducto(encontrados.get(0));
        } else {
            // Hay varios resultados: mostrar selector
            String[] opciones = encontrados.stream()
                .map(pr -> pr.getCodigoBarras() + " — " + pr.getNombre())
                .toArray(String[]::new);
            String sel = (String) JOptionPane.showInputDialog(this,
                "Se encontraron " + encontrados.size() + " productos. Seleccione:",
                "Seleccionar producto", JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
            if (sel == null) return;
            int idx = 0;
            for (int i = 0; i < opciones.length; i++) {
                if (opciones[i].equals(sel)) { idx = i; break; }
            }
            seleccionarProducto(encontrados.get(idx));
        }
    }

    private void seleccionarProducto(Producto p) {
        productoActual = p;
        lblNombreProducto.setText(p.getNombre());
        lblStockActual.setText(String.valueOf(p.getStock()));
        lblPerecible.setText(p.isEsPerecible() ? "Sí" : "No");

        // Habilitar/deshabilitar campos de lote según si es perecible
        campoNumLote.setEnabled(p.isEsPerecible());
        campoFechaVenc.setEnabled(p.isEsPerecible());
        if (!p.isEsPerecible()) {
            campoNumLote.setText("");
            campoFechaVenc.setText("");
        }
        mostrarExito("Producto cargado: " + p.getNombre());
    }

    private void limpiarInfoProducto() {
        lblNombreProducto.setText("—");
        lblStockActual.setText("—");
        lblPerecible.setText("—");
        campoNumLote.setEnabled(false);
        campoFechaVenc.setEnabled(false);
    }

    private void registrarIngreso() {
        if (productoActual == null) {
            mostrarError("Seleccione un producto primero (F3).");
            return;
        }
        int cantidad;
        BigDecimal costo;
        try {
            cantidad = Integer.parseInt(campoQty.getText().trim());
            costo    = new BigDecimal(campoCosto.getText().trim());
        } catch (NumberFormatException ex) {
            mostrarError("Cantidad o costo con formato inválido.");
            return;
        }
        String numLote = null;
        LocalDate fechaVenc = null;
        if (productoActual.isEsPerecible()) {
            numLote = campoNumLote.getText().trim();
            String fv = campoFechaVenc.getText().trim();
            try {
                fechaVenc = LocalDate.parse(fv, FMT_FECHA);
            } catch (DateTimeParseException ex) {
                mostrarError("Fecha de vencimiento inválida (use dd/MM/yyyy).");
                return;
            }
        }

        ResultadoInventario r = InventarioController.registrarIngreso(
            token, productoActual.getId(), cantidad, costo, numLote, fechaVenc);

        if (r.fueExitoso()) {
            // Añadir al historial local de la sesión
            modeloHistorial.addRow(new Object[]{
                productoActual.getNombre(), cantidad,
                "S/ " + costo.setScale(2),
                numLote != null ? numLote : "—",
                fechaVenc != null ? fechaVenc.format(FMT_FECHA) : "—"
            });
            // Actualizar stock mostrado
            lblStockActual.setText(String.valueOf(productoActual.getStock() + cantidad));
            // Limpiar campos de cantidad/costo/lote
            campoQty.setText("1");
            campoCosto.setText("0.00");
            campoNumLote.setText("");
            campoFechaVenc.setText("");
            mostrarExito(r.getMensaje());
        } else {
            mostrarError(r.getMensaje());
        }
    }

    // ── Helpers UI ───────────────────────────────────────────────────────────

    private JPanel campoRow(String etiqueta, JTextField campo) {
        JPanel row = new JPanel(new GridLayout(2, 1, 0, 3));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        row.add(lbl);
        row.add(campo);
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
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "registrar");
        am.put("registrar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { registrarIngreso(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "limpiar");
        am.put("limpiar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                productoActual = null;
                campoProducto.setText("");
                campoQty.setText("1");
                campoCosto.setText("0.00");
                campoNumLote.setText("");
                campoFechaVenc.setText("");
                limpiarInfoProducto();
                mostrarExito("Formulario limpiado.");
            }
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

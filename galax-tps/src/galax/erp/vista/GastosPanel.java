package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.ResultadoFinanzas;
import galax.erp.dominio.Gasto;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.ToggleSegmentado;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * GastosPanel — pestaña "Gastos" del módulo Finanzas (Should RF-FIN-02), espejo de
 * galax_gastos_lista.html y galax_gasto_registro.html. Panel in-shell (antes tab
 * interno del JFrame FinanzasView): KPIs por categoría + detalle del período +
 * registro por diálogo modal. Cada gasto alimenta el estado de resultados y el
 * flujo de caja del período.
 */
public class GastosPanel extends JPanel {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;

    private JLabel lblAlquiler, lblServicios, lblPersonal, lblOtros, lblTotal;
    private DefaultTableModel modeloGastos;
    private PeriodoSelector selector;

    public GastosPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);

        refrescar(selector.periodo());
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Gastos operativos");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        JButton btnNuevo = GalaxTheme.botonPrimario("Registrar gasto");
        btnNuevo.addActionListener(e -> abrirDialogoGasto());
        der.add(selector);
        der.add(btnExportar);
        der.add(btnNuevo);

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirCuerpo() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // KPIs por categoría
        lblAlquiler  = new JLabel("—");
        lblServicios = new JLabel("—");
        lblPersonal  = new JLabel("—");
        lblOtros     = new JLabel("—");
        lblTotal     = new JLabel("—");

        JPanel kpis = new JPanel(new GridLayout(1, 5, 10, 0));
        kpis.setOpaque(false);
        kpis.add(kpiGasto("Alquiler",  lblAlquiler,  false));
        kpis.add(kpiGasto("Servicios", lblServicios, false));
        kpis.add(kpiGasto("Personal",  lblPersonal,  false));
        kpis.add(kpiGasto("Otros",     lblOtros,     false));
        kpis.add(kpiGasto("Total",     lblTotal,     true));
        p.add(kpis, BorderLayout.NORTH);

        // Tabla de gastos del período
        modeloGastos = new DefaultTableModel(
            new String[]{"Fecha", "Categoría", "Descripción", "Monto (S/)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloGastos);
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(360);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(110);
        javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private JPanel kpiGasto(String titulo, JLabel valorLabel, boolean esTotal) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(esTotal ? new Color(248, 230, 230) : GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(esTotal ? new Color(232, 196, 196) : GalaxTheme.BORDE, 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        JLabel lbl = new JLabel(titulo);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(esTotal ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_SECUNDARIO);
        card.add(lbl, BorderLayout.NORTH);
        valorLabel.setFont(GalaxTheme.FUENTE_SUBTITULO);
        valorLabel.setForeground(esTotal ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
        card.add(valorLabel, BorderLayout.CENTER);
        return card;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            List<Gasto>    gastos;
            List<Object[]> sumas;
            @Override protected Void doInBackground() {
                gastos = FinanzasController.listarGastos(token, periodo);
                sumas  = FinanzasController.sumasGastoPorCategoria(token, periodo);
                return null;
            }
            @Override protected void done() { pintar(gastos, sumas); }
        };
        worker.execute();
    }

    private void pintar(List<Gasto> gastos, List<Object[]> sumas) {
        Map<String, BigDecimal> map = new HashMap<>();
        for (Object[] s : sumas) map.put((String) s[0], (BigDecimal) s[1]);
        lblAlquiler .setText(Fmt.soles(map.getOrDefault("ALQUILER",  BigDecimal.ZERO)));
        lblServicios.setText(Fmt.soles(map.getOrDefault("SERVICIOS", BigDecimal.ZERO)));
        lblPersonal .setText(Fmt.soles(map.getOrDefault("PERSONAL",  BigDecimal.ZERO)));
        lblOtros    .setText(Fmt.soles(map.getOrDefault("OTROS",     BigDecimal.ZERO)));
        BigDecimal total = map.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        lblTotal.setText(Fmt.soles(total));

        modeloGastos.setRowCount(0);
        for (Gasto g : gastos) {
            modeloGastos.addRow(new Object[]{
                g.getFecha() != null ? g.getFecha().format(FMT_FECHA) : "—",
                g.getCategoria(),
                g.getDescripcion() != null ? g.getDescripcion() : "",
                Fmt.dec(g.getMonto())
            });
        }
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        List<Gasto> gastos = FinanzasController.listarGastos(token, periodo);
        List<String[]> filas = new java.util.ArrayList<>();
        for (Gasto g : gastos)
            filas.add(new String[]{
                g.getFecha() != null ? g.getFecha().format(FMT_FECHA) : "—",
                g.getCategoria(),
                g.getDescripcion() != null ? g.getDescripcion() : "",
                Fmt.dec(g.getMonto())
            });
        Doc doc = new Doc("Gastos operativos")
            .meta("Período", periodo)
            .par("Alquiler", lblAlquiler.getText())
            .par("Servicios", lblServicios.getText())
            .par("Personal", lblPersonal.getText())
            .par("Otros", lblOtros.getText())
            .par("Total", lblTotal.getText())
            .seccion("Detalle del período")
            .tabla(new String[]{"Fecha", "Categoría", "Descripción", "Monto (S/)"}, filas);
        ExportadorErp.exportarDesde(this, "gastos_" + periodo, doc);
    }

    // ── Diálogo — Registrar gasto (RF-FIN-02) ────────────────────────────────

    private void abrirDialogoGasto() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, "Registrar gasto", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(460, 430);
        dlg.setLocationRelativeTo(owner);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        dlg.setLayout(new BorderLayout());

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        dlg.add(acento, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(14, 18, 8, 18));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        form.add(etiqueta("Categoría *"), gbc);
        gbc.gridy = 1;
        // Toggle segmentado (espejo del mockup: Alquiler | Servicios | Personal | Otros)
        ToggleSegmentado toggleCat = new ToggleSegmentado("Alquiler", "Servicios", "Personal", "Otros");
        form.add(toggleCat, gbc);

        gbc.gridy = 2; gbc.gridwidth = 1;
        form.add(etiqueta("Monto (S/) *"), gbc);
        gbc.gridx = 1;
        form.add(etiqueta("Fecha *"), gbc);

        gbc.gridy = 3; gbc.gridx = 0;
        JTextField txtMonto = crearCampo();
        JLabel hintMonto = new JLabel(" ");
        hintMonto.setFont(GalaxTheme.FUENTE_CAPTION);
        hintMonto.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        txtMonto.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            void validar() {
                String s = txtMonto.getText().trim().replace(",", ".");
                boolean valido = false;
                try { valido = new BigDecimal(s).signum() > 0; } catch (Exception ignored) {}
                hintMonto.setText(s.isEmpty() ? " " : (valido ? " " : "Debe ser mayor que cero."));
                hintMonto.setForeground(valido || s.isEmpty() ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.ACCION_PRIMARIA);
            }
            public void insertUpdate(javax.swing.event.DocumentEvent e)  { validar(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e)  { validar(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { validar(); }
        });
        form.add(txtMonto, gbc);
        gbc.gridx = 1;
        JTextField txtFecha = crearCampo();
        txtFecha.setText(LocalDate.now().format(FMT_FECHA));
        form.add(txtFecha, gbc);

        gbc.gridy = 4; gbc.gridx = 0; gbc.gridwidth = 1;
        form.add(hintMonto, gbc);

        gbc.gridy = 5; gbc.gridx = 0; gbc.gridwidth = 2;
        form.add(etiqueta("Medio de pago *"), gbc);
        gbc.gridy = 6;
        ToggleSegmentado toggleMedio = new ToggleSegmentado("Efectivo", "Digital");
        form.add(toggleMedio, gbc);

        gbc.gridy = 7; gbc.gridx = 0; gbc.gridwidth = 2;
        form.add(etiqueta("Descripción (opcional)"), gbc);
        gbc.gridy = 8;
        JTextField txtDesc = crearCampo();
        txtDesc.putClientProperty("JTextField.placeholderText", "Recibo de luz · junio");
        form.add(txtDesc, gbc);

        gbc.gridy = 9;
        JPanel aviso = new JPanel(new BorderLayout(8, 0));
        aviso.setBackground(new Color(232, 241, 248));
        aviso.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(156, 196, 228), 1, true),
            new EmptyBorder(8, 10, 8, 10)));
        JLabel lblAviso = new JLabel("<html>Este gasto se sumará al <b>estado de resultados</b> y al <b>flujo de caja</b> del período.</html>");
        lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
        lblAviso.setForeground(new Color(27, 108, 168));
        aviso.add(lblAviso, BorderLayout.CENTER);
        form.add(aviso, gbc);

        dlg.add(form, BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(new MatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancel = GalaxTheme.botonSecundario("Cancelar");
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar gasto");

        btnCancel.addActionListener(e -> dlg.dispose());
        btnGuardar.addActionListener(e -> {
            try {
                String cat    = Gasto.CATEGORIAS[indiceDeToggle(toggleCat)];
                String montoS = txtMonto.getText().trim().replace(",", ".");
                if (montoS.isEmpty()) { mostrarError(dlg, "Ingrese el monto."); return; }
                BigDecimal monto = new BigDecimal(montoS);
                if (monto.signum() <= 0) { mostrarError(dlg, "El monto debe ser mayor que cero."); return; }
                LocalDate fecha  = LocalDate.parse(txtFecha.getText().trim(), FMT_FECHA);
                String desc = txtDesc.getText().trim();
                String medio = indiceDeToggle(toggleMedio) == 1 ? Gasto.MEDIO_DIGITAL : Gasto.MEDIO_EFECTIVO;

                ResultadoFinanzas res = FinanzasController.registrarGasto(
                    token, cat, monto, fecha, desc.isEmpty() ? null : desc, medio);

                if (res.fueExitoso()) {
                    dlg.dispose();
                    JOptionPane.showMessageDialog(this, res.getMensaje(),
                        "Gasto registrado", JOptionPane.INFORMATION_MESSAGE);
                    refrescar(selector.periodo());
                } else {
                    mostrarError(dlg, res.getMensaje());
                }
            } catch (NumberFormatException ex) {
                mostrarError(dlg, "El monto debe ser un número válido (ej: 420.00).");
            } catch (Exception ex) {
                mostrarError(dlg, "Fecha inválida. Use el formato dd/MM/yyyy.");
            }
        });

        botones.add(btnCancel);
        botones.add(btnGuardar);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Índice en Gasto.CATEGORIAS ("Alquiler"→0 ... "Otros"→3) según el toggle elegido. */
    private static int indiceDeToggle(ToggleSegmentado toggle) {
        switch (toggle.getSeleccion()) {
            case "Servicios": return 1;
            case "Personal":  return 2;
            case "Otros":     return 3;
            default:          return 0; // "Alquiler"
        }
    }

    private static JTextField crearCampo() {
        JTextField tf = new JTextField();
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }

    private static JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(new Color(73, 80, 87));
        return l;
    }

    private static void mostrarError(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }
}

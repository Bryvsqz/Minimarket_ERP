package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.LineaPresupuesto;
import galax.erp.controlador.FinanzasController.ResultadoFinanzas;
import galax.erp.dominio.Gasto;
import galax.erp.seguridad.GestorSesion;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PresupuestoPanel — pestaña "Presupuesto" del módulo Finanzas (Could RF-FIN-04),
 * espejo de galax_presupuesto_ejecucion.html. Panel in-shell (antes tab interno
 * del JFrame FinanzasView): presupuesto vs. gasto ejecutado por categoría, con
 * alerta cuando alguna se excede o está por superar. Definirlo es EXCLUSIVO del
 * Gerente (diálogo modal).
 */
public class PresupuestoPanel extends JPanel {

    private static final int COL_AVANCE = 4;
    private static final int COL_ESTADO = 5;
    private static final Color BARRA_FONDO = new Color(0xF1, 0xF2, 0xF4);
    private static final Color EXCEDIDO_BG = new Color(0xFB, 0xED, 0xED);
    private static final Color POR_SUPERAR_BG = new Color(0xFB, 0xF1, 0xDF);
    private static final Color POR_SUPERAR_FG = new Color(0x9A, 0x6A, 0x1B);
    private static final Color EN_META_BG = new Color(0xF1, 0xF2, 0xF4);

    private final String token;
    private final boolean esGerente;

    private DefaultTableModel modeloPresupuesto;
    private JPanel panelAlerta;
    private JLabel lblAlertaTexto;
    private PeriodoSelector selector;
    /** Líneas vigentes (sin la fila Total), alineadas 1:1 con las filas de la tabla. */
    private List<LineaPresupuesto> lineasActuales = List.of();

    public PresupuestoPanel(String token) {
        this.token     = token;
        this.esGerente = GestorSesion.getUsuario(token) != null
                      && GestorSesion.getUsuario(token).esGerente();

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirNorte(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        refrescar(selector.periodo());
    }

    private JComponent construirNorte() {
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);

        // Alerta (visible solo si alguna categoría se excede / está por superar)
        panelAlerta = new JPanel(new BorderLayout(8, 0));
        panelAlerta.setBackground(new Color(251, 237, 237));
        panelAlerta.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(233, 183, 183), 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        lblAlertaTexto = new JLabel();
        lblAlertaTexto.setFont(GalaxTheme.FUENTE_BODY);
        lblAlertaTexto.setForeground(GalaxTheme.ACCION_PRIMARIA);
        panelAlerta.add(lblAlertaTexto, BorderLayout.CENTER);
        panelAlerta.setVisible(false);
        norte.add(panelAlerta, BorderLayout.NORTH);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Presupuesto vs. ejecución");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titulo, BorderLayout.WEST);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        der.add(selector);
        der.add(btnExportar);
        if (esGerente) {
            JButton btnDef = GalaxTheme.botonPrimario("Definir presupuesto");
            btnDef.addActionListener(e -> abrirDialogoPresupuesto());
            der.add(btnDef);
        }
        barra.add(der, BorderLayout.EAST);
        norte.add(barra, BorderLayout.SOUTH);
        return norte;
    }

    private JComponent construirTabla() {
        modeloPresupuesto = new DefaultTableModel(
            new String[]{"Categoría", "Presup.", "Ejecutado", "Desv.", "Avance", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloPresupuesto);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {140, 110, 110, 90, 100, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        for (int i = 1; i <= 3; i++) {
            DefaultTableCellRenderer der = new DefaultTableCellRenderer() {
                @Override public Component getTableCellRendererComponent(JTable t, Object v,
                        boolean sel, boolean foc, int fila, int col) {
                    Component c = super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
                    c.setFont(fila >= lineasActuales.size() ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
                    return c;
                }
            };
            der.setHorizontalAlignment(SwingConstants.RIGHT);
            tabla.getColumnModel().getColumn(i).setCellRenderer(der);
        }
        tabla.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int fila, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
                c.setFont(fila >= lineasActuales.size() ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
                return c;
            }
        });
        tabla.getColumnModel().getColumn(COL_AVANCE).setCellRenderer(new AvanceRenderer());
        tabla.getColumnModel().getColumn(COL_ESTADO).setCellRenderer(new EstadoRenderer());

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    /** Barra de progreso pintada (6 px, fondo #F1F2F4, relleno burdeos), como el mockup. */
    private class AvanceRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            if (fila >= lineasActuales.size()) {
                // Fila Total: solo texto "NN%"
                JLabel l = new JLabel(String.valueOf(v), SwingConstants.RIGHT);
                l.setFont(GalaxTheme.FUENTE_CAPTION);
                l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                l.setOpaque(true);
                l.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
                return l;
            }
            int pct = lineasActuales.get(fila).pctAvance();
            JPanel wrap = new JPanel(new BorderLayout());
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            wrap.setBorder(new EmptyBorder(0, 8, 0, 8));
            JComponent barra = Componentes.barra(pct, GalaxTheme.ACCION_PRIMARIA);
            barra.setPreferredSize(new Dimension(10, 6));
            JPanel centrado = new JPanel(new GridBagLayout());
            centrado.setOpaque(false);
            centrado.add(barra);
            wrap.add(centrado, BorderLayout.CENTER);
            return wrap;
        }
    }

    /** Badge de estado con la paleta exacta del mockup. */
    private class EstadoRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            if (fila < lineasActuales.size()) {
                String estado = lineasActuales.get(fila).estado();
                Color bg, fg;
                if ("Excedido".equals(estado))        { bg = EXCEDIDO_BG;    fg = GalaxTheme.ACCION_PRIMARIA; }
                else if ("Por superar".equals(estado)) { bg = POR_SUPERAR_BG; fg = POR_SUPERAR_FG; }
                else                                    { bg = EN_META_BG;     fg = GalaxTheme.TEXTO_SECUNDARIO; }
                wrap.add(Componentes.pill(estado, fg, bg));
            }
            return wrap;
        }
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<List<LineaPresupuesto>, Void> worker = new SwingWorker<>() {
            @Override protected List<LineaPresupuesto> doInBackground() {
                return FinanzasController.obtenerPresupuesto(token, periodo);
            }
            @Override protected void done() {
                try { pintar(get()); } catch (Exception ignored) { }
            }
        };
        worker.execute();
    }

    private void pintar(List<LineaPresupuesto> lineas) {
        lineasActuales = lineas;
        modeloPresupuesto.setRowCount(0);
        List<String> alertas = new ArrayList<>();
        BigDecimal totalPresup = BigDecimal.ZERO, totalEjec = BigDecimal.ZERO;
        for (LineaPresupuesto l : lineas) {
            BigDecimal desv = l.desviacion();
            String desStr = (desv.signum() >= 0 ? "+" : "−") + Fmt.entero(desv.abs().longValue());
            modeloPresupuesto.addRow(new Object[]{
                l.categoria,
                Fmt.entero(l.presupuestado.longValue()),
                Fmt.entero(l.ejecutado.longValue()),
                desStr,
                l.pctAvance() + "%",
                l.estado()
            });
            totalPresup = totalPresup.add(l.presupuestado);
            totalEjec   = totalEjec.add(l.ejecutado);
            if ("Excedido".equals(l.estado()))
                alertas.add(l.categoria + " superó su presupuesto (+" + desv.abs().toPlainString() + ")");
            else if ("Por superar".equals(l.estado()))
                alertas.add(l.categoria + " está por superar su presupuesto (" + l.pctAvance() + "%)");
        }

        // Fila Total (tfoot del mockup): suma de presupuestado/ejecutado + % global.
        if (!lineas.isEmpty()) {
            BigDecimal desvTotal = totalEjec.subtract(totalPresup);
            int pctTotal = totalPresup.signum() == 0 ? 0
                : totalEjec.multiply(BigDecimal.valueOf(100))
                    .divide(totalPresup, 0, RoundingMode.HALF_UP).intValue();
            modeloPresupuesto.addRow(new Object[]{
                "Total",
                Fmt.entero(totalPresup.longValue()),
                Fmt.entero(totalEjec.longValue()),
                (desvTotal.signum() >= 0 ? "+" : "−") + Fmt.entero(desvTotal.abs().longValue()),
                pctTotal + "%",
                ""
            });
        }

        if (!alertas.isEmpty()) {
            lblAlertaTexto.setText("<html><b>" + String.join("</b> · <b>", alertas) + "</b> en este período.</html>");
            panelAlerta.setVisible(true);
        } else {
            panelAlerta.setVisible(false);
        }
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        List<String[]> filas = new ArrayList<>();
        for (int i = 0; i < modeloPresupuesto.getRowCount(); i++)
            filas.add(new String[]{
                String.valueOf(modeloPresupuesto.getValueAt(i, 0)), String.valueOf(modeloPresupuesto.getValueAt(i, 1)),
                String.valueOf(modeloPresupuesto.getValueAt(i, 2)), String.valueOf(modeloPresupuesto.getValueAt(i, 3)),
                String.valueOf(modeloPresupuesto.getValueAt(i, 4)), String.valueOf(modeloPresupuesto.getValueAt(i, 5))
            });
        Doc doc = new Doc("Presupuesto vs. ejecución")
            .meta("Período", periodo)
            .tabla(new String[]{"Categoría", "Presup.", "Ejecutado", "Desv.", "Avance", "Estado"}, filas);
        ExportadorErp.exportarDesde(this, "presupuesto_" + periodo, doc);
    }

    // ── Diálogo — Definir presupuesto (solo Gerente, RF-FIN-04) ──────────────

    private void abrirDialogoPresupuesto() {
        String periodo = selector.periodo();
        Window owner = SwingUtilities.getWindowAncestor(this);

        JDialog dlg = new JDialog(owner, "Definir presupuesto", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(420, 470);
        dlg.setResizable(false);
        dlg.setLocationRelativeTo(owner);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        dlg.setLayout(new BorderLayout());

        // Cabecera: franja burdeos + título + cerrar (mismo patrón que los demás diálogos).
        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.setBackground(GalaxTheme.FONDO_PANEL);
        JPanel franja = new JPanel();
        franja.setBackground(GalaxTheme.ACCION_PRIMARIA);
        franja.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4));
        franja.setPreferredSize(new Dimension(10, 4));
        norte.add(franja);
        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(GalaxTheme.FONDO_PANEL);
        head.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(11, 18, 11, 18)));
        JLabel titulo = new JLabel("Definir presupuesto");
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        head.add(titulo, BorderLayout.WEST);
        JLabel cerrar = new JLabel("✕");
        cerrar.setFont(GalaxTheme.FUENTE_BODY);
        cerrar.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        cerrar.setCursor(new Cursor(Cursor.HAND_CURSOR));
        cerrar.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { dlg.dispose(); }
        });
        head.add(cerrar, BorderLayout.EAST);
        norte.add(head);
        dlg.add(norte, BorderLayout.NORTH);

        // Cuerpo: una fila etiqueta+campo por categoría de gasto.
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(13, 18, 8, 18));

        JLabel sub = new JLabel("Monto presupuestado por categoría · " + periodo);
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(sub);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 11)));

        List<LineaPresupuesto> existentes = FinanzasController.obtenerPresupuesto(token, periodo);
        Map<String, BigDecimal> mapPres = new HashMap<>();
        for (LineaPresupuesto l : existentes) mapPres.put(l.categoria, l.presupuestado);

        JTextField[] campos = new JTextField[Gasto.CATEGORIAS.length];
        for (int i = 0; i < Gasto.CATEGORIAS.length; i++) {
            String cat = Gasto.CATEGORIAS[i];
            JLabel lbl = new JLabel(capitalizar(cat) + " (S/)");
            lbl.setFont(GalaxTheme.FUENTE_CAPTION);
            lbl.setForeground(GalaxTheme.ACCION_SECUNDARIA);
            lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
            cuerpo.add(lbl);
            cuerpo.add(Box.createRigidArea(new Dimension(0, 4)));

            JTextField tf = new JTextField();
            GalaxTheme.estilizarCampo(tf);
            BigDecimal val = mapPres.getOrDefault(cat, BigDecimal.ZERO);
            tf.setText(val.signum() > 0 ? val.setScale(2, RoundingMode.HALF_UP).toPlainString() : "");
            tf.setAlignmentX(Component.LEFT_ALIGNMENT);
            tf.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
            cuerpo.add(tf);
            cuerpo.add(Box.createRigidArea(new Dimension(0, 11)));
            campos[i] = tf;
        }
        cuerpo.add(Box.createVerticalGlue());
        dlg.add(cuerpo, BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancel = GalaxTheme.botonSecundario("Cancelar");
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");

        btnCancel.addActionListener(e -> dlg.dispose());
        btnGuardar.addActionListener(e -> {
            boolean hayError = false;
            for (int i = 0; i < Gasto.CATEGORIAS.length; i++) {
                String texto = campos[i].getText().trim();
                if (texto.isEmpty()) continue;
                try {
                    BigDecimal monto = new BigDecimal(texto.replace(",", "."));
                    ResultadoFinanzas res = FinanzasController.definirPresupuesto(
                        token, periodo, Gasto.CATEGORIAS[i], monto);
                    if (!res.fueExitoso()) {
                        JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
                        hayError = true;
                        break;
                    }
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(dlg, "Monto inválido en " + capitalizar(Gasto.CATEGORIAS[i]) + ".",
                        "Error", JOptionPane.ERROR_MESSAGE);
                    hayError = true;
                    break;
                }
            }
            if (!hayError) {
                dlg.dispose();
                refrescar(periodo);
            }
        });

        botones.add(btnCancel);
        botones.add(btnGuardar);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private static String capitalizar(String s) {
        return s.isEmpty() ? s : s.charAt(0) + s.substring(1).toLowerCase();
    }
}

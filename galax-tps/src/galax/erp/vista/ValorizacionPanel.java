package galax.erp.vista;

import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.ValorizacionFecha;
import galax.erp.persistencia.dao.ProductoDAO.FilaValorizacion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * ValorizacionPanel — pestaña "Valorización" del módulo Inventario (RF-INV-02, Should).
 * Espejo de galax_valorizacion_inventario.html: valor total del inventario a costo
 * promedio y una tabla por categoría con productos, unidades, valor y participación.
 *
 * La FECHA DE CORTE es seleccionable (hasta hoy). El stock a esa fecha se reconstruye
 * del audit trail de movimientos (movimiento_stock); el costo usado es el costo promedio
 * vigente. Cambiar la fecha recalcula el valor y la tabla.
 */
public class ValorizacionPanel extends JPanel {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;

    private final String token;
    private LocalDate corte = LocalDate.now();

    private JLabel lblValorTotal;
    private JSpinner spinnerFecha;
    private JLabel lblPie;
    private DefaultTableModel modelo;
    private final List<Double> porcentajes = new ArrayList<>();

    public ValorizacionPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 13));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirCabecera(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        lblPie = new JLabel(" ");
        lblPie.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(lblPie, BorderLayout.SOUTH);

        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) cargar();
        });
        cargar();
    }

    private JComponent construirCabecera() {
        JPanel fila = new JPanel(new BorderLayout(11, 0));
        fila.setOpaque(false);

        // Valor total a costo promedio (a la fecha de corte)
        JPanel cardValor = tarjeta();
        cardValor.setLayout(new BorderLayout(0, 3));
        cardValor.setBorder(new EmptyBorder(12, 16, 12, 16));
        JLabel t = new JLabel("Valor del inventario a costo promedio");
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.setBorder(new EmptyBorder(0, 0, 0, 3));
        lblValorTotal = new JLabel("—");
        lblValorTotal.setFont(new Font("Segoe UI", Font.BOLD, 26));
        lblValorTotal.setForeground(BURDEOS);
        lblValorTotal.setBorder(new EmptyBorder(0, 0, 0, 3));
        cardValor.add(t, BorderLayout.NORTH);
        cardValor.add(lblValorTotal, BorderLayout.CENTER);

        // Fecha de corte (seleccionable, hasta hoy)
        JPanel cardFecha = tarjeta();
        cardFecha.setLayout(new BorderLayout(0, 5));
        cardFecha.setBorder(new EmptyBorder(12, 16, 12, 16));
        cardFecha.setPreferredSize(new Dimension(220, 0));
        JLabel tf = new JLabel("Fecha de corte");
        tf.setFont(GalaxTheme.FUENTE_CAPTION);
        tf.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tf.setBorder(new EmptyBorder(0, 0, 0, 3));

        SpinnerDateModel model = new SpinnerDateModel();
        model.setValue(new Date());
        model.setEnd(new Date());                // no se puede valorizar el futuro (tope = hoy)
        model.setCalendarField(java.util.Calendar.DAY_OF_MONTH);
        spinnerFecha = new JSpinner(model);
        spinnerFecha.setEditor(new JSpinner.DateEditor(spinnerFecha, "dd/MM/yyyy"));
        spinnerFecha.setFont(GalaxTheme.FUENTE_BODY);
        spinnerFecha.addChangeListener(e -> {
            Date d = (Date) spinnerFecha.getValue();
            corte = d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            cargar();
        });
        cardFecha.add(tf, BorderLayout.NORTH);
        cardFecha.add(spinnerFecha, BorderLayout.CENTER);

        fila.add(cardValor, BorderLayout.CENTER);
        fila.add(cardFecha, BorderLayout.EAST);
        return fila;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"Categoría", "Productos", "Unidades", "Valor (S/)", "% del total"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {220, 90, 100, 120, 200};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c = 1; c <= 3; c++) tabla.getColumnModel().getColumn(c).setCellRenderer(der);
        tabla.getColumnModel().getColumn(4).setCellRenderer(new BarraRenderer());

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    private void cargar() {
        modelo.setRowCount(0);
        porcentajes.clear();
        ValorizacionFecha v = InventarioConsultaController.valorizacionAFecha(token, corte);
        lblValorTotal.setText(Fmt.solesMiles(v.total));

        double totalD = v.total.doubleValue();
        long totProductos = 0, totUnidades = 0;
        for (FilaValorizacion f : v.filas) {
            double pct = totalD <= 0 ? 0 : f.valor.doubleValue() / totalD * 100.0;
            porcentajes.add(pct);
            modelo.addRow(new Object[]{
                f.categoria, f.productos, Fmt.entero(f.unidades),
                Fmt.entero(f.valor.setScale(0, java.math.RoundingMode.HALF_UP).longValue()),
                Math.round(pct) + "%"
            });
            totProductos += f.productos;
            totUnidades += f.unidades;
        }

        boolean esHoy = !corte.isBefore(LocalDate.now());
        String suf = esHoy ? " (hoy)" : " · al cierre del " + corte.format(FMT);
        if (v.filas.isEmpty())
            lblPie.setText("Sin productos valorizados a la fecha de corte" + suf + ".");
        else
            lblPie.setText("Total: " + totProductos + " producto(s) · " + Fmt.entero(totUnidades)
                + " unidades · " + Fmt.solesMiles(v.total) + suf);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private JPanel tarjeta() {
        JPanel card = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(GalaxTheme.BORDE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        return card;
    }

    /** Renderer de la columna "% del total": barra burdeos proporcional + el porcentaje. */
    private class BarraRenderer extends JPanel implements javax.swing.table.TableCellRenderer {
        private double pct;
        private String texto = "";
        private Color fondoCelda = GalaxTheme.FONDO_PANEL;
        BarraRenderer() { setOpaque(true); }

        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                                 boolean foco, int row, int col) {
            this.pct = (row >= 0 && row < porcentajes.size()) ? porcentajes.get(row) : 0;
            this.texto = String.valueOf(value);
            this.fondoCelda = sel ? t.getSelectionBackground() : t.getBackground();
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondoCelda);
            g2.fillRect(0, 0, getWidth(), getHeight());
            int trackW = getWidth() - 56;
            int h = 6, y = (getHeight() - h) / 2;
            g2.setColor(new Color(0xF1, 0xF2, 0xF4));
            g2.fillRoundRect(8, y, Math.max(0, trackW), h, h, h);
            int w = (int) Math.round(Math.max(0, trackW) * Math.max(0, Math.min(100, pct)) / 100.0);
            g2.setColor(BURDEOS);
            g2.fillRoundRect(8, y, Math.max(w, pct > 0 ? h : 0), h, h, h);
            g2.setColor(GalaxTheme.TEXTO_SECUNDARIO);
            g2.setFont(GalaxTheme.FUENTE_CAPTION);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(texto, getWidth() - 40, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
            g2.dispose();
        }
    }
}

package galax.erp.vista;

import galax.erp.controlador.VentasConsultaController;
import galax.erp.controlador.VentasConsultaController.PanelMes;
import galax.erp.controlador.VentasConsultaController.SerieKpis;
import galax.erp.persistencia.dao.VentaDAO.TopProducto;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.PanelColumna;
import galax.util.GalaxTheme;

import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.CategorySeries.CategorySeriesRenderStyle;
import org.knowm.xchart.PieChart;
import org.knowm.xchart.PieChartBuilder;
import org.knowm.xchart.PieSeries.PieSeriesRenderStyle;
import org.knowm.xchart.XChartPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * ResumenVentasPanel — pestaña "Resumen" del módulo Ventas (dashboard del módulo).
 * El selector de rango (Día/Semana/Mes/Año/Histórico) es GLOBAL (barra superior) y
 * aplica a los tres gráficos: ventas por período (línea), métodos de pago (dona) y
 * productos más vendidos. El avance de la meta es del mes en curso.
 */
public class ResumenVentasPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color DORADO  = new Color(0xC1, 0x9A, 0x3C);
    private static final Color PIZARRA = new Color(0x49, 0x50, 0x57);

    private final String token;
    private String rango = VentasConsultaController.SEMANA;
    private final JToggleButton[] botones = new JToggleButton[5];

    private JPanel kpiContainer;
    private JLabel lblChartTitulo;
    private JPanel chartContainer;
    private JPanel metodosContainer;
    private JPanel topContainer;

    public ResumenVentasPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(6, 2, 6, 2));

        kpiContainer = new JPanel(new BorderLayout());
        kpiContainer.setOpaque(false);
        kpiContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpiContainer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 78));
        raiz.add(kpiContainer);
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCardGrafico());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirFilaMedia());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        PanelMes mes = VentasConsultaController.dashboardMes(token);
        raiz.add(construirMeta(mes));

        JScrollPane sp = new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);

        actualizarRango();
    }

    /**
     * Tira de botones del rango: FULL WIDTH dentro del card del gráfico (espejo del
     * mockup). El rango sigue siendo GLOBAL: al cambiarlo se actualizan KPIs, el
     * gráfico de línea, la dona de métodos de pago y el top de productos.
     */
    private JComponent construirBotonesRango() {
        JPanel seg = new JPanel(new GridLayout(1, 5, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Día", "Semana", "Mes", "Año", "Histórico"};
        String[] vals = {VentasConsultaController.DIA, VentasConsultaController.SEMANA,
                         VentasConsultaController.MES, VentasConsultaController.ANIO, VentasConsultaController.HIST};
        for (int i = 0; i < 5; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_CAPTION);
            b.setBorder(new EmptyBorder(4, 0, 4, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(rango));
            b.addActionListener(e -> { rango = val; for (JToggleButton t : botones) estiloToggle(t, t.isSelected()); actualizarRango(); });
            g.add(b);
            botones[i] = b;
            if (val.equals(rango)) b.setSelected(true);
            seg.add(b);
        }
        return seg;
    }

    private void estiloToggle(JToggleButton b, boolean sel) {
        b.setBackground(sel ? BURDEOS : GalaxTheme.FONDO_PANEL);
        b.setForeground(sel ? GalaxTheme.TEXTO_INVERSO : GalaxTheme.ACCION_SECUNDARIA);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
    }

    /** Aplica el rango GLOBAL a KPIs, gráfico de línea, dona y top productos. */
    private void actualizarRango() {
        SerieKpis s = VentasConsultaController.dashboardRango(token, rango);
        reconstruirKpis(s);

        lblChartTitulo.setText(s.tituloSerie);
        chartContainer.removeAll();
        chartContainer.add(graficoLinea(s), BorderLayout.CENTER);
        chartContainer.revalidate(); chartContainer.repaint();

        metodosContainer.removeAll();
        metodosContainer.add(construirMetodosPago(s.metodosPago), BorderLayout.CENTER);
        metodosContainer.revalidate(); metodosContainer.repaint();

        topContainer.removeAll();
        topContainer.add(construirTopProductos(s.topProductos), BorderLayout.CENTER);
        topContainer.revalidate(); topContainer.repaint();
    }

    // ── KPIs ─────────────────────────────────────────────────────────────────
    private void reconstruirKpis(SerieKpis s) {
        JPanel fila = new JPanel(new GridLayout(1, 4, 11, 0));
        fila.setOpaque(false);
        fila.add(Componentes.kpiPlano("Ventas del período", Fmt.solesMiles(s.totalVentas)));
        fila.add(Componentes.kpiPlano("Ticket promedio", Fmt.soles(s.ticketPromedio)));
        fila.add(Componentes.kpiPlano("N° de ventas", Fmt.entero(s.numVentas)));
        fila.add(Componentes.kpiPlano("Clientes nuevos", String.valueOf(s.clientesNuevos)));
        kpiContainer.removeAll();
        kpiContainer.add(fila, BorderLayout.CENTER);
        kpiContainer.revalidate();
        kpiContainer.repaint();
    }

    /** Card del gráfico de línea: título (dinámico) → tira de rango ancha → gráfico. */
    private JComponent construirCardGrafico() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 270));

        lblChartTitulo = new JLabel("Ventas de la semana");
        lblChartTitulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblChartTitulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblChartTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblChartTitulo.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(lblChartTitulo);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        JComponent botones = construirBotonesRango();
        card.add(botones);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(GalaxTheme.FONDO_PANEL);
        chartContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartContainer.setPreferredSize(new Dimension(640, 175));
        card.add(chartContainer);
        return card;
    }

    private JComponent graficoLinea(SerieKpis s) {
        if (s.labels.isEmpty()) return placeholder("Sin ventas en el rango seleccionado.");
        CategoryChart chart = new CategoryChartBuilder().width(640).height(175).build();
        chart.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBorderVisible(false);
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setChartTitleVisible(false);
        chart.getStyler().setDefaultSeriesRenderStyle(CategorySeriesRenderStyle.Line);
        chart.getStyler().setSeriesColors(new Color[]{BURDEOS});
        chart.getStyler().setMarkerSize(5);
        chart.getStyler().setPlotGridVerticalLinesVisible(false);
        chart.getStyler().setPlotGridLinesColor(GalaxTheme.BORDE_SUTIL);
        chart.getStyler().setAxisTickLabelsColor(GalaxTheme.TEXTO_SECUNDARIO);
        chart.addSeries("Ventas", s.labels, s.valores);
        return new XChartPanel<>(chart);
    }

    // ── Fila media: métodos de pago (dona) + productos más vendidos ───────────
    private JComponent construirFilaMedia() {
        JPanel fila = new JPanel(new GridLayout(1, 2, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        metodosContainer = new JPanel(new BorderLayout());
        metodosContainer.setOpaque(false);
        topContainer = new JPanel(new BorderLayout());
        topContainer.setOpaque(false);
        fila.add(metodosContainer);
        fila.add(topContainer);
        return fila;
    }

    private JComponent construirMetodosPago(Map<String, Integer> metodos) {
        JPanel card = cardBlanca("Métodos de pago");
        int total = 0;
        for (int n : metodos.values()) total += n;

        String[] orden = {"EFECTIVO", "YAPE", "PLIN"};
        Color[] colores = {BURDEOS, DORADO, PIZARRA};

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leyenda.setOpaque(false);
        for (int i = 0; i < orden.length; i++) {
            int n = metodos.getOrDefault(orden[i], 0);
            int pct = total == 0 ? 0 : Math.round(n * 100f / total);
            leyenda.add(itemLeyenda(capital(orden[i]) + " " + pct + "%", colores[i]));
        }

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(leyenda, BorderLayout.NORTH);
        contenido.add(total == 0 ? placeholder("Sin ventas en el rango.") : donaMetodos(metodos), BorderLayout.CENTER);
        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    private JComponent donaMetodos(Map<String, Integer> metodos) {
        PieChart pie = new PieChartBuilder().width(220).height(150).build();
        pie.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setLegendVisible(false);
        pie.getStyler().setPlotBorderVisible(false);
        pie.getStyler().setDefaultSeriesRenderStyle(PieSeriesRenderStyle.Donut);
        pie.getStyler().setDonutThickness(0.42);
        pie.getStyler().setLabelsVisible(false);
        pie.getStyler().setSeriesColors(new Color[]{BURDEOS, DORADO, PIZARRA});
        pie.addSeries("Efectivo", metodos.getOrDefault("EFECTIVO", 0));
        pie.addSeries("Yape", metodos.getOrDefault("YAPE", 0));
        pie.addSeries("Plin", metodos.getOrDefault("PLIN", 0));
        return new XChartPanel<>(pie);
    }

    private JComponent construirTopProductos(List<TopProducto> top) {
        JPanel card = cardBlanca("Productos más vendidos");
        if (top.isEmpty()) {
            card.add(placeholder("Sin ventas en el rango."), BorderLayout.CENTER);
            return card;
        }
        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        double max = top.get(0).monto.doubleValue();
        for (TopProducto p : top) {
            JPanel fila = new JPanel(new BorderLayout());
            fila.setOpaque(false);
            fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
            JLabel nombre = new JLabel(p.nombre);
            nombre.setFont(GalaxTheme.FUENTE_CAPTION);
            nombre.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            JLabel monto = new JLabel(Fmt.solesMiles(p.monto));
            monto.setFont(GalaxTheme.FUENTE_CAPTION);
            monto.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            monto.setBorder(new EmptyBorder(0, 0, 0, 3));
            fila.add(nombre, BorderLayout.WEST);
            fila.add(monto, BorderLayout.EAST);
            lista.add(fila);
            JComponent barra = Componentes.barra(max == 0 ? 0 : p.monto.doubleValue() / max * 100, BURDEOS);
            barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 6));
            barra.setPreferredSize(new Dimension(10, 6));
            barra.setAlignmentX(Component.LEFT_ALIGNMENT);
            lista.add(barra);
            lista.add(Box.createRigidArea(new Dimension(0, 8)));
        }
        card.add(lista, BorderLayout.CENTER);
        return card;
    }

    // ── Avance de meta (del mes en curso) ─────────────────────────────────────
    private JComponent construirMeta(PanelMes mes) {
        JPanel card = new JPanel(new BorderLayout(0, 7));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        JLabel tit = new JLabel("Avance de la meta  ·  " + mes.metaPeriodoLabel);
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        top.add(tit, BorderLayout.WEST);

        if (mes.metaObjetivo == null) {
            JLabel sin = new JLabel("Sin meta global definida para el mes.");
            sin.setFont(GalaxTheme.FUENTE_CAPTION);
            sin.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            card.add(top, BorderLayout.NORTH);
            card.add(sin, BorderLayout.CENTER);
            return card;
        }

        double pct = mes.metaObjetivo.doubleValue() == 0 ? 0
            : mes.metaAlcanzado.doubleValue() / mes.metaObjetivo.doubleValue() * 100;
        JLabel rangoLbl = new JLabel(Fmt.solesMiles(mes.metaAlcanzado) + " de " + Fmt.solesMiles(mes.metaObjetivo));
        rangoLbl.setFont(GalaxTheme.FUENTE_CAPTION);
        rangoLbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        rangoLbl.setBorder(new EmptyBorder(0, 0, 0, 3));
        top.add(rangoLbl, BorderLayout.EAST);
        card.add(top, BorderLayout.NORTH);

        JComponent barra = Componentes.barra(pct, BURDEOS);
        barra.setPreferredSize(new Dimension(10, 10));
        card.add(barra, BorderLayout.CENTER);

        BigDecimal falta = mes.metaObjetivo.subtract(mes.metaAlcanzado);
        String nota = falta.signum() <= 0
            ? Math.round(pct) + "%  ·  meta cumplida"
            : Math.round(pct) + "%  ·  faltan " + Fmt.solesMiles(falta) + " para cerrar la meta";
        JLabel lblNota = new JLabel(nota);
        lblNota.setFont(GalaxTheme.FUENTE_CAPTION);
        lblNota.setForeground(GalaxTheme.EXITO);
        lblNota.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(lblNota, BorderLayout.SOUTH);
        return card;
    }

    // ── Helpers ─────────────────────────────────────────────────────────────
    private JPanel cardBlanca(String titulo) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(t, BorderLayout.NORTH);
        return card;
    }

    private JComponent itemLeyenda(String texto, Color color) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        p.setOpaque(false);
        JComponent cuadro = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(color);
                g.fillRoundRect(0, getHeight() / 2 - 4, 9, 9, 2, 2);
            }
        };
        cuadro.setPreferredSize(new Dimension(11, 14));
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setBorder(new EmptyBorder(0, 0, 0, 3));
        p.add(cuadro);
        p.add(l);
        return p;
    }

    private JComponent placeholder(String texto) {
        JLabel l = new JLabel(texto, SwingConstants.CENTER);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        return l;
    }

    private static String capital(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.charAt(0) + s.substring(1).toLowerCase();
    }
}

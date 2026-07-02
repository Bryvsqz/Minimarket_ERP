package galax.erp.vista;

import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.FilaReposicion;
import galax.erp.controlador.InventarioConsultaController.LoteAviso;
import galax.erp.controlador.InventarioConsultaController.ResumenInventario;
import galax.erp.controlador.InventarioConsultaController.SerieMovimientos;
import galax.erp.persistencia.dao.ProductoDAO.FilaValorizacion;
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
import java.util.ArrayList;
import java.util.List;

/**
 * ResumenInventarioPanel — pestaña "Resumen" del módulo Inventario (dashboard del
 * módulo, Plus). Espejo de galax_dashboard_modulo_inventario.html: KPIs (valor,
 * productos, bajo stock, por vencer), gráfico de entradas vs. salidas con selector de
 * rango global, valor por categoría (dona), próximos a vencer y sugerencia de reposición.
 *
 * Los KPIs y las listas son una foto del estado ACTUAL; solo el gráfico de entradas/
 * salidas reacciona al selector de rango (igual que el Resumen de Ventas).
 */
public class ResumenInventarioPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color PIZARRA = new Color(0x49, 0x50, 0x57);
    private static final Color DORADO  = new Color(0xC1, 0x9A, 0x3C);
    private static final Color GRIS    = new Color(0x6C, 0x75, 0x7D);
    private static final Color ROSA    = new Color(0xC9, 0x9A, 0x9A);
    private static final Color[] PALETA = {BURDEOS, PIZARRA, DORADO, GRIS, ROSA};

    private final String token;
    private final Runnable irACompras;
    private final ReposicionConfig reposConfig;
    private String rango = InventarioConsultaController.ANIO;
    private final JToggleButton[] botones = new JToggleButton[5];

    private JLabel lblChartTitulo;
    private JPanel chartContainer;
    /** Contenedor de la tarjeta de reposición: se rehace al volver a esta pestaña. */
    private final JPanel reposContainer = new JPanel(new BorderLayout());

    public ResumenInventarioPanel(String token, Runnable irACompras, ReposicionConfig reposConfig) {
        this.token = token;
        this.irACompras = irACompras;
        this.reposConfig = reposConfig;

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        ResumenInventario r = InventarioConsultaController.resumen(token);

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(6, 2, 6, 2));

        raiz.add(construirKpis(r));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCardGrafico());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirFilaMedia(r));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        reposContainer.setOpaque(false);
        reposContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        reposContainer.setMaximumSize(new Dimension(Integer.MAX_VALUE, 160));
        raiz.add(reposContainer);
        refrescarReposicion();

        JScrollPane sp = new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);

        actualizarRango();
    }

    // ── KPIs ─────────────────────────────────────────────────────────────────
    private JComponent construirKpis(ResumenInventario r) {
        JPanel fila = new JPanel(new GridLayout(1, 4, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        fila.add(Componentes.kpiPlano("Valor del inventario", Fmt.solesMiles(r.valorInventario)));
        fila.add(Componentes.kpiPlano("Productos activos", Fmt.entero(r.productosActivos)));
        fila.add(Componentes.kpiPlano("Bajo stock", String.valueOf(r.bajoStock)));
        fila.add(Componentes.kpiPlano("Por vencer ≤ 30 d", String.valueOf(r.porVencer30)));
        return fila;
    }

    /**
     * Tira de botones del rango: FULL WIDTH dentro del card del gráfico (espejo del
     * mockup, donde ocupa todo el ancho de la tarjeta en vez de un bloque angosto a
     * la derecha). Solo afecta este gráfico: los demás (valor por categoría, próximos
     * a vencer, reposición) reflejan el inventario ACTUAL, no un período.
     */
    private JComponent construirBotonesRango() {
        JPanel seg = new JPanel(new GridLayout(1, 5, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Día", "Semana", "Mes", "Año", "Histórico"};
        String[] vals = {InventarioConsultaController.DIA, InventarioConsultaController.SEMANA,
                         InventarioConsultaController.MES, InventarioConsultaController.ANIO,
                         InventarioConsultaController.HIST};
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

    /**
     * Card del gráfico "Entradas vs. salidas de stock", espejo exacto del mockup:
     * título → tira de rango (ancha, dentro del card) → leyenda → gráfico. Es el
     * ÚNICO elemento del Resumen que depende de un período; el resto es estado actual.
     */
    private JComponent construirCardGrafico() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 290));

        lblChartTitulo = new JLabel("Entradas vs. salidas de stock (unidades)");
        lblChartTitulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblChartTitulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblChartTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblChartTitulo.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(lblChartTitulo);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        JComponent botones = construirBotonesRango();
        card.add(botones);
        card.add(Box.createRigidArea(new Dimension(0, 8)));

        JComponent leyenda = leyendaEntradasSalidas();
        leyenda.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(leyenda);
        card.add(Box.createRigidArea(new Dimension(0, 4)));

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(GalaxTheme.FONDO_PANEL);
        chartContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartContainer.setPreferredSize(new Dimension(640, 175));
        card.add(chartContainer);
        return card;
    }

    private JComponent leyendaEntradasSalidas() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        p.setOpaque(false);
        p.setBorder(null);
        p.add(itemLeyenda("Entradas (compras)", BURDEOS));
        p.add(itemLeyenda("Salidas (ventas)", PIZARRA));
        return p;
    }

    /** Recarga solo el gráfico de entradas/salidas con el rango activo. */
    private void actualizarRango() {
        SerieMovimientos s = InventarioConsultaController.serieEntradasSalidas(token, rango);
        chartContainer.removeAll();
        chartContainer.add(graficoBarras(s), BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    private JComponent graficoBarras(SerieMovimientos s) {
        if (s.labels.isEmpty()) return placeholder("Sin movimientos de stock en el rango seleccionado.");
        CategoryChart chart = new CategoryChartBuilder().width(640).height(175).build();
        chart.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBorderVisible(false);
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setChartTitleVisible(false);
        chart.getStyler().setDefaultSeriesRenderStyle(CategorySeriesRenderStyle.Bar);
        chart.getStyler().setSeriesColors(new Color[]{BURDEOS, PIZARRA});
        chart.getStyler().setAvailableSpaceFill(0.62);
        chart.getStyler().setOverlapped(false);
        chart.getStyler().setPlotGridVerticalLinesVisible(false);
        chart.getStyler().setPlotGridLinesColor(GalaxTheme.BORDE_SUTIL);
        chart.getStyler().setAxisTickLabelsColor(GalaxTheme.TEXTO_SECUNDARIO);
        chart.addSeries("Entradas", s.labels, s.entradas);
        chart.addSeries("Salidas", s.labels, s.salidas);
        return new XChartPanel<>(chart);
    }

    // ── Fila media: dona valor por categoría + próximos a vencer ──────────────
    private JComponent construirFilaMedia(ResumenInventario r) {
        JPanel fila = new JPanel(new GridLayout(1, 2, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 210));
        fila.add(construirValorCategoria(r.valorPorCategoria));
        fila.add(construirProximosVencer(r.proximosVencer));
        return fila;
    }

    private JComponent construirValorCategoria(List<FilaValorizacion> cats) {
        JPanel card = cardBlanca("Valor por categoría");
        if (cats.isEmpty()) {
            card.add(placeholder("Sin inventario valorizado."), BorderLayout.CENTER);
            return card;
        }
        double total = 0;
        for (FilaValorizacion c : cats) total += c.valor.doubleValue();

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leyenda.setOpaque(false);
        int i = 0;
        for (FilaValorizacion c : cats) {
            if (i >= 5) break;
            int pct = total <= 0 ? 0 : (int) Math.round(c.valor.doubleValue() / total * 100);
            leyenda.add(itemLeyenda(c.categoria + " " + pct + "%", PALETA[i % PALETA.length]));
            i++;
        }

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(leyenda, BorderLayout.NORTH);
        contenido.add(total <= 0 ? placeholder("Sin valor a costo.") : donaCategorias(cats), BorderLayout.CENTER);
        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    private JComponent donaCategorias(List<FilaValorizacion> cats) {
        PieChart pie = new PieChartBuilder().width(230).height(150).build();
        pie.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setLegendVisible(false);
        pie.getStyler().setPlotBorderVisible(false);
        pie.getStyler().setDefaultSeriesRenderStyle(PieSeriesRenderStyle.Donut);
        pie.getStyler().setDonutThickness(0.42);
        pie.getStyler().setLabelsVisible(false);
        Color[] colores = new Color[Math.min(cats.size(), PALETA.length)];
        for (int i = 0; i < colores.length; i++) colores[i] = PALETA[i % PALETA.length];
        pie.getStyler().setSeriesColors(colores);
        int i = 0;
        for (FilaValorizacion c : cats) {
            if (i >= PALETA.length) break;     // las demás se agrupan visualmente fuera del top 5
            pie.addSeries(c.categoria, c.valor.doubleValue());
            i++;
        }
        return new XChartPanel<>(pie);
    }

    private JComponent construirProximosVencer(List<LoteAviso> avisos) {
        JPanel card = cardBlanca("Próximos a vencer");
        if (avisos.isEmpty()) {
            card.add(placeholder("Sin lotes próximos a vencer."), BorderLayout.CENTER);
            return card;
        }
        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        for (LoteAviso a : avisos) {
            JPanel fila = new JPanel(new BorderLayout());
            fila.setOpaque(false);
            fila.setBorder(new EmptyBorder(5, 0, 5, 0));
            fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

            JPanel izq = new JPanel();
            izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
            izq.setOpaque(false);
            JLabel nom = new JLabel(a.nombre);
            nom.setFont(GalaxTheme.FUENTE_BODY);
            nom.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            nom.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo
            JLabel det = new JLabel(a.numeroLote + " · " + a.stock + " u");
            det.setFont(GalaxTheme.FUENTE_CAPTION);
            det.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            det.setBorder(new EmptyBorder(0, 0, 0, 3));
            izq.add(nom);
            izq.add(det);

            JLabel badge = a.dias < 0
                ? Componentes.pill("Vencido", new Color(0x78, 0x19, 0x19), new Color(0xFC, 0xEB, 0xEB))
                : Componentes.pill("en " + a.dias + " d", new Color(0x85, 0x4F, 0x0B), new Color(0xFA, 0xEE, 0xDA));
            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 8));
            der.setOpaque(false);
            der.add(badge);

            fila.add(izq, BorderLayout.WEST);
            fila.add(der, BorderLayout.EAST);
            lista.add(fila);
        }
        JScrollPane sp = new JScrollPane(lista, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        card.add(sp, BorderLayout.CENTER);
        return card;
    }

    /**
     * Recalcula la sugerencia de reposición con la config COMPARTIDA (la misma que fija
     * la pestaña Reposición) y rehace la tarjeta. InventarioModuloView lo llama al volver
     * a la pestaña Resumen, para que dashboard y pestaña Reposición nunca discrepen.
     */
    public void refrescarReposicion() {
        List<FilaReposicion> all = InventarioConsultaController.sugerenciasReposicion(
            token, reposConfig.semanasConsumo, reposConfig.semanasCubrir);
        List<FilaReposicion> top = new ArrayList<>();
        for (FilaReposicion f : all) {
            if (f.sugerido > 0) top.add(f);
            if (top.size() >= 3) break;
        }
        reposContainer.removeAll();
        reposContainer.add(construirReposicion(top), BorderLayout.CENTER);
        reposContainer.revalidate();
        reposContainer.repaint();
    }

    // ── Sugerencia de reposición (top) ────────────────────────────────────────
    private JComponent construirReposicion(List<FilaReposicion> top) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));

        JLabel tit = new JLabel("Sugerencia de reposición  ·  consumo " + reposConfig.semanasConsumo
            + " sem · cubrir " + reposConfig.semanasCubrir + " sem");
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tit.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(tit, BorderLayout.NORTH);

        if (top.isEmpty()) {
            card.add(placeholder("Sin reposición urgente con este rango · ajústalo en la pestaña Reposición."),
                BorderLayout.CENTER);
            return card;
        }
        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        for (FilaReposicion f : top) {
            JPanel fila = new JPanel(new BorderLayout());
            fila.setOpaque(false);
            fila.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL));
            fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));

            JLabel izq = new JLabel(f.nombre + "   · stock " + f.stock + " / mín " + f.stockMinimo);
            izq.setFont(GalaxTheme.FUENTE_BODY);
            izq.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            izq.setBorder(new EmptyBorder(0, 0, 0, 3));

            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 3));
            der.setOpaque(false);
            JLabel sug = new JLabel("Sugerido: " + f.sugerido + " u");
            sug.setFont(GalaxTheme.FUENTE_CAPTION);
            sug.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            JButton btn = GalaxTheme.botonSecundario("Generar OC");
            btn.addActionListener(e -> { if (irACompras != null) irACompras.run(); });
            der.add(sug);
            der.add(btn);

            fila.add(izq, BorderLayout.WEST);
            fila.add(der, BorderLayout.EAST);
            lista.add(fila);
        }
        card.add(lista, BorderLayout.CENTER);
        return card;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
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
}

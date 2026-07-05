package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.dominio.Planilla;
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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ResumenRrhhPanel — pestaña "Resumen" del módulo RR. HH. (dashboard del módulo),
 * espejo de galax_dashboard_modulo_rrhh.html: KPIs (empleados activos, costo de
 * planilla, asistencia %, evaluaciones pendientes), gráfico "Costo de planilla"
 * con el selector de rango estándar de los dashboards (Día/Semana/Mes/Año/
 * Histórico; la planilla es mensual, así que los rangos definen la VENTANA de
 * meses mostrada), dona "Planilla por cargo", tarjeta "Asistencia del mes" y
 * tarjeta "Evaluaciones de desempeño" con acceso directo a la pestaña Evaluación.
 */
public class ResumenRrhhPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color PIZARRA = new Color(0x49, 0x50, 0x57);
    private static final Color DORADO  = new Color(0xC1, 0x9A, 0x3C);
    private static final Color GRIS    = new Color(0x6C, 0x75, 0x7D);
    private static final Color VERDE   = new Color(0x1F, 0x6B, 0x3B);
    private static final Color AMBAR   = new Color(0x85, 0x4F, 0x0B);

    private static final String RANGO_DIA = "DIA", RANGO_SEMANA = "SEMANA",
        RANGO_MES = "MES", RANGO_ANIO = "ANIO", RANGO_HIST = "HIST";

    private final String token;
    private String rango = RANGO_MES;
    private final JToggleButton[] botones = new JToggleButton[5];
    private JPanel chartContainer;
    private final Runnable irAEvaluacion;

    public ResumenRrhhPanel(String token, Runnable irAEvaluacion) {
        this.token = token;
        this.irAEvaluacion = irAEvaluacion;

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        String periodo = RrhhController.periodoActual();
        int empleadosActivos = RrhhController.contarEmpleadosActivos(token);
        BigDecimal costoPlanilla = RrhhController.costoUltimaPlanilla(token);
        int pctAsistencia = RrhhController.pctAsistenciaMes(token, periodo);
        int evalPendientes = RrhhController.contarEvaluacionesPendientes(token);
        List<Object[]> asistenciaEstado = RrhhController.resumenAsistenciaMes(token, periodo);
        List<Object[]> porCargo = RrhhController.planillaPorCargo(token);
        BigDecimal promedioEval = RrhhController.promedioEvaluaciones(token);

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(6, 2, 6, 2));

        raiz.add(construirKpis(empleadosActivos, costoPlanilla, pctAsistencia, evalPendientes));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCardGrafico());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        JPanel filaMedia = new JPanel(new GridLayout(1, 2, 11, 0));
        filaMedia.setOpaque(false);
        filaMedia.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaMedia.setMaximumSize(new Dimension(Integer.MAX_VALUE, 215));
        filaMedia.add(construirPlanillaPorCargo(porCargo));
        filaMedia.add(construirAsistenciaDelMes(asistenciaEstado, pctAsistencia));
        raiz.add(filaMedia);
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirEvaluaciones(promedioEval, evalPendientes));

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
    private JComponent construirKpis(int activos, BigDecimal costo, int pctAsist, int evalPend) {
        JPanel fila = new JPanel(new GridLayout(1, 4, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        fila.add(Componentes.kpiPlano("Empleados activos", String.valueOf(activos)));
        fila.add(Componentes.kpiPlano("Costo de planilla", Fmt.solesMiles(costo)));
        fila.add(Componentes.kpiPlano("Asistencia", pctAsist + "%", VERDE));
        fila.add(Componentes.kpiPlano("Evaluaciones pend.", String.valueOf(evalPend),
            evalPend > 0 ? AMBAR : GalaxTheme.TEXTO_PRINCIPAL));
        return fila;
    }

    // ── Card "Costo de planilla" con selector de rango ───────────────────────
    private JComponent construirCardGrafico() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 260));

        JLabel titulo = new JLabel("Costo de planilla");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(titulo);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        card.add(construirBotonesRango());
        card.add(Box.createRigidArea(new Dimension(0, 8)));

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(GalaxTheme.FONDO_PANEL);
        chartContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartContainer.setPreferredSize(new Dimension(640, 165));
        card.add(chartContainer);
        return card;
    }

    private JComponent construirBotonesRango() {
        JPanel seg = new JPanel(new GridLayout(1, 5, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Día", "Semana", "Mes", "Año", "Histórico"};
        String[] vals = {RANGO_DIA, RANGO_SEMANA, RANGO_MES, RANGO_ANIO, RANGO_HIST};
        for (int i = 0; i < vals.length; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_CAPTION);
            b.setBorder(new EmptyBorder(4, 0, 4, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(rango));
            b.addActionListener(e -> {
                rango = val;
                for (JToggleButton t : botones) estiloToggle(t, t.isSelected());
                actualizarRango();
            });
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
     * La serie de planillas es mensual (periodo yyyy-MM, ascendente), así que
     * cada rango define la ventana de meses: Día = el mes en curso, Semana =
     * últimos 3 meses, Mes = últimos 12, Año = el año calendario en curso e
     * Histórico = todo, agregado por año.
     */
    private void actualizarRango() {
        List<Planilla> serie = RrhhController.serieCostoPlanilla(token, 60);
        List<String> labels = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        if (RANGO_HIST.equals(rango)) {
            Map<String, Double> porAnio = new LinkedHashMap<>();
            for (Planilla p : serie) {
                String anio = p.getPeriodo().substring(0, 4);
                porAnio.merge(anio, p.getTotalNeto().doubleValue(), Double::sum);
            }
            labels.addAll(porAnio.keySet());
            valores.addAll(porAnio.values());
        } else {
            List<Planilla> ventana;
            if (RANGO_DIA.equals(rango)) {
                String actual = RrhhController.periodoActual();
                ventana = serie.stream().filter(p -> actual.equals(p.getPeriodo())).toList();
            } else if (RANGO_ANIO.equals(rango)) {
                String anio = RrhhController.periodoActual().substring(0, 4);
                ventana = serie.stream().filter(p -> p.getPeriodo().startsWith(anio)).toList();
            } else {
                int meses = RANGO_SEMANA.equals(rango) ? 3 : 12;
                ventana = serie.subList(Math.max(0, serie.size() - meses), serie.size());
            }
            for (Planilla p : ventana) {
                labels.add(p.getPeriodo());
                valores.add(p.getTotalNeto().doubleValue());
            }
        }
        chartContainer.removeAll();
        chartContainer.add(graficoBarras(labels, valores), BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    private JComponent graficoBarras(List<String> labels, List<Double> valores) {
        if (labels.isEmpty()) return placeholder("Sin planillas generadas en el rango seleccionado.");
        CategoryChart chart = new CategoryChartBuilder().width(640).height(165).build();
        chart.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBorderVisible(false);
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setChartTitleVisible(false);
        chart.getStyler().setDefaultSeriesRenderStyle(CategorySeriesRenderStyle.Bar);
        chart.getStyler().setSeriesColors(new Color[]{BURDEOS});
        chart.getStyler().setPlotGridVerticalLinesVisible(false);
        chart.getStyler().setPlotGridLinesColor(GalaxTheme.BORDE_SUTIL);
        chart.getStyler().setAxisTickLabelsColor(GalaxTheme.TEXTO_SECUNDARIO);
        chart.addSeries("Planilla", labels, valores);
        return new XChartPanel<>(chart);
    }

    // ── Dona "Planilla por cargo" ─────────────────────────────────────────────
    private JComponent construirPlanillaPorCargo(List<Object[]> porCargo) {
        JPanel card = cardBlanca("Planilla por cargo");
        if (porCargo.isEmpty()) {
            card.add(placeholder("Sin planilla generada este período."), BorderLayout.CENTER);
            return card;
        }
        double total = porCargo.stream().mapToDouble(c -> ((BigDecimal) c[1]).doubleValue()).sum();
        Color[] paleta = {BURDEOS, PIZARRA, DORADO, GRIS};

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leyenda.setOpaque(false);
        int i = 0;
        for (Object[] c : porCargo) {
            if (i >= paleta.length) break;
            int pct = total <= 0 ? 0 : (int) Math.round(((BigDecimal) c[1]).doubleValue() / total * 100);
            leyenda.add(itemLeyenda(c[0] + " " + pct + "%", paleta[i]));
            i++;
        }

        PieChart pie = new PieChartBuilder().width(230).height(130).build();
        pie.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setLegendVisible(false);
        pie.getStyler().setPlotBorderVisible(false);
        pie.getStyler().setDefaultSeriesRenderStyle(PieSeriesRenderStyle.Donut);
        pie.getStyler().setDonutThickness(0.42);
        pie.getStyler().setLabelsVisible(false);
        Color[] colores = new Color[Math.min(porCargo.size(), paleta.length)];
        for (int k = 0; k < colores.length; k++) colores[k] = paleta[k];
        pie.getStyler().setSeriesColors(colores);
        i = 0;
        for (Object[] c : porCargo) {
            if (i >= paleta.length) break;
            pie.addSeries((String) c[0], ((BigDecimal) c[1]).doubleValue());
            i++;
        }

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(leyenda, BorderLayout.NORTH);
        contenido.add(new XChartPanel<>(pie), BorderLayout.CENTER);
        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    // ── Tarjeta "Asistencia del mes" ──────────────────────────────────────────
    private JComponent construirAsistenciaDelMes(List<Object[]> porEstado, int pctAsistencia) {
        JPanel card = cardBlanca("Asistencia del mes");
        int tardanzas = 0, ausentes = 0;
        for (Object[] e : porEstado) {
            String estado = (String) e[0];
            int cnt = (Integer) e[1];
            if ("TARDANZA".equals(estado)) tardanzas = cnt;
            else if ("AUSENTE".equals(estado)) ausentes = cnt;
        }

        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setOpaque(false);

        JLabel lblCap = new JLabel("Presentismo");
        lblCap.setFont(GalaxTheme.FUENTE_CAPTION);
        lblCap.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblCap.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(lblCap);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 4)));

        JComponent barra = Componentes.barra(pctAsistencia,
            pctAsistencia >= 90 ? VERDE : (pctAsistencia >= 75 ? DORADO : BURDEOS));
        barra.setAlignmentX(Component.LEFT_ALIGNMENT);
        barra.setPreferredSize(new Dimension(10, 10));
        barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 10));
        cuerpo.add(barra);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        JPanel filaMini = new JPanel(new GridLayout(1, 2, 10, 0));
        filaMini.setOpaque(false);
        filaMini.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaMini.setMaximumSize(new Dimension(Integer.MAX_VALUE, 55));
        filaMini.add(miniDato("Tardanzas", String.valueOf(tardanzas), AMBAR));
        filaMini.add(miniDato("Ausencias", String.valueOf(ausentes), GalaxTheme.TEXTO_PRINCIPAL));
        cuerpo.add(filaMini);

        card.add(cuerpo, BorderLayout.CENTER);
        return card;
    }

    private JComponent miniDato(String titulo, String valor, Color colorValor) {
        JPanel p = new JPanel(new BorderLayout(0, 3));
        p.setBackground(GalaxTheme.FONDO_ALTERNO);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true), new EmptyBorder(8, 10, 8, 10)));
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JLabel v = new JLabel(valor);
        v.setFont(new Font("Segoe UI", Font.BOLD, 16));
        v.setForeground(colorValor);
        p.add(t, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    // ── Tarjeta "Evaluaciones de desempeño" ───────────────────────────────────
    private JComponent construirEvaluaciones(BigDecimal promedio, int pendientes) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true), new EmptyBorder(11, 14, 11, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90));

        JPanel cab = new JPanel(new BorderLayout());
        cab.setOpaque(false);
        JLabel tit = new JLabel("Evaluaciones de desempeño");
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        cab.add(tit, BorderLayout.WEST);
        JLabel prom = new JLabel("Promedio del equipo: " + promedio.setScale(1, java.math.RoundingMode.HALF_UP) + " / 5");
        prom.setFont(GalaxTheme.FUENTE_BODY);
        prom.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        cab.add(prom, BorderLayout.EAST);
        card.add(cab, BorderLayout.NORTH);

        JPanel filaPend = new JPanel(new BorderLayout());
        filaPend.setOpaque(false);
        filaPend.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL), new EmptyBorder(8, 0, 0, 0)));
        JLabel lblPend = new JLabel(pendientes > 0
            ? pendientes + " evaluación(es) pendiente(s) de aprobación del Gerente"
            : "Sin evaluaciones pendientes");
        lblPend.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPend.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        filaPend.add(lblPend, BorderLayout.WEST);
        if (pendientes > 0) {
            JButton btnRevisar = GalaxTheme.botonPrimario("Revisar");
            btnRevisar.addActionListener(e -> { if (irAEvaluacion != null) irAEvaluacion.run(); });
            filaPend.add(btnRevisar, BorderLayout.EAST);
        }
        card.add(filaPend, BorderLayout.CENTER);
        return card;
    }

    // ── Helpers ────────────────────────────────────────────────────────────────
    private JPanel cardBlanca(String titulo) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true), new EmptyBorder(12, 14, 12, 14)));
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

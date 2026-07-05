package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.EstadoResultados;
import galax.erp.controlador.FinanzasController.FlujoCaja;
import galax.erp.controlador.FinanzasController.IndicadoresFinancieros;
import galax.erp.controlador.FinanzasController.InformeIgv;
import galax.erp.controlador.FinanzasController.LineaPresupuesto;
import galax.erp.controlador.FinanzasController.SerieFlujo;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.PanelColumna;
import galax.util.GalaxTheme;
import galax.util.Iconos;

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
import java.math.RoundingMode;
import java.util.List;

/**
 * ResumenFinanzasPanel — pestaña "Resumen" del módulo Finanzas (dashboard del
 * módulo, Plus). Espejo de galax_dashboard_modulo_finanzas.html: KPIs del mes
 * (ingresos, % margen, gastos, resultado), gráfico de ingresos vs. egresos con
 * selector de rango global, composición del gasto (dona con CMV + categorías),
 * mini estado de resultados y avance del presupuesto del mes.
 *
 * Los KPIs y tarjetas reflejan el MES EN CURSO; solo el gráfico de ingresos vs.
 * egresos reacciona al selector de rango (igual que Ventas/Inventario/Compras).
 */
public class ResumenFinanzasPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color PIZARRA = new Color(0x49, 0x50, 0x57);
    private static final Color DORADO  = new Color(0xC1, 0x9A, 0x3C);
    private static final Color GRIS    = new Color(0x6C, 0x75, 0x7D);
    private static final Color ROSA    = new Color(0xC9, 0x9A, 0x9A);
    private static final Color VERDE   = new Color(0x1F, 0x6B, 0x3B);

    private final String token;
    private String rango = FinanzasController.ANIO;
    private final JToggleButton[] botones = new JToggleButton[5];
    private JPanel chartContainer;

    public ResumenFinanzasPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        String periodo = FinanzasController.periodoActual();
        EstadoResultados er = FinanzasController.obtenerEstadoResultados(token, periodo);
        List<Object[]> gastosCat = FinanzasController.sumasGastoPorCategoria(token, periodo);
        List<LineaPresupuesto> presupuesto = FinanzasController.obtenerPresupuesto(token, periodo);

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(6, 2, 6, 2));

        raiz.add(construirKpis(er));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCardGrafico());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirFilaMedia(er, gastosCat));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirBarraPresupuesto(presupuesto));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));
        raiz.add(construirPieCierre());

        JScrollPane sp = new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        add(sp, BorderLayout.CENTER);

        actualizarRango();
    }

    /** Pie del dashboard: el botón "Cierre mensual" (documento consolidado del
     *  período) va al final para no robar alto a los gráficos. */
    private JComponent construirPieCierre() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        JButton btnCierre = GalaxTheme.botonSecundario("Cierre mensual");
        btnCierre.setIcon(Iconos.gris("exportar", 13));
        btnCierre.setIconTextGap(6);
        btnCierre.addActionListener(e -> generarCierreMensual());
        p.add(btnCierre);
        return p;
    }

    /** Documento PDF/CSV consolidado del período: estado de resultados, margen por
     *  categoría, flujo de caja, presupuesto vs. ejecución, IGV e indicadores. */
    private void generarCierreMensual() {
        String periodo = FinanzasController.periodoActual();
        EstadoResultados er = FinanzasController.obtenerEstadoResultados(token, periodo);
        FlujoCaja fc = FinanzasController.obtenerFlujoCaja(token, periodo);
        List<LineaPresupuesto> presupuesto = FinanzasController.obtenerPresupuesto(token, periodo);
        InformeIgv igv = FinanzasController.informeIgv(token, periodo);
        IndicadoresFinancieros ind = FinanzasController.indicadoresFinancieros(token, periodo);

        Doc doc = new Doc("Cierre mensual").meta("Período", periodo);
        if (er != null) {
            doc.seccion("Estado de resultados")
               .par("Ventas netas", Fmt.soles(er.ventasNetas))
               .par("(−) Costo de mercadería vendida", Fmt.soles(er.costo))
               .par("Margen bruto", Fmt.soles(er.margenBruto) + " (" + er.pctMargen() + "%)")
               .par("(−) Gastos operativos", Fmt.soles(er.gastos))
               .par("Resultado del período", Fmt.soles(er.resultado));
            List<String[]> filasCat = new java.util.ArrayList<>();
            for (Object[] c : er.porCategoria) {
                BigDecimal vn = (BigDecimal) c[1], mb = (BigDecimal) c[3];
                String pct = vn.signum() == 0 ? "0.0" : mb.multiply(BigDecimal.valueOf(100))
                    .divide(vn, 1, RoundingMode.HALF_UP).toPlainString();
                filasCat.add(new String[]{(String) c[0], Fmt.dec(vn), Fmt.dec(mb), pct + "%"});
            }
            doc.seccion("Margen por categoría")
               .tabla(new String[]{"Categoría", "Ventas netas", "Margen", "%"}, filasCat);
        }
        if (fc != null) {
            doc.seccion("Flujo de caja")
               .par("Ingresos", Fmt.soles(fc.totalIngresos()))
               .par("Egresos", Fmt.soles(fc.totalEgresos()))
               .par("Saldo neto", Fmt.soles(fc.saldoNeto()));
        }
        if (!presupuesto.isEmpty()) {
            List<String[]> filasPres = new java.util.ArrayList<>();
            for (LineaPresupuesto l : presupuesto)
                filasPres.add(new String[]{l.categoria, Fmt.dec(l.presupuestado), Fmt.dec(l.ejecutado),
                    l.pctAvance() + "%", l.estado()});
            doc.seccion("Presupuesto vs. ejecución")
               .tabla(new String[]{"Categoría", "Presup.", "Ejecutado", "Avance", "Estado"}, filasPres);
        }
        if (igv != null) {
            BigDecimal saldo = igv.saldo();
            doc.seccion("Informe IGV")
               .par("Débito fiscal", Fmt.soles(igv.debitoFiscal))
               .par("Crédito fiscal", Fmt.soles(igv.creditoFiscal))
               .par(saldo.signum() >= 0 ? "IGV a pagar" : "Saldo a favor", Fmt.soles(saldo.abs()));
        }
        if (ind != null) {
            doc.seccion("Indicadores financieros")
               .par("Renta estimada", Fmt.soles(ind.rentaEstimada))
               .par("Utilidad neta", Fmt.soles(ind.utilidadNeta))
               .par("ROI", ind.roi() != null ? ind.roi().setScale(1, RoundingMode.HALF_UP) + "%" : "—")
               .par("ROE", ind.roe() != null ? ind.roe().setScale(1, RoundingMode.HALF_UP) + "%" : "—");
        }
        ExportadorErp.exportarDesde(this, "cierre_mensual_" + periodo, doc);
    }

    // ── KPIs del mes ──────────────────────────────────────────────────────────
    private JComponent construirKpis(EstadoResultados er) {
        JPanel fila = new JPanel(new GridLayout(1, 4, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        if (er == null) {
            fila.add(Componentes.kpiPlano("Ingresos del mes", "—"));
            fila.add(Componentes.kpiPlano("Margen bruto", "—"));
            fila.add(Componentes.kpiPlano("Gastos op.", "—"));
            fila.add(Componentes.kpiPlano("Resultado del mes", "—"));
            return fila;
        }
        BigDecimal res = er.resultado;
        String signo = res.signum() > 0 ? "+" : "";
        fila.add(Componentes.kpiPlano("Ingresos del mes", Fmt.solesMiles(er.ventasNetas)));
        fila.add(Componentes.kpiPlano("Margen bruto", er.pctMargen() + "%"));
        fila.add(Componentes.kpiPlano("Gastos op.", Fmt.solesMiles(er.gastos)));
        fila.add(Componentes.kpiPlano("Resultado del mes", signo + Fmt.solesMiles(res),
            res.signum() >= 0 ? VERDE : BURDEOS));
        return fila;
    }

    // ── Card del gráfico "Ingresos vs. egresos" ──────────────────────────────
    private JComponent construirCardGrafico() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));

        JLabel titulo = new JLabel("Ingresos vs. egresos (S/)");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        titulo.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(titulo);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        card.add(construirBotonesRango());
        card.add(Box.createRigidArea(new Dimension(0, 8)));

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 16, 0));
        leyenda.setOpaque(false);
        leyenda.setAlignmentX(Component.LEFT_ALIGNMENT);
        leyenda.add(itemLeyenda("Ingresos (ventas)", BURDEOS));
        leyenda.add(itemLeyenda("Egresos (pagos CxP + gastos)", PIZARRA));
        card.add(leyenda);
        card.add(Box.createRigidArea(new Dimension(0, 4)));

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(GalaxTheme.FONDO_PANEL);
        chartContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartContainer.setPreferredSize(new Dimension(640, 175));
        card.add(chartContainer);
        return card;
    }

    /** Tira de botones de rango, ANCHA dentro del card (espejo del mockup). */
    private JComponent construirBotonesRango() {
        JPanel seg = new JPanel(new GridLayout(1, 5, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Día", "Semana", "Mes", "Año", "Histórico"};
        String[] vals = {FinanzasController.DIA, FinanzasController.SEMANA,
                         FinanzasController.MES, FinanzasController.ANIO,
                         FinanzasController.HIST};
        for (int i = 0; i < 5; i++) {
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

    /** Recarga solo el gráfico de líneas con el rango activo. */
    private void actualizarRango() {
        SerieFlujo s = FinanzasController.serieIngresosEgresos(token, rango);
        chartContainer.removeAll();
        chartContainer.add(graficoLineas(s), BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    private JComponent graficoLineas(SerieFlujo s) {
        if (s.labels.isEmpty()) return placeholder("Sin movimientos en el rango seleccionado.");
        CategoryChart chart = new CategoryChartBuilder().width(640).height(175).build();
        chart.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBorderVisible(false);
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setChartTitleVisible(false);
        chart.getStyler().setDefaultSeriesRenderStyle(CategorySeriesRenderStyle.Line);
        chart.getStyler().setSeriesColors(new Color[]{BURDEOS, PIZARRA});
        chart.getStyler().setPlotGridVerticalLinesVisible(false);
        chart.getStyler().setPlotGridLinesColor(GalaxTheme.BORDE_SUTIL);
        chart.getStyler().setAxisTickLabelsColor(GalaxTheme.TEXTO_SECUNDARIO);
        chart.getStyler().setMarkerSize(4);
        chart.addSeries("Ingresos", s.labels, s.ingresos);
        chart.addSeries("Egresos", s.labels, s.egresos);
        return new XChartPanel<>(chart);
    }

    // ── Fila media: composición del gasto + mini estado de resultados ────────
    private JComponent construirFilaMedia(EstadoResultados er, List<Object[]> gastosCat) {
        JPanel fila = new JPanel(new GridLayout(1, 2, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 215));
        fila.add(construirComposicionGasto(er, gastosCat));
        fila.add(construirMiniEstado(er));
        return fila;
    }

    /**
     * Dona de la composición del gasto del mes: el costo de mercadería vendida (CMV)
     * como "Mercadería" + las categorías de gasto operativo (espejo del mockup).
     */
    private JComponent construirComposicionGasto(EstadoResultados er, List<Object[]> gastosCat) {
        JPanel card = cardBlanca("Composición del gasto");

        java.util.LinkedHashMap<String, Double> partes = new java.util.LinkedHashMap<>();
        if (er != null && er.costo.signum() > 0) partes.put("Mercadería", er.costo.doubleValue());
        for (Object[] fila : gastosCat) {
            BigDecimal monto = (BigDecimal) fila[1];
            if (monto.signum() > 0)
                partes.put(capitalizar((String) fila[0]), monto.doubleValue());
        }
        if (partes.isEmpty()) {
            card.add(placeholder("Sin costos ni gastos este mes."), BorderLayout.CENTER);
            return card;
        }

        double total = partes.values().stream().mapToDouble(Double::doubleValue).sum();
        Color[] paleta = {BURDEOS, PIZARRA, DORADO, GRIS, ROSA};

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leyenda.setOpaque(false);
        int i = 0;
        for (var e : partes.entrySet()) {
            if (i >= paleta.length) break;
            int pct = total <= 0 ? 0 : (int) Math.round(e.getValue() / total * 100);
            leyenda.add(itemLeyenda(e.getKey() + " " + pct + "%", paleta[i]));
            i++;
        }

        PieChart pie = new PieChartBuilder().width(230).height(150).build();
        pie.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setLegendVisible(false);
        pie.getStyler().setPlotBorderVisible(false);
        pie.getStyler().setDefaultSeriesRenderStyle(PieSeriesRenderStyle.Donut);
        pie.getStyler().setDonutThickness(0.42);
        pie.getStyler().setLabelsVisible(false);
        Color[] colores = new Color[Math.min(partes.size(), paleta.length)];
        for (int k = 0; k < colores.length; k++) colores[k] = paleta[k];
        pie.getStyler().setSeriesColors(colores);
        i = 0;
        for (var e : partes.entrySet()) {
            if (i >= paleta.length) break;
            pie.addSeries(e.getKey(), e.getValue());
            i++;
        }

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(leyenda, BorderLayout.NORTH);
        contenido.add(new XChartPanel<>(pie), BorderLayout.CENTER);
        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    /** Mini estado de resultados del mes (las 5 filas del mockup). */
    private JComponent construirMiniEstado(EstadoResultados er) {
        JPanel card = cardBlanca("Estado de resultados");
        if (er == null) {
            card.add(placeholder("Sin datos del período."), BorderLayout.CENTER);
            return card;
        }
        JPanel filas = new JPanel();
        filas.setLayout(new BoxLayout(filas, BoxLayout.Y_AXIS));
        filas.setOpaque(false);

        String signo = er.resultado.signum() > 0 ? "+" : "";
        filas.add(filaMini("Ventas netas", Fmt.soles(er.ventasNetas), false, null));
        filas.add(filaMini("(−) Costo de mercadería", Fmt.soles(er.costo), false, null));
        filas.add(filaMini("Margen bruto", Fmt.soles(er.margenBruto), true, null));
        filas.add(filaMini("(−) Gastos operativos", Fmt.soles(er.gastos), false, null));
        filas.add(filaMini("Resultado del mes", signo + Fmt.soles(er.resultado), true,
            er.resultado.signum() >= 0 ? VERDE : BURDEOS));
        card.add(filas, BorderLayout.CENTER);
        return card;
    }

    private JComponent filaMini(String etiqueta, String valor, boolean negrita, Color colorValor) {
        JPanel f = new JPanel(new BorderLayout());
        f.setOpaque(false);
        f.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(5, 0, 5, 0)));
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        JLabel l = new JLabel(etiqueta);
        l.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        l.setForeground(negrita ? GalaxTheme.TEXTO_PRINCIPAL : GalaxTheme.TEXTO_SECUNDARIO);
        l.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo
        JLabel v = new JLabel(valor);
        v.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        v.setForeground(colorValor != null ? colorValor
            : (negrita ? GalaxTheme.TEXTO_PRINCIPAL : GalaxTheme.TEXTO_SECUNDARIO));
        v.setBorder(new EmptyBorder(0, 0, 0, 3));
        f.add(l, BorderLayout.WEST);
        f.add(v, BorderLayout.EAST);
        return f;
    }

    // ── Barra de presupuesto del mes ──────────────────────────────────────────
    private JComponent construirBarraPresupuesto(List<LineaPresupuesto> lineas) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 105));

        BigDecimal pres = BigDecimal.ZERO, ejec = BigDecimal.ZERO;
        for (LineaPresupuesto l : lineas) {
            pres = pres.add(l.presupuestado);
            ejec = ejec.add(l.ejecutado);
        }

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.setOpaque(false);
        JLabel tit = new JLabel("Presupuesto de gasto · " + FinanzasController.periodoActual());
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tit.setBorder(new EmptyBorder(0, 0, 0, 3));
        cabecera.add(tit, BorderLayout.WEST);

        if (pres.signum() == 0) {
            card.add(cabecera, BorderLayout.NORTH);
            card.add(placeholder("Sin presupuesto definido para este mes (lo define el Gerente en la pestaña Presupuesto)."),
                BorderLayout.CENTER);
            return card;
        }

        JLabel resumen = new JLabel(Fmt.soles(ejec) + " de " + Fmt.soles(pres));
        resumen.setFont(GalaxTheme.FUENTE_CAPTION);
        resumen.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        resumen.setBorder(new EmptyBorder(0, 0, 0, 3));
        cabecera.add(resumen, BorderLayout.EAST);
        card.add(cabecera, BorderLayout.NORTH);

        int pct = ejec.multiply(new BigDecimal("100"))
            .divide(pres, 0, RoundingMode.HALF_UP).intValue();
        Color color = pct > 100 ? BURDEOS : (pct >= 90 ? DORADO : VERDE);

        JComponent barra = Componentes.barra(Math.min(pct, 100), color);
        barra.setPreferredSize(new Dimension(10, 10));
        card.add(barra, BorderLayout.CENTER);

        BigDecimal margen = pres.subtract(ejec);
        JLabel detalle = new JLabel(pct + "% ejecutado · "
            + (margen.signum() >= 0 ? "quedan " + Fmt.soles(margen) + " de margen"
                                    : "excedido en " + Fmt.soles(margen.abs())));
        detalle.setFont(GalaxTheme.FUENTE_CAPTION);
        detalle.setForeground(pct > 100 ? BURDEOS : (pct >= 90 ? new Color(0x85, 0x4F, 0x0B) : GalaxTheme.TEXTO_SECUNDARIO));
        detalle.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(detalle, BorderLayout.SOUTH);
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

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.charAt(0) + s.substring(1).toLowerCase();
    }
}

package galax.erp.vista;

import galax.erp.controlador.ComprasConsultaController;
import galax.erp.controlador.ComprasConsultaController.ResumenCompras;
import galax.erp.controlador.ComprasConsultaController.SerieCompras;
import galax.erp.persistencia.dao.ComprasDAO.CxpProxima;
import galax.erp.persistencia.dao.ComprasDAO.GastoProveedor;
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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ResumenComprasPanel — pestaña "Resumen" del módulo Compras (dashboard del módulo,
 * Plus). Espejo de galax_dashboard_modulo_compras.html: KPIs (compras del mes, OC
 * por aprobar, proveedores activos, saldo CxP), gráfico de compras con selector de
 * rango global, órdenes por estado (dona), gasto por proveedor (barras) y cuentas
 * por pagar próximas.
 *
 * Los KPIs y las listas son una foto del estado ACTUAL; solo el gráfico de compras
 * reacciona al selector de rango (igual que los Resúmenes de Ventas e Inventario).
 */
public class ResumenComprasPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color PIZARRA = new Color(0x49, 0x50, 0x57);
    private static final Color DORADO  = new Color(0xC1, 0x82, 0x23);
    private static final Color GRIS    = new Color(0xB0, 0xB7, 0xBD);
    private static final Color VERDE   = new Color(0x1F, 0x6B, 0x3B);

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private String rango = ComprasConsultaController.ANIO;
    private final JToggleButton[] botones = new JToggleButton[5];
    private JPanel chartContainer;

    public ResumenComprasPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        ResumenCompras r = ComprasConsultaController.resumen(token);

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(6, 2, 6, 2));

        raiz.add(construirKpis(r));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCardGrafico());
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirFilaMedia(r));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));

        raiz.add(construirCxpProximas(r.cxpProximas));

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
    private JComponent construirKpis(ResumenCompras r) {
        JPanel fila = new JPanel(new GridLayout(1, 4, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        // Criterio devengado: compromete la OC al emitirla (aprobada/enviada/recibida),
        // no al pagarla — el pago de las compras a crédito es flujo de caja (Finanzas).
        JPanel kpiCompras = Componentes.kpiPlano("Compras del mes", Fmt.solesMiles(r.comprasMes));
        kpiCompras.setToolTipText("<html>Total comprometido en órdenes del mes (excluye borradores,<br>"
            + "rechazadas y anuladas). El pago de las compras a crédito se sigue<br>"
            + "en Cuentas por pagar y en el flujo de caja de Finanzas.</html>");
        fila.add(kpiCompras);
        fila.add(Componentes.kpiPlano("OC por aprobar", String.valueOf(r.ocPorAprobar),
            r.ocPorAprobar > 0 ? BURDEOS : GalaxTheme.TEXTO_PRINCIPAL));
        fila.add(Componentes.kpiPlano("Proveedores activos", String.valueOf(r.proveedoresActivos)));
        fila.add(Componentes.kpiPlano("Cuentas por pagar", Fmt.solesMiles(r.saldoCxP)));
        return fila;
    }

    // ── Card del gráfico "Compras del período" ────────────────────────────────
    private JComponent construirCardGrafico() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 280));

        JLabel titulo = new JLabel("Compras del período (S/)");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        titulo.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(titulo);
        card.add(Box.createRigidArea(new Dimension(0, 9)));

        card.add(construirBotonesRango());
        card.add(Box.createRigidArea(new Dimension(0, 8)));

        chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBackground(GalaxTheme.FONDO_PANEL);
        chartContainer.setAlignmentX(Component.LEFT_ALIGNMENT);
        chartContainer.setPreferredSize(new Dimension(640, 180));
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
        String[] vals = {ComprasConsultaController.DIA, ComprasConsultaController.SEMANA,
                         ComprasConsultaController.MES, ComprasConsultaController.ANIO,
                         ComprasConsultaController.HIST};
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

    /** Recarga solo el gráfico de compras con el rango activo. */
    private void actualizarRango() {
        SerieCompras s = ComprasConsultaController.serieCompras(token, rango);
        chartContainer.removeAll();
        chartContainer.add(graficoBarras(s), BorderLayout.CENTER);
        chartContainer.revalidate();
        chartContainer.repaint();
    }

    private JComponent graficoBarras(SerieCompras s) {
        if (s.labels.isEmpty()) return placeholder("Sin compras en el rango seleccionado.");
        CategoryChart chart = new CategoryChartBuilder().width(640).height(180).build();
        chart.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        chart.getStyler().setPlotBorderVisible(false);
        chart.getStyler().setLegendVisible(false);
        chart.getStyler().setChartTitleVisible(false);
        chart.getStyler().setDefaultSeriesRenderStyle(CategorySeriesRenderStyle.Bar);
        chart.getStyler().setSeriesColors(new Color[]{BURDEOS});
        chart.getStyler().setAvailableSpaceFill(0.62);
        chart.getStyler().setPlotGridVerticalLinesVisible(false);
        chart.getStyler().setPlotGridLinesColor(GalaxTheme.BORDE_SUTIL);
        chart.getStyler().setAxisTickLabelsColor(GalaxTheme.TEXTO_SECUNDARIO);
        chart.addSeries("Compras", s.labels, s.valores);
        return new XChartPanel<>(chart);
    }

    // ── Fila media: dona de estados + gasto por proveedor ─────────────────────
    private JComponent construirFilaMedia(ResumenCompras r) {
        JPanel fila = new JPanel(new GridLayout(1, 2, 11, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 215));
        fila.add(construirOrdenesPorEstado(r.ordenesPorEstado));
        fila.add(construirGastoProveedor(r.gastoPorProveedor));
        return fila;
    }

    /**
     * Dona de órdenes por estado. Agrupa el ciclo de vida en los 4 tramos del mockup:
     * Borrador · Por aprobar · Aprobada/Enviada · Recibida. Rechazadas y anuladas no
     * forman parte del pipeline y quedan fuera.
     */
    private JComponent construirOrdenesPorEstado(Map<String, Integer> porEstado) {
        JPanel card = cardBlanca("Órdenes por estado");

        int borrador  = porEstado.getOrDefault("BORRADOR", 0);
        int porAprob  = porEstado.getOrDefault("PENDIENTE_APROBACION", 0);
        int enCurso   = porEstado.getOrDefault("APROBADA", 0) + porEstado.getOrDefault("ENVIADA", 0);
        int recibida  = porEstado.getOrDefault("RECIBIDA_PARCIAL", 0) + porEstado.getOrDefault("RECIBIDA_TOTAL", 0);
        int total = borrador + porAprob + enCurso + recibida;
        if (total == 0) {
            card.add(placeholder("Sin órdenes de compra registradas."), BorderLayout.CENTER);
            return card;
        }

        Map<String, Object[]> tramos = new LinkedHashMap<>(); // etiqueta → {cantidad, color}
        tramos.put("Borrador",         new Object[]{borrador, GRIS});
        tramos.put("Por aprobar",      new Object[]{porAprob, DORADO});
        tramos.put("Aprobada/Enviada", new Object[]{enCurso, PIZARRA});
        tramos.put("Recibida",         new Object[]{recibida, VERDE});

        JPanel leyenda = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        leyenda.setOpaque(false);
        for (Map.Entry<String, Object[]> e : tramos.entrySet()) {
            int n = (Integer) e.getValue()[0];
            if (n > 0) leyenda.add(itemLeyenda(e.getKey() + " " + n, (Color) e.getValue()[1]));
        }

        PieChart pie = new PieChartBuilder().width(230).height(150).build();
        pie.getStyler().setChartBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setPlotBackgroundColor(GalaxTheme.FONDO_PANEL);
        pie.getStyler().setLegendVisible(false);
        pie.getStyler().setPlotBorderVisible(false);
        pie.getStyler().setDefaultSeriesRenderStyle(PieSeriesRenderStyle.Donut);
        pie.getStyler().setDonutThickness(0.42);
        pie.getStyler().setLabelsVisible(false);
        java.util.List<Color> colores = new java.util.ArrayList<>();
        for (Map.Entry<String, Object[]> e : tramos.entrySet()) {
            int n = (Integer) e.getValue()[0];
            if (n > 0) {
                pie.addSeries(e.getKey(), n);
                colores.add((Color) e.getValue()[1]);
            }
        }
        pie.getStyler().setSeriesColors(colores.toArray(new Color[0]));

        JPanel contenido = new JPanel(new BorderLayout());
        contenido.setOpaque(false);
        contenido.add(leyenda, BorderLayout.NORTH);
        contenido.add(new XChartPanel<>(pie), BorderLayout.CENTER);
        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    /** Ranking de gasto por proveedor: barras horizontales relativas al mayor. */
    private JComponent construirGastoProveedor(List<GastoProveedor> gastos) {
        JPanel card = cardBlanca("Gasto por proveedor");
        if (gastos.isEmpty()) {
            card.add(placeholder("Sin compras comprometidas todavía."), BorderLayout.CENTER);
            return card;
        }
        double max = gastos.get(0).monto.doubleValue();

        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        for (GastoProveedor g : gastos) {
            JPanel encabezado = new JPanel(new BorderLayout());
            encabezado.setOpaque(false);
            encabezado.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
            JLabel nom = new JLabel(g.razonSocial);
            nom.setFont(GalaxTheme.FUENTE_BODY);
            nom.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            nom.setBorder(new EmptyBorder(0, 0, 0, 3));
            JLabel monto = new JLabel(Fmt.solesMiles(g.monto));
            monto.setFont(GalaxTheme.FUENTE_CAPTION);
            monto.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            monto.setBorder(new EmptyBorder(0, 0, 0, 3));
            encabezado.add(nom, BorderLayout.WEST);
            encabezado.add(monto, BorderLayout.EAST);
            lista.add(encabezado);
            lista.add(Box.createRigidArea(new Dimension(0, 3)));

            double pct = max <= 0 ? 0 : g.monto.doubleValue() / max * 100;
            JComponent barra = Componentes.barra(pct, BURDEOS);
            barra.setAlignmentX(Component.LEFT_ALIGNMENT);
            barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 9));
            lista.add(barra);
            lista.add(Box.createRigidArea(new Dimension(0, 9)));
        }
        card.add(lista, BorderLayout.CENTER);
        return card;
    }

    // ── Cuentas por pagar próximas ────────────────────────────────────────────
    private JComponent construirCxpProximas(List<CxpProxima> cxps) {
        JPanel card = cardBlanca("Cuentas por pagar próximas");
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
        if (cxps.isEmpty()) {
            card.add(placeholder("Sin cuentas por pagar pendientes."), BorderLayout.CENTER);
            return card;
        }
        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        LocalDate hoy = LocalDate.now();
        for (CxpProxima c : cxps) {
            JPanel fila = new JPanel(new BorderLayout());
            fila.setOpaque(false);
            fila.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL));
            fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));

            JLabel nom = new JLabel(c.proveedor);
            nom.setFont(GalaxTheme.FUENTE_BODY);
            nom.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            nom.setBorder(new EmptyBorder(0, 0, 0, 3));

            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 5));
            der.setOpaque(false);
            boolean vencida = c.vencimiento.isBefore(hoy);
            JLabel vence = new JLabel((vencida ? "venció " : "vence ") + c.vencimiento.format(FMT));
            vence.setFont(GalaxTheme.FUENTE_CAPTION);
            vence.setForeground(vencida ? BURDEOS : GalaxTheme.TEXTO_SECUNDARIO);
            JLabel saldo = new JLabel(Fmt.soles(c.saldo));
            saldo.setFont(GalaxTheme.FUENTE_BODY);
            saldo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            saldo.setBorder(new EmptyBorder(0, 0, 0, 3));
            der.add(vence);
            der.add(saldo);

            fila.add(nom, BorderLayout.WEST);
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

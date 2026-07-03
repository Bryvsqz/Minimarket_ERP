package galax.erp.vista;

import galax.erp.controlador.ComprasConsultaController;
import galax.erp.controlador.ComprasConsultaController.ResumenCompras;
import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.EstadoResultados;
import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.ResumenInventario;
import galax.erp.controlador.RrhhController;
import galax.erp.controlador.VentasConsultaController;
import galax.erp.controlador.VentasConsultaController.PanelMes;
import galax.erp.controlador.VentasConsultaController.SerieKpis;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;

import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.CategorySeries.CategorySeriesRenderStyle;
import org.knowm.xchart.XChartPanel;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * DashboardGeneralPanel — Nivel 1 de la navegación RBAC: el dashboard general,
 * espejo de galax_dashboard_administrador.html y galax_dashboard_gerente_torre_control.html.
 *
 * Adapta su contenido al rol (mismo marco, distinta lectura):
 *   - ADMINISTRADOR → vista "operativa": KPIs del día + "Requiere tu atención"
 *     (reales) + accesos rápidos.
 *   - GERENTE       → "torre de control": KPIs del mes + "La ruta del negocio"
 *     (reales, clicables) + tendencia de ventas (XChart).
 *
 * Un clic en cualquier tarjeta/paso de módulo navega al dashboard (pestaña
 * Resumen) de ese módulo, vía el {@code navegador} que entrega MainShell.
 */
public class DashboardGeneralPanel extends JPanel {

    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;

    public DashboardGeneralPanel(String token, Usuario usuario, BiConsumer<String, Integer> navegador) {
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        boolean gerente = usuario.esGerente();
        String nombreCap = capitalizar(usuario.getUsuario());

        JPanel raiz = new JPanel();
        raiz.setLayout(new BoxLayout(raiz, BoxLayout.Y_AXIS));
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(28, 32, 28, 32));

        String subtitulo = gerente
            ? "Torre de control · visión del negocio del mes"
            : "Resumen operativo del día";
        JPanel enc = Componentes.encabezadoSeccion("Hola, " + nombreCap, subtitulo);
        enc.setAlignmentX(Component.LEFT_ALIGNMENT);
        raiz.add(enc);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        if (gerente) {
            construirGerente(raiz, token, navegador);
        } else {
            construirAdmin(raiz, token, navegador);
        }

        add(new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER) {{
                setBorder(null);
                getVerticalScrollBar().setUnitIncrement(16);
            }}, BorderLayout.CENTER);
    }

    // ==================================================================
    //   ADMINISTRADOR — operativo del día
    // ==================================================================

    private void construirAdmin(JPanel raiz, String token, BiConsumer<String, Integer> nav) {
        SerieKpis hoy = VentasConsultaController.dashboardRango(token, VentasConsultaController.DIA);
        ResumenInventario inv = InventarioConsultaController.resumen(token);
        ResumenCompras compras = ComprasConsultaController.resumen(token);

        JPanel kpis = Componentes.filaKpis(
            Componentes.kpiCard("Ventas de hoy", Fmt.solesMiles(hoy.totalVentas), "Total cobrado en el día", Tono.NEUTRO),
            Componentes.kpiCard("Tickets hoy", String.valueOf(hoy.numVentas), "Comprobantes emitidos", Tono.NEUTRO),
            Componentes.kpiCard("Stock bajo", String.valueOf(inv.bajoStock), "Productos bajo el mínimo", Tono.ADVERTENCIA),
            Componentes.kpiCard("Lotes ≤ 30 días", String.valueOf(inv.porVencer30), "Por vencer pronto", Tono.ADVERTENCIA)
        );
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        raiz.add(kpis);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        raiz.add(requiereAtencion(inv, compras, nav));
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));
        raiz.add(accesosRapidos(nav));
    }

    /** Lista real de pendientes; cada fila navega al módulo/pestaña que la resuelve. */
    private JPanel requiereAtencion(ResumenInventario inv, ResumenCompras compras, BiConsumer<String, Integer> nav) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(14, 18, 6, 18)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t = new JLabel("Requiere tu atención");
        t.setFont(GalaxTheme.FUENTE_SUBTITULO);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(t, BorderLayout.NORTH);

        int rechazadas = compras.ordenesPorEstado.getOrDefault(OrdenCompra.RECHAZADA, 0);
        int borrador    = compras.ordenesPorEstado.getOrDefault(OrdenCompra.BORRADOR, 0);

        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        if (inv.bajoStock > 0)
            lista.add(itemAtencion(inv.bajoStock + " producto(s) bajo stock mínimo", "Ver",
                () -> nav.accept("inventario", 5)));   // Reposición
        if (inv.porVencer30 > 0)
            lista.add(itemAtencion(inv.porVencer30 + " lote(s) por vencer (≤ 30 días)", "Ver",
                () -> nav.accept("inventario", 2)));   // Lotes / FEFO
        if (rechazadas > 0)
            lista.add(itemAtencion(rechazadas + " orden(es) de compra rechazada(s)", "Corregir",
                () -> nav.accept("compras", 2)));      // Órdenes de compra
        if (borrador > 0)
            lista.add(itemAtencion(borrador + " orden(es) de compra en borrador", "Ver",
                () -> nav.accept("compras", 2)));
        if (inv.bajoStock == 0 && inv.porVencer30 == 0 && rechazadas == 0 && borrador == 0) {
            JLabel sinPendientes = new JLabel("Sin pendientes por ahora.");
            sinPendientes.setFont(GalaxTheme.FUENTE_BODY);
            sinPendientes.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            sinPendientes.setBorder(new EmptyBorder(10, 2, 14, 2));
            lista.add(sinPendientes);
        }
        card.add(lista, BorderLayout.CENTER);
        return card;
    }

    private JPanel itemAtencion(String titulo, String accion, Runnable onClick) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(10, 2, 10, 2)));

        JLabel l = new JLabel("•  " + titulo);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JLabel a = new JLabel(accion);
        a.setFont(GalaxTheme.FUENTE_CAPTION);
        a.setForeground(GalaxTheme.ACCION_PRIMARIA);
        a.setCursor(new Cursor(Cursor.HAND_CURSOR));
        a.setBorder(new EmptyBorder(0, 0, 0, 3));
        a.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });

        fila.add(l, BorderLayout.WEST);
        fila.add(a, BorderLayout.EAST);
        return fila;
    }

    private JPanel accesosRapidos(BiConsumer<String, Integer> nav) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setOpaque(false);
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t = new JLabel("Accesos rápidos");
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        card.add(t, BorderLayout.NORTH);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        botones.setOpaque(false);
        botones.add(accesoBtn("Registrar ingreso", () -> nav.accept("inventario", 2)));
        botones.add(accesoBtn("Nueva orden", () -> nav.accept("compras", 2)));
        botones.add(accesoBtn("Nuevo producto", () -> nav.accept("inventario", 1)));
        botones.add(accesoBtn("Nuevo empleado", () -> nav.accept("rrhh", 1)));
        card.add(botones, BorderLayout.CENTER);
        return card;
    }

    private JButton accesoBtn(String texto, Runnable onClick) {
        JButton b = GalaxTheme.botonGhost(texto);
        b.addActionListener(e -> onClick.run());
        return b;
    }

    // ==================================================================
    //   GERENTE — torre de control
    // ==================================================================

    private void construirGerente(JPanel raiz, String token, BiConsumer<String, Integer> nav) {
        String periodo = FinanzasController.periodoActual();
        SerieKpis mesVentas = VentasConsultaController.dashboardRango(token, VentasConsultaController.ANIO);
        PanelMes panelMes = VentasConsultaController.dashboardMes(token);
        SerieKpis mesActual = VentasConsultaController.dashboardRango(token, VentasConsultaController.MES);
        EstadoResultados er = FinanzasController.obtenerEstadoResultados(token, periodo);
        ResumenCompras compras = ComprasConsultaController.resumen(token);
        BigDecimal montoPorAprobar = ComprasConsultaController.montoOcPorAprobar(token);
        BigDecimal[] caja = FinanzasController.cajaDelDia(token);
        BigDecimal cajaTotal = caja[0].add(caja[1]);
        ResumenInventario inv = InventarioConsultaController.resumen(token);
        int evalPendientes = RrhhController.contarEvaluacionesPendientes(token);

        Integer pctMeta = null;
        if (panelMes.metaObjetivo != null && panelMes.metaObjetivo.signum() > 0)
            pctMeta = panelMes.metaAlcanzado.multiply(BigDecimal.valueOf(100))
                .divide(panelMes.metaObjetivo, 0, RoundingMode.HALF_UP).intValue();

        JPanel kpis = Componentes.filaKpis(
            Componentes.kpiCard("Ventas del mes", Fmt.solesMiles(mesActual.totalVentas),
                pctMeta != null ? pctMeta + "% de la meta" : "Sin meta definida", Tono.NEUTRO),
            Componentes.kpiCard("Margen bruto", er != null ? er.pctMargen() + "%" : "—",
                er != null ? Fmt.solesMiles(er.margenBruto) : "Resultado del mes", Tono.EXITO),
            Componentes.kpiCard("Por aprobar", String.valueOf(compras.ocPorAprobar),
                Fmt.solesMiles(montoPorAprobar), Tono.ADVERTENCIA),
            Componentes.kpiCard("Caja del día", Fmt.solesMiles(cajaTotal), "efectivo + digital", Tono.NEUTRO)
        );
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        raiz.add(kpis);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        raiz.add(rutaDelNegocio(compras, inv, pctMeta, er, evalPendientes, nav));
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));
        raiz.add(construirTendencia(mesVentas));
    }

    /** "La ruta del negocio": 5 tarjetas con KPI real; cada una navega al dashboard del módulo. */
    private JPanel rutaDelNegocio(ResumenCompras compras, ResumenInventario inv, Integer pctMeta,
                                  EstadoResultados er, int evalPendientes, BiConsumer<String, Integer> nav) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 20, 18, 20)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t = new JLabel("La ruta del negocio");
        t.setFont(GalaxTheme.FUENTE_SUBTITULO);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(t, BorderLayout.NORTH);

        int alertasInv = inv.bajoStock + inv.porVencer30;
        JPanel pasos = new JPanel(new GridLayout(1, 5, 12, 0));
        pasos.setOpaque(false);
        pasos.add(pasoRuta("Compras", String.valueOf(compras.ocPorAprobar), "por aprobar",
            () -> nav.accept("compras", 0)));
        pasos.add(pasoRuta("Inventario", String.valueOf(alertasInv), "alertas",
            () -> nav.accept("inventario", 0)));
        pasos.add(pasoRuta("Ventas", pctMeta != null ? pctMeta + "%" : "—", "de meta",
            () -> nav.accept("ventas", 0)));
        pasos.add(pasoRuta("Finanzas", er != null ? er.pctMargen() + "%" : "—", "margen",
            () -> nav.accept("finanzas", 0)));
        pasos.add(pasoRuta("RR. HH.", String.valueOf(evalPendientes),
            evalPendientes == 1 ? "evaluación" : "evaluaciones", () -> nav.accept("rrhh", 0)));
        card.add(pasos, BorderLayout.CENTER);
        return card;
    }

    private JPanel pasoRuta(String titulo, String valor, String detalle, Runnable onClick) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true),
            new EmptyBorder(12, 12, 12, 12)));
        p.setCursor(new Cursor(Cursor.HAND_CURSOR));
        p.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });

        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        t.setForeground(GalaxTheme.ACCION_PRIMARIA);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel v = new JLabel(valor);
        v.setFont(new Font("Segoe UI", Font.PLAIN, 17));
        v.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        v.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel d = new JLabel(detalle);
        d.setFont(GalaxTheme.FUENTE_CAPTION);
        d.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        d.setAlignmentX(Component.LEFT_ALIGNMENT);

        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0, 5)));
        p.add(v);
        p.add(Box.createRigidArea(new Dimension(0, 3)));
        p.add(d);
        return p;
    }

    /** Gráfico "Ventas · últimos 6 meses" (últimos 6 buckets del año en curso). */
    private JComponent construirTendencia(SerieKpis serieAnio) {
        JPanel card = new JPanel(new BorderLayout(0, 8));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 240));

        JLabel titulo = new JLabel("Ventas · últimos 6 meses");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(titulo, BorderLayout.NORTH);

        int mesActual = LocalDate.now().getMonthValue() - 1; // 0-based
        int desde = Math.max(0, mesActual - 5);
        List<String> labels = new ArrayList<>();
        List<Double> valores = new ArrayList<>();
        for (int i = desde; i <= mesActual && i < serieAnio.labels.size(); i++) {
            labels.add(serieAnio.labels.get(i));
            valores.add(serieAnio.valores.get(i));
        }

        JComponent grafico;
        if (labels.isEmpty()) {
            JLabel l = new JLabel("Sin ventas registradas.", SwingConstants.CENTER);
            l.setFont(GalaxTheme.FUENTE_BODY);
            l.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            grafico = l;
        } else {
            CategoryChart chart = new CategoryChartBuilder().width(640).height(175).build();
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
            chart.addSeries("Ventas", labels, valores);
            grafico = new XChartPanel<>(chart);
        }
        card.add(grafico, BorderLayout.CENTER);
        return card;
    }

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return "Usuario";
        return Character.toUpperCase(s.charAt(0)) + (s.length() > 1 ? s.substring(1) : "");
    }
}

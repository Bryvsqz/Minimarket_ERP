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
import galax.util.Iconos;

import org.knowm.xchart.CategoryChart;
import org.knowm.xchart.CategoryChartBuilder;
import org.knowm.xchart.CategorySeries.CategorySeriesRenderStyle;
import org.knowm.xchart.XChartPanel;
import org.kordamp.ikonli.swing.FontIcon;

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
            lista.add(itemAtencion(Iconos.icono("alerta", 14, GalaxTheme.ADVERTENCIA),
                inv.bajoStock + " producto(s) bajo stock mínimo", "Ver",
                () -> nav.accept("inventario", 5)));   // Reposición
        if (inv.porVencer30 > 0)
            lista.add(itemAtencion(Iconos.icono("clock", 14, GalaxTheme.ADVERTENCIA),
                inv.porVencer30 + " lote(s) por vencer (≤ 30 días)", "Ver",
                () -> nav.accept("inventario", 2)));   // Lotes / FEFO
        if (rechazadas > 0)
            lista.add(itemAtencion(Iconos.icono("rechazado", 14, GalaxTheme.ACCION_CRITICA),
                rechazadas + " orden(es) de compra rechazada(s)", "Corregir",
                () -> nav.accept("compras", 2)));      // Órdenes de compra
        if (borrador > 0)
            lista.add(itemAtencion(Iconos.icono("borrador", 14, GalaxTheme.TEXTO_SECUNDARIO),
                borrador + " orden(es) de compra en borrador", "Ver",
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

    private JPanel itemAtencion(Icon icono, String titulo, String accion, Runnable onClick) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(10, 2, 10, 2)));

        JLabel l = new JLabel(titulo, icono, SwingConstants.LEFT);
        l.setIconTextGap(8);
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
        botones.add(accesoBtn("Nueva orden", "plus", () -> nav.accept("compras", 2)));
        botones.add(accesoBtn("Nuevo producto", "box", () -> nav.accept("inventario", 1)));
        botones.add(accesoBtn("Nuevo empleado", "empleado", () -> nav.accept("rrhh", 1)));
        card.add(botones, BorderLayout.CENTER);
        return card;
    }

    /** Botón visible (blanco + borde), como el mockup: antes era un botonGhost (link
     *  sin fondo ni borde) que se leía como "palabras flotantes". */
    private JButton accesoBtn(String texto, String icono, Runnable onClick) {
        JButton b = GalaxTheme.botonSecundario(texto);
        b.setIcon(Iconos.gris(icono, 13));
        b.setIconTextGap(6);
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

    /** Gris claro de las flechitas entre cards (--color-border-primary del mockup). */
    private static final Color CHEVRON_GRIS = new Color(0xCE, 0xD4, 0xDA);

    /**
     * "La ruta del negocio": caption + 5 tarjetas (con el mismo ícono que su entrada
     * del sidebar) separadas por una flecha, espejo de galax_dashboard_gerente_torre_control.html.
     * Sin card contenedora (a diferencia de "Requiere tu atención"): el caption flota
     * igual que "Accesos rápidos" en el dashboard del administrador.
     */
    private JPanel rutaDelNegocio(ResumenCompras compras, ResumenInventario inv, Integer pctMeta,
                                  EstadoResultados er, int evalPendientes, BiConsumer<String, Integer> nav) {
        JPanel raiz = new JPanel(new BorderLayout(0, 7));
        raiz.setOpaque(false);
        raiz.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t = new JLabel("La ruta del negocio");
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        raiz.add(t, BorderLayout.NORTH);

        int alertasInv = inv.bajoStock + inv.porVencer30;
        JPanel[] pasos = {
            pasoRuta("truck", "Compras", String.valueOf(compras.ocPorAprobar), "por aprobar",
                GalaxTheme.ADVERTENCIA, () -> nav.accept("compras", 0)),
            pasoRuta("box", "Inventario", String.valueOf(alertasInv), "alertas",
                GalaxTheme.ADVERTENCIA, () -> nav.accept("inventario", 0)),
            pasoRuta("cart", "Ventas", pctMeta != null ? pctMeta + "%" : "—", "de meta",
                GalaxTheme.EXITO, () -> nav.accept("ventas", 0)),
            pasoRuta("dollar", "Finanzas", er != null ? er.pctMargen() + "%" : "—", "margen",
                GalaxTheme.TEXTO_SECUNDARIO, () -> nav.accept("finanzas", 0)),
            pasoRuta("users", "RR. HH.", String.valueOf(evalPendientes),
                evalPendientes == 1 ? "evaluación" : "evaluaciones",
                GalaxTheme.ADVERTENCIA, () -> nav.accept("rrhh", 0)),
        };

        JPanel fila = new JPanel(new GridBagLayout());
        fila.setOpaque(false);
        GridBagConstraints gbcCard = new GridBagConstraints();
        gbcCard.fill = GridBagConstraints.BOTH;
        gbcCard.weightx = 1.0;
        gbcCard.gridy = 0;
        GridBagConstraints gbcFlecha = new GridBagConstraints();
        gbcFlecha.weightx = 0;
        gbcFlecha.gridy = 0;
        gbcFlecha.insets = new Insets(0, 3, 0, 3);
        int col = 0;
        for (int i = 0; i < pasos.length; i++) {
            gbcCard.gridx = col++;
            fila.add(pasos[i], gbcCard);
            if (i < pasos.length - 1) {
                JLabel flecha = new JLabel(Iconos.icono("chevron", 14, CHEVRON_GRIS));
                gbcFlecha.gridx = col++;
                fila.add(flecha, gbcFlecha);
            }
        }
        raiz.add(fila, BorderLayout.CENTER);
        return raiz;
    }

    /** Una tarjeta de la ruta: ícono del módulo (mismo que el sidebar), título gris,
     *  valor grande y detalle en el color que corresponda a su urgencia. */
    private JPanel pasoRuta(String icono, String titulo, String valor, String detalle,
                            Color colorDetalle, Runnable onClick) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(10, 6, 10, 6)));
        p.setCursor(new Cursor(Cursor.HAND_CURSOR));
        p.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { onClick.run(); }
        });

        JLabel li = new JLabel(Iconos.icono(icono, 18, GalaxTheme.ACCION_SECUNDARIA));
        li.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel t = new JLabel(titulo, SwingConstants.CENTER);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel v = new JLabel(valor, SwingConstants.CENTER);
        v.setFont(new Font("Segoe UI", Font.PLAIN, 17));
        v.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        v.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel d = new JLabel(detalle, SwingConstants.CENTER);
        d.setFont(GalaxTheme.FUENTE_CAPTION);
        d.setForeground(colorDetalle);
        d.setAlignmentX(Component.CENTER_ALIGNMENT);

        p.add(li);
        p.add(Box.createRigidArea(new Dimension(0, 4)));
        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0, 3)));
        p.add(v);
        p.add(Box.createRigidArea(new Dimension(0, 2)));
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

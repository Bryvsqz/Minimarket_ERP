package galax.view.admin;

import galax.controller.ReporteController;
import galax.model.dao.UsuarioDAO;
import galax.model.entities.ItemVenta;
import galax.model.entities.Usuario;
import galax.util.GalaxTheme;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * ReportesView - Pantalla de reportes del administrador.
 *
 * Cubre HU-GALAX-16 (historial de ventas) y HU-GALAX-17 (productos más
 * vendidos) en un único contenedor con pestañas. Esto reduce la
 * fricción del administrador: una sola pantalla, dos vistas relacionadas.
 *
 * Layout:
 *   - Encabezado con título y botón Volver
 *   - Barra superior: rango de fechas + filtro de cajero + botón Generar
 *   - JTabbedPane con dos pestañas:
 *       - Historial de ventas (HU-16)
 *       - Productos más vendidos (HU-17)
 *   - Pie con resumen agregado (total ventas, efectivo, digital)
 *
 * Atajos: F5 generar, Esc cerrar.
 */
public class ReportesView extends JFrame {

    private final String token;

    private JTextField campoDesde;
    private JTextField campoHasta;
    private JTextField campoMontoMin;
    private JTextField campoMontoMax;
    private JComboBox<ItemCajero> comboCajero;
    private JLabel labelResumen;
    private JLabel labelMensaje;

    private DefaultTableModel modeloHistorial;
    private DefaultTableModel modeloRanking;
    private JTable tablaHistorial;
    private JTable tablaRanking;

    /** IDs de ventas que tienen al menos una devolución (reembolso o cambio). */
    private final Set<Integer> idsVentasConDevolucion = new HashSet<>();
    /** Todas las filas cargadas (sin filtro de monto) para re-filtrar sin recargar. */
    private final java.util.List<ReporteController.FilaVenta> filasCache = new java.util.ArrayList<>();

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    public ReportesView(String token) {
        this.token = token;

        setTitle("TPS Galax - Reportes de ventas");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1200, 740);
        setMinimumSize(new Dimension(1100, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
        // Por defecto generamos el reporte del día actual
        generarReporte();
    }

    /**
     * Atajos: F5 generar, Esc cerrar, Ctrl+1/2 cambiar de pestaña.
     */
    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "gen");
        am.put("gen", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { generarReporte(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // --------------------------------------------------------------------
    //   Construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Reportes de Ventas", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 10, 24));

        // ---- Barra superior: filtros ----
        // Dos filas de filtros: la primera con los criterios (desde/hasta/cajero/preset),
        // la segunda con los botones de acción (generar, exportar, gráfico).
        // Antes estaban en una sola fila con FlowLayout y los botones de
        // exportar/gráfico quedaban cortados al borde derecho de la ventana.
        JPanel filtros = new JPanel();
        filtros.setLayout(new BoxLayout(filtros, BoxLayout.Y_AXIS));
        filtros.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JPanel fila1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fila1.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JPanel fila2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        fila2.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JLabel lblDesde = new JLabel("Desde:");
        lblDesde.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblDesde.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        campoDesde = new JTextField(LocalDate.now().format(FMT_FECHA), 10);
        GalaxTheme.estilizarCampo(campoDesde);
        campoDesde.setPreferredSize(new Dimension(110, 36));

        JLabel lblHasta = new JLabel("Hasta:");
        lblHasta.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblHasta.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        campoHasta = new JTextField(LocalDate.now().format(FMT_FECHA), 10);
        GalaxTheme.estilizarCampo(campoHasta);
        campoHasta.setPreferredSize(new Dimension(110, 36));

        JLabel lblCajero = new JLabel("Cajero:");
        lblCajero.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblCajero.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        comboCajero = new JComboBox<>();
        comboCajero.addItem(new ItemCajero(0, "(Todos)"));
        for (Usuario u : UsuarioDAO.listarTodos()) {
            if (u.getRol().equalsIgnoreCase(Usuario.ROL_CAJERO)) {
                comboCajero.addItem(new ItemCajero(u.getId(), u.getUsuario()));
            }
        }
        comboCajero.setFont(GalaxTheme.FUENTE_BODY);
        comboCajero.setPreferredSize(new Dimension(180, 36));

        // Combo de presets unificado (HU-16 ampliación): un solo selector
        // con todos los rangos rápidos disponibles. El valor "-1" significa
        // "histórico" (sin filtro de fecha inicial).
        JLabel lblRapido = new JLabel("Rango rápido:");
        lblRapido.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblRapido.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JComboBox<PresetRango> comboPreset = new JComboBox<>(new PresetRango[]{
            new PresetRango("(Personalizado)", -2),
            new PresetRango("Hoy",                0),
            new PresetRango("Últimos 7 días",     7),
            new PresetRango("Últimos 30 días",   30),
            new PresetRango("Últimos 3 meses",   90),
            new PresetRango("Últimos 6 meses",  180),
            new PresetRango("Último año",       365),
            new PresetRango("Histórico (todo)", -1)
        });
        comboPreset.setFont(GalaxTheme.FUENTE_BODY);
        comboPreset.setPreferredSize(new Dimension(180, 36));
        comboPreset.addActionListener(e -> {
            PresetRango sel = (PresetRango) comboPreset.getSelectedItem();
            if (sel != null && sel.dias >= 0) aplicarPreset(sel.dias);
            else if (sel != null && sel.dias == -1) aplicarHistorico();
        });

        JButton btnGenerar = GalaxTheme.botonPrimario("Generar  ·  F5");
        btnGenerar.addActionListener(e -> generarReporte());

        // Botones de exportación + gráfico (HU-16, HU-17 ampliaciones)
        JButton btnExportPdf = GalaxTheme.botonSecundario("Exportar PDF");
        btnExportPdf.addActionListener(e -> exportarReporte("pdf"));
        JButton btnExportXls = GalaxTheme.botonSecundario("Exportar Excel");
        btnExportXls.addActionListener(e -> exportarReporte("xls"));
        JButton btnGrafico   = GalaxTheme.botonGhost("Ver gráfico");
        btnGrafico.addActionListener(e -> mostrarGraficoRanking());

        JLabel lblMontoMin = new JLabel("Monto mín S/:");
        lblMontoMin.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblMontoMin.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        campoMontoMin = new JTextField(6);
        GalaxTheme.estilizarCampo(campoMontoMin);
        campoMontoMin.setPreferredSize(new Dimension(75, 36));
        campoMontoMin.setToolTipText("Filtrar ventas con total >= este valor (vacío = sin límite)");

        JLabel lblMontoMax = new JLabel("Máx S/:");
        lblMontoMax.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblMontoMax.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        campoMontoMax = new JTextField(6);
        GalaxTheme.estilizarCampo(campoMontoMax);
        campoMontoMax.setPreferredSize(new Dimension(75, 36));
        campoMontoMax.setToolTipText("Filtrar ventas con total <= este valor (vacío = sin límite)");

        fila1.add(lblDesde); fila1.add(campoDesde);
        fila1.add(lblHasta); fila1.add(campoHasta);
        fila1.add(lblCajero); fila1.add(comboCajero);
        fila1.add(lblRapido); fila1.add(comboPreset);
        fila1.add(lblMontoMin); fila1.add(campoMontoMin);
        fila1.add(lblMontoMax); fila1.add(campoMontoMax);

        fila2.add(btnGenerar);
        fila2.add(btnExportPdf);
        fila2.add(btnExportXls);
        fila2.add(btnGrafico);

        filtros.add(fila1);
        filtros.add(fila2);

        // ---- Pestañas con las dos tablas ----
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tabs.addTab("Historial de ventas", construirPanelHistorial());
        tabs.addTab("Productos más vendidos", construirPanelRanking());

        cuerpo.add(filtros, BorderLayout.NORTH);
        cuerpo.add(tabs, BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirPanelHistorial() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(10, 0, 0, 0));

        modeloHistorial = new DefaultTableModel(
            new Object[]{"ID", "Fecha y hora", "Cajero", "Ítems", "Total", "Método",
                         "Estado", "Devolución"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        tablaHistorial = new JTable(modeloHistorial);
        estilizarTabla(tablaHistorial);

        // Renderer que sombrea en rojo muy tenue las filas con reembolso o cambio.
        // Colores armónicos con la paleta burgundy: nada de rojo saturado.
        tablaHistorial.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            private final Color FONDO_DEVOLUCION     = new Color(252, 232, 232);
            private final Color TEXTO_DEVOLUCION     = GalaxTheme.ACCION_CRITICA;
            private final Color FONDO_DEVOLUCION_SEL = new Color(240, 200, 200);

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value,
                    boolean isSelected, boolean hasFocus, int row, int column) {
                super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
                int idVenta = (int) table.getModel().getValueAt(row, 0);
                if (idsVentasConDevolucion.contains(idVenta)) {
                    setBackground(isSelected ? FONDO_DEVOLUCION_SEL : FONDO_DEVOLUCION);
                    setForeground(TEXTO_DEVOLUCION);
                } else if (!isSelected) {
                    setBackground(row % 2 == 0 ? GalaxTheme.FONDO_PANEL : GalaxTheme.FONDO_ALTERNO);
                    setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                }
                return this;
            }
        });

        // Doble click >> ver detalle de la venta
        tablaHistorial.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) abrirDetalleVenta();
            }
        });

        JScrollPane scroll = new JScrollPane(tablaHistorial);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);

        JLabel ayuda = new JLabel(
            "  Doble click para ver detalle  ·  Filas en rojo tenue = venta con reembolso o cambio");
        ayuda.setFont(GalaxTheme.FUENTE_CAPTION);
        ayuda.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        ayuda.setBorder(new EmptyBorder(2, 0, 0, 0));
        panel.add(ayuda, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel construirPanelRanking() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(10, 0, 0, 0));

        modeloRanking = new DefaultTableModel(
            new Object[]{"Puesto", "Producto", "Unidades vendidas", "Ingreso (S/)"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        tablaRanking = new JTable(modeloRanking);
        estilizarTabla(tablaRanking);

        JScrollPane scroll = new JScrollPane(tablaRanking);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    private JPanel construirBarraInferior() {
        JPanel barra = new JPanel(new BorderLayout(16, 0));
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 24, 10, 24)
        ));

        labelResumen = new JLabel(" ");
        labelResumen.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        labelResumen.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setHorizontalAlignment(SwingConstants.RIGHT);

        barra.add(labelResumen, BorderLayout.WEST);
        barra.add(labelMensaje, BorderLayout.EAST);
        return barra;
    }

    private void estilizarTabla(JTable t) {
        t.setRowHeight(30);
        t.setShowGrid(false);
        t.setFillsViewportHeight(true);
        t.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);
        JTableHeader h = t.getTableHeader();
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, 34));
    }

    // --------------------------------------------------------------------
    //   Acciones
    // --------------------------------------------------------------------

    /**
     * Establece el campo "desde" a (hoy - diasAtras) y "hasta" a hoy.
     * Si diasAtras = 0 deja ambos campos en el día actual.
     */
    private void aplicarPreset(int diasAtras) {
        LocalDate hoy = LocalDate.now();
        campoDesde.setText(hoy.minusDays(diasAtras).format(FMT_FECHA));
        campoHasta.setText(hoy.format(FMT_FECHA));
        generarReporte();
    }

    /**
     * Filtro "histórico (todo)": pone desde en una fecha muy antigua
     * para abarcar todas las ventas y hasta en hoy.
     */
    private void aplicarHistorico() {
        campoDesde.setText("2000-01-01");
        campoHasta.setText(LocalDate.now().format(FMT_FECHA));
        generarReporte();
    }

    /**
     * Wrapper para mostrar presets en el JComboBox.
     */
    private static class PresetRango {
        final String etiqueta;
        final int dias;
        PresetRango(String etiqueta, int dias) {
            this.etiqueta = etiqueta;
            this.dias = dias;
        }
        @Override public String toString() { return etiqueta; }
    }

    /**
     * Lee los filtros, invoca al controlador para los dos reportes
     * y refresca las tablas y el resumen al pie.
     */
    @SuppressWarnings("unchecked")
    private void generarReporte() {
        LocalDate desde, hasta;
        try {
            desde = LocalDate.parse(campoDesde.getText().trim(), FMT_FECHA);
            hasta = LocalDate.parse(campoHasta.getText().trim(), FMT_FECHA);
        } catch (Exception ex) {
            mensaje("Formato de fecha inválido. Use yyyy-MM-dd.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        if (desde.isAfter(hasta)) {
            mensaje("La fecha 'desde' no puede ser posterior a 'hasta'.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int idCajero = ((ItemCajero) comboCajero.getSelectedItem()).id;

        // --- HU-16: Historial ---
        ReporteController.ResultadoReporte rh =
            ReporteController.historialVentas(token, desde, hasta, idCajero);

        modeloHistorial.setRowCount(0);
        if (rh.getEstado() == ReporteController.ResultadoReporte.Estado.ERROR_SISTEMA) {
            mensaje(rh.getMensaje(), GalaxTheme.ACCION_CRITICA);
            labelResumen.setText("Error al cargar el historial.");
            return;
        }
        List<ReporteController.FilaVenta> filas = (List<ReporteController.FilaVenta>) rh.getDato();

        // Guardar cache para re-filtrar por monto sin recargar del disco
        filasCache.clear();
        filasCache.addAll(filas);

        // Mapa idVenta -> "info devolución" para mostrar en la nueva columna.
        // Cada venta puede tener varias devoluciones; las agrupamos por tipo.
        java.util.Map<Integer, String> devPorVenta = new java.util.HashMap<>();
        idsVentasConDevolucion.clear();
        try {
            for (galax.model.entities.Devolucion d :
                    galax.model.dao.DevolucionDAO.listarTodas()) {
                int idV = d.getIdVentaOriginal();
                idsVentasConDevolucion.add(idV);
                String existente = devPorVenta.getOrDefault(idV, "");
                String marca = d.getTipoResolucion().equals(
                    galax.model.entities.Devolucion.TIPO_REEMBOLSO)
                    ? String.format("Reembolso S/ %.2f", d.getMontoDevolver())
                    : "Cambio";
                devPorVenta.put(idV, existente.isEmpty() ? marca : existente + " + " + marca);
            }
        } catch (Exception ignored) {}

        // Leer filtros de monto (vacío = sin límite)
        double montoMin = parseMonto(campoMontoMin.getText(), 0);
        double montoMax = parseMonto(campoMontoMax.getText(), Double.MAX_VALUE);

        List<ReporteController.FilaVenta> filasFiltradas = new java.util.ArrayList<>();
        for (ReporteController.FilaVenta f : filas) {
            if (f.total >= montoMin && f.total <= montoMax) filasFiltradas.add(f);
        }

        for (ReporteController.FilaVenta f : filasFiltradas) {
            String dev = devPorVenta.getOrDefault(f.idVenta, "-");
            modeloHistorial.addRow(new Object[]{
                f.idVenta, f.fechaHora, f.cajero, f.numItems,
                String.format("S/ %.2f", f.total), f.metodoPago, f.estado, dev
            });
        }
        ReporteController.ResumenReporte resumen = ReporteController.resumirFilas(filasFiltradas);
        // Si hay reembolsos en el período, mostrarlos en una segunda línea
        // con HTML para que el monto neto resalte. Si no, mantenemos el
        // resumen escueto en una sola línea para no ensuciar la UI.
        if (resumen.numReembolsos > 0) {
            String rojoMarca = String.format("#%02x%02x%02x",
                GalaxTheme.ACCION_CRITICA.getRed(),
                GalaxTheme.ACCION_CRITICA.getGreen(),
                GalaxTheme.ACCION_CRITICA.getBlue());
            labelResumen.setText(String.format(
                "<html>Ventas: %d &nbsp;·&nbsp; Efectivo: S/ %.2f &nbsp;·&nbsp; "
                + "Digital: S/ %.2f &nbsp;·&nbsp; Bruto: S/ %.2f"
                + "<br><span style='color:%s;'>(-) "
                + "Reembolsos: %d &nbsp;·&nbsp; Total devuelto: S/ %.2f &nbsp;·&nbsp; "
                + "<b>Neto: S/ %.2f</b></span></html>",
                resumen.numVentas, resumen.totalEfectivo, resumen.totalDigital,
                resumen.totalGeneral, rojoMarca,
                resumen.numReembolsos, resumen.totalReembolsos, resumen.netoGeneral));
        } else {
            labelResumen.setText(String.format(
                "Ventas: %d   ·   Efectivo: S/ %.2f   ·   Digital: S/ %.2f   ·   Total: S/ %.2f",
                resumen.numVentas, resumen.totalEfectivo, resumen.totalDigital,
                resumen.totalGeneral));
        }

        // --- HU-17: Ranking ---
        ReporteController.ResultadoReporte rk =
            ReporteController.productosMasVendidos(token, desde, hasta);

        modeloRanking.setRowCount(0);
        if (rk.getEstado() == ReporteController.ResultadoReporte.Estado.ERROR_SISTEMA) {
            mensaje(rk.getMensaje(), GalaxTheme.ACCION_CRITICA);
            return;
        }
        List<ReporteController.FilaRankingProducto> ranking =
            (List<ReporteController.FilaRankingProducto>) rk.getDato();
        int puesto = 1;
        for (ReporteController.FilaRankingProducto f : ranking) {
            modeloRanking.addRow(new Object[]{
                puesto++, f.nombre, f.unidadesVendidas, String.format("%.2f", f.ingresoTotal)
            });
        }

        int ocultadasPorMonto = filas.size() - filasFiltradas.size();
        String sufijo = ocultadasPorMonto > 0
            ? " (" + ocultadasPorMonto + " oculta(s) por filtro de monto)" : "";
        String msg = (filasFiltradas.isEmpty() && ranking.isEmpty())
            ? "Sin datos para el período seleccionado."
            : "Reporte generado: " + filasFiltradas.size() + " ventas" + sufijo
              + " - " + ranking.size() + " productos.";
        mensaje(msg, filasFiltradas.isEmpty() && ranking.isEmpty()
            ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.EXITO);
    }

    /**
     * Muestra los ítems de la venta seleccionada en un diálogo modal.
     */
    private void abrirDetalleVenta() {
        int fila = tablaHistorial.getSelectedRow();
        if (fila < 0) return;
        int idVenta = (int) modeloHistorial.getValueAt(fila, 0);

        List<ItemVenta> items = ReporteController.detalleVenta(token, idVenta);
        if (items.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "No se encontraron ítems para esta venta.",
                "Detalle de venta", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        DefaultTableModel m = new DefaultTableModel(
            new Object[]{"Producto", "Cant.", "P. Unit.", "Desc %", "Subtotal"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        double total = 0;
        for (ItemVenta i : items) {
            m.addRow(new Object[]{
                i.getNombreProducto(),
                i.getCantidad(),
                String.format("S/ %.2f", i.getPrecioUnitario()),
                String.format("%.0f", i.getDescuento()),
                String.format("S/ %.2f", i.getSubtotal())
            });
            total += i.getSubtotal();
        }
        m.addRow(new Object[]{"TOTAL", "", "", "", String.format("S/ %.2f", total)});

        JTable t = new JTable(m);
        t.setFont(GalaxTheme.FUENTE_BODY);
        t.setRowHeight(26);
        JScrollPane scroll = new JScrollPane(t);
        scroll.setPreferredSize(new Dimension(640, 320));

        JOptionPane.showMessageDialog(this, scroll,
            "Detalle de venta #" + idVenta, JOptionPane.PLAIN_MESSAGE);
    }

    /** Parsea un campo de monto; retorna {@code fallback} si está vacío o es inválido. */
    private static double parseMonto(String texto, double fallback) {
        if (texto == null || texto.trim().isEmpty()) return fallback;
        try { return Double.parseDouble(texto.trim()); }
        catch (NumberFormatException e) { return fallback; }
    }

    private void mensaje(String t, Color c) {
        labelMensaje.setText(t);
        labelMensaje.setForeground(c);
    }

    // ====================================================================
    //   Exportación a PDF y Excel (HU-16/17 ampliación)
    // ====================================================================

    /**
     * Exporta el contenido actual del reporte (historial + ranking) a
     * un archivo en disco. El formato Excel se genera como CSV
     * compatible (UTF-8 con BOM) que Excel abre directamente como tabla.
     * El formato PDF se genera con un escritor mínimo de PDF nativo
     * implementado en este proyecto: no requiere librerías externas
     * porque la "regla del profesor" prohíbe dependencias.
     */
    private void exportarReporte(String formato) {
        if (modeloHistorial.getRowCount() == 0 && modeloRanking.getRowCount() == 0) {
            mensaje("No hay datos para exportar. Genere primero un reporte.",
                GalaxTheme.ACCION_CRITICA);
            return;
        }
        JFileChooser fc = new JFileChooser();
        String ext = formato.equals("pdf") ? ".pdf" : ".csv";
        String nombreSugerido = "reporte_galax_"
            + java.time.LocalDate.now() + ext;
        fc.setSelectedFile(new java.io.File(nombreSugerido));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        java.io.File destino = fc.getSelectedFile();
        try {
            java.io.File generado;
            if (formato.equals("pdf")) {
                generado = galax.util.ExportPDF.exportar(destino, modeloHistorial, modeloRanking,
                    campoDesde.getText().trim(), campoHasta.getText().trim());
            } else {
                generado = galax.util.ExportExcel.exportar(destino, modeloHistorial, modeloRanking,
                    campoDesde.getText().trim(), campoHasta.getText().trim());
            }
            mensaje("Reporte exportado a: " + generado.getAbsolutePath(), GalaxTheme.EXITO);
            // Abrir el archivo automáticamente en la app por defecto del SO.
            abrirArchivoExterno(generado);
            JOptionPane.showMessageDialog(this,
                "Archivo guardado en:\n" + generado.getAbsolutePath(),
                "Exportación exitosa", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            mensaje("Error al exportar: " + ex.getMessage(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this,
                "Error al exportar el reporte:\n" + ex.getMessage(),
                "Exportación fallida", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * HU-17 ampliación: muestra el ranking actual como gráfico de barras
     * horizontal en un JDialog modal con botón "Exportar PNG".
     */
    private void mostrarGraficoRanking() {
        if (modeloRanking.getRowCount() == 0) {
            mensaje("No hay datos de ranking para graficar. Genere primero un reporte.",
                GalaxTheme.ACCION_CRITICA);
            return;
        }
        int n = Math.min(modeloRanking.getRowCount(), 10);
        String[] nombres = new String[n];
        int[] unidades   = new int[n];
        for (int i = 0; i < n; i++) {
            nombres[i] = modeloRanking.getValueAt(i, 1).toString();
            unidades[i] = Integer.parseInt(modeloRanking.getValueAt(i, 2).toString());
        }

        GraficoBarras grafico = new GraficoBarras(nombres, unidades);
        grafico.setPreferredSize(new Dimension(720, 400));

        JDialog dialogo = new JDialog(this, "Productos más vendidos - Top " + n, true);
        dialogo.setLayout(new BorderLayout(0, 0));
        dialogo.add(grafico, BorderLayout.CENTER);

        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 8));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JButton btnExportarPng = GalaxTheme.botonSecundario("Exportar PNG");
        btnExportarPng.addActionListener(e -> exportarGraficoPng(grafico, n));

        JButton btnCerrar = GalaxTheme.botonSecundario("Cerrar");
        btnCerrar.addActionListener(e -> dialogo.dispose());

        pie.add(btnExportarPng);
        pie.add(btnCerrar);
        dialogo.add(pie, BorderLayout.SOUTH);

        dialogo.pack();
        dialogo.setLocationRelativeTo(this);
        dialogo.setVisible(true);
    }

    /**
     * Renderiza el GraficoBarras en un BufferedImage y lo guarda como PNG
     * en la ruta que elija el usuario mediante JFileChooser.
     */
    private void exportarGraficoPng(GraficoBarras grafico, int n) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("ranking_top" + n + "_" + LocalDate.now() + ".png"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File destino = fc.getSelectedFile();
        if (!destino.getName().toLowerCase().endsWith(".png")) {
            destino = new File(destino.getAbsolutePath() + ".png");
        }

        Dimension tam = grafico.getPreferredSize();
        BufferedImage img = new BufferedImage(tam.width, tam.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        grafico.setSize(tam);
        grafico.paint(g2);
        g2.dispose();

        try {
            ImageIO.write(img, "PNG", destino);
            mensaje("Gráfico exportado: " + destino.getAbsolutePath(), GalaxTheme.EXITO);
            // Abrir el PNG automáticamente en el visor por defecto del SO.
            abrirArchivoExterno(destino);
            JOptionPane.showMessageDialog(this,
                "PNG guardado en:\n" + destino.getAbsolutePath(),
                "Exportación exitosa", JOptionPane.INFORMATION_MESSAGE);
        } catch (Exception ex) {
            mensaje("Error al guardar PNG: " + ex.getMessage(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this,
                "No se pudo guardar el PNG:\n" + ex.getMessage(),
                "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    /**
     * Abre un archivo recién exportado (PDF, CSV o PNG) en la aplicación por
     * defecto del sistema operativo. Si el entorno no soporta Desktop o falla
     * el lanzamiento, no interrumpe el flujo: el archivo ya quedó guardado y
     * solo se registra el aviso en consola.
     */
    private void abrirArchivoExterno(java.io.File archivo) {
        if (archivo == null || !archivo.exists()) return;
        try {
            if (java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.OPEN)) {
                java.awt.Desktop.getDesktop().open(archivo);
            }
        } catch (Exception ex) {
            System.err.println("[ReportesView] No se pudo abrir el archivo automáticamente: "
                + ex.getMessage());
        }
    }

    /**
     * Gráfico de barras horizontal pintado con Graphics2D (sin librerías externas).
     * Mejoras sobre la versión original:
     *   - Título centrado en la parte superior
     *   - Barras con GradientPaint (rojo claro → rojo oscuro) y esquinas redondeadas
     *   - Líneas de cuadrícula verticales punteadas como referencia visual
     *   - Eje X con tick-labels numéricos y etiqueta "Unidades vendidas"
     *   - Fila alternada (cebra) en el fondo para facilitar la lectura horizontal
     *   - Badge de ranking "#N" a la izquierda de cada etiqueta de producto
     */
    private static class GraficoBarras extends JComponent {
        // Burgundy en lugar de rojos saturados — coherente con la nueva marca.
        private static final Color BARRA_CLARO  = new Color(170,  60,  60);
        private static final Color BARRA_OSCURO = new Color(120,  25,  25);
        private static final Color BORDE_BARRA  = new Color( 80,  15,  15,  90);
        private static final Color COLOR_GRID   = new Color(222, 226, 230);
        private static final Color COLOR_EJE    = new Color(150, 158, 167);
        private static final Color COLOR_TITULO = new Color( 26,  32,  40);
        private static final Color COLOR_LABEL  = new Color( 40,  46,  54);
        private static final Color FILA_PAR     = new Color(245, 246, 248);

        private final String[] etiquetas;
        private final int[]    valores;

        GraficoBarras(String[] etiquetas, int[] valores) {
            this.etiquetas = etiquetas;
            this.valores   = valores;
            setBackground(new Color(248, 248, 252));
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,   RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();

            // Fondo general
            g2.setColor(getBackground());
            g2.fillRect(0, 0, w, h);

            int barras = valores.length;
            if (barras == 0) { g2.dispose(); return; }

            // --- Título ---
            g2.setFont(new Font("Segoe UI", Font.BOLD, 15));
            g2.setColor(COLOR_TITULO);
            String titulo = "Top " + barras + " productos más vendidos — Unidades";
            FontMetrics fmT = g2.getFontMetrics();
            g2.drawString(titulo, (w - fmT.stringWidth(titulo)) / 2, 24);

            // --- Márgenes del área de barras ---
            int margenIzq = 195, margenDer = 70, margenSup = 40, margenInf = 42;
            int areaW = w - margenIzq - margenDer;
            int areaH = h - margenSup - margenInf;
            int espaciado = 7;
            int altoBarra = Math.max(14, (areaH - (barras - 1) * espaciado) / barras);

            int max = 1;
            for (int v : valores) if (v > max) max = v;

            // --- Líneas de cuadrícula verticales (punteadas) ---
            final int NUM_GRID = 5;
            g2.setColor(COLOR_GRID);
            Stroke dashedStroke = new BasicStroke(1f, BasicStroke.CAP_BUTT,
                    BasicStroke.JOIN_BEVEL, 0, new float[]{4f, 4f}, 0f);
            g2.setStroke(dashedStroke);
            for (int gi = 1; gi <= NUM_GRID; gi++) {
                int xGrid = margenIzq + (int) ((double) gi / NUM_GRID * areaW);
                g2.drawLine(xGrid, margenSup, xGrid, margenSup + areaH);
            }
            g2.setStroke(new BasicStroke(1f));

            // --- Barras, etiquetas y valores ---
            Font fuenteLabel = new Font("Segoe UI", Font.PLAIN, 12);
            Font fuenteRank  = new Font("Segoe UI", Font.BOLD,  11);
            Font fuenteVal   = new Font("Segoe UI", Font.BOLD,  11);

            for (int i = 0; i < barras; i++) {
                int y = margenSup + i * (altoBarra + espaciado);

                // Fondo de fila alternado (cebra)
                if (i % 2 == 0) {
                    g2.setColor(FILA_PAR);
                    g2.fillRect(0, y - 2, w, altoBarra + 4);
                }

                // Badge de ranking "#N"
                g2.setFont(fuenteRank);
                g2.setColor(BARRA_OSCURO);
                FontMetrics fmR = g2.getFontMetrics();
                String rank = "#" + (i + 1);
                int by = y + altoBarra / 2 + fmR.getAscent() / 2 - 2;
                g2.drawString(rank, 6, by);

                // Etiqueta del producto (truncada si supera el margen)
                g2.setFont(fuenteLabel);
                g2.setColor(COLOR_LABEL);
                FontMetrics fmL = g2.getFontMetrics();
                String et = etiquetas[i];
                int maxEtW = margenIzq - 38;
                if (fmL.stringWidth(et) > maxEtW) {
                    while (fmL.stringWidth(et + "…") > maxEtW && et.length() > 1)
                        et = et.substring(0, et.length() - 1);
                    et += "…";
                }
                g2.drawString(et, 34, by);

                // Barra con GradientPaint
                int largoBarra = Math.max(2, (int) ((double) valores[i] / max * areaW));
                GradientPaint gp = new GradientPaint(
                    margenIzq,              y, BARRA_CLARO,
                    margenIzq + largoBarra, y, BARRA_OSCURO
                );
                g2.setPaint(gp);
                g2.fillRoundRect(margenIzq, y, largoBarra, altoBarra, 7, 7);

                // Borde sutil
                g2.setColor(BORDE_BARRA);
                g2.drawRoundRect(margenIzq, y, largoBarra, altoBarra, 7, 7);

                // Valor numérico al final de la barra
                g2.setFont(fuenteVal);
                g2.setColor(COLOR_LABEL);
                FontMetrics fmV = g2.getFontMetrics();
                String val = String.valueOf(valores[i]);
                g2.drawString(val, margenIzq + largoBarra + 6,
                              y + altoBarra / 2 + fmV.getAscent() / 2 - 2);
            }

            // --- Eje Y (línea base) ---
            g2.setStroke(new BasicStroke(2f));
            g2.setColor(COLOR_EJE);
            g2.drawLine(margenIzq, margenSup - 4, margenIzq, margenSup + areaH);

            // --- Eje X: tick labels numéricos ---
            g2.setFont(new Font("Segoe UI", Font.PLAIN, 10));
            g2.setColor(COLOR_EJE);
            FontMetrics fmX = g2.getFontMetrics();
            g2.setStroke(new BasicStroke(1f));
            for (int gi = 0; gi <= NUM_GRID; gi++) {
                int xTick  = margenIzq + (int) ((double) gi / NUM_GRID * areaW);
                int tickVal = (int) Math.round((double) gi / NUM_GRID * max);
                String tickStr = String.valueOf(tickVal);
                g2.drawString(tickStr, xTick - fmX.stringWidth(tickStr) / 2,
                              margenSup + areaH + 14);
                g2.drawLine(xTick, margenSup + areaH, xTick, margenSup + areaH + 4);
            }

            // --- Etiqueta del eje X ---
            g2.setFont(new Font("Segoe UI", Font.ITALIC, 10));
            g2.setColor(COLOR_EJE);
            String ejeX = "Unidades vendidas";
            FontMetrics fmEX = g2.getFontMetrics();
            g2.drawString(ejeX,
                margenIzq + (areaW - fmEX.stringWidth(ejeX)) / 2,
                h - 4);

            g2.dispose();
        }
    }

    /**
     * Wrapper para mostrar cajeros en el JComboBox con un toString legible.
     */
    private static class ItemCajero {
        final int id;
        final String nombre;
        ItemCajero(int id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }
}

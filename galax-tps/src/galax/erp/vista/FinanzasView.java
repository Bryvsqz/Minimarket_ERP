package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.*;
import galax.erp.dominio.Gasto;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * FinanzasView — módulo Finanzas / Contabilidad (M4).
 * Espejo Swing de los mockups galax_estado_resultados_margen, galax_gastos_lista,
 * galax_gasto_registro, galax_flujo_caja y galax_presupuesto_ejecucion.
 *
 * Cuatro pestañas en un único JFrame:
 *   1. Estado de resultados (RF-FIN-01, Must)
 *   2. Gastos operativos  (RF-FIN-02, Should)
 *   3. Flujo de caja      (RF-FIN-03, Could)
 *   4. Presupuesto        (RF-FIN-04, Could)
 *
 * Roles: Administrador y Gerente. "Definir presupuesto" es exclusivo del Gerente.
 */
public class FinanzasView extends JFrame {

    private final String token;
    private final boolean esGerente;

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    // ── Navegación interna por pestañas ──────────────────────────────────────
    private static final String TAB_RESULTADOS  = "resultados";
    private static final String TAB_GASTOS      = "gastos";
    private static final String TAB_FLUJO       = "flujo";
    private static final String TAB_PRESUPUESTO = "presupuesto";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel     panelCards  = new JPanel(cardLayout);

    private JToggleButton[] tabButtons;
    private JComboBox<String> comboPeriodo;

    // ── Modelos de tabla ──────────────────────────────────────────────────────
    private DefaultTableModel modeloGastos;
    private DefaultTableModel modeloResultados;
    private DefaultTableModel modeloFlujo;
    private DefaultTableModel modeloPresupuesto;

    // ── KPI labels — Estado de resultados ────────────────────────────────────
    private JLabel lblVentasNetas, lblCMV, lblMargenBruto, lblPctMargen;
    private JLabel lblGastosOpER, lblResultado;

    // ── KPI labels — Gastos ───────────────────────────────────────────────────
    private JLabel lblAlquiler, lblServicios, lblPersonal, lblOtros, lblTotalGastos;

    // ── KPI labels — Flujo de caja ────────────────────────────────────────────
    private JLabel lblIngresos, lblEgresos, lblSaldo;

    // ── Alert panel presupuesto ───────────────────────────────────────────────
    private JPanel panelAlerta;
    private JLabel lblAlertaTexto;

    public FinanzasView(String token) {
        this.token     = token;
        this.esGerente = GestorSesion.getUsuario(token).esGerente();

        setTitle("GALAX ERP — Finanzas / Contabilidad");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 700);
        setMinimumSize(new Dimension(920, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(),     BorderLayout.CENTER);

        cargarPeriodosYRefrescar();
    }

    // =========================================================================
    //   ENCABEZADO
    // =========================================================================

    private JPanel construirEncabezado() {
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        contenedor.add(acento, BorderLayout.NORTH);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(new EmptyBorder(10, 20, 10, 20));

        JLabel logo = new JLabel("GALAX");
        logo.setFont(GalaxTheme.FUENTE_TITULO);
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);

        JLabel modulo = new JLabel("  Finanzas / Contabilidad");
        modulo.setFont(GalaxTheme.FUENTE_BODY);
        modulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        izq.setOpaque(false);
        izq.add(logo);
        izq.add(modulo);
        barra.add(izq, BorderLayout.WEST);

        var usuario = GestorSesion.getUsuario(token);
        JLabel lblUsuario = new JLabel(usuario.getUsuario() + " · " + usuario.getRol());
        lblUsuario.setFont(GalaxTheme.FUENTE_CAPTION);
        lblUsuario.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        barra.add(lblUsuario, BorderLayout.EAST);

        contenedor.add(barra, BorderLayout.CENTER);
        contenedor.setBorder(new MatteBorder(0, 0, 1, 0, GalaxTheme.BORDE));
        return contenedor;
    }

    // =========================================================================
    //   CUERPO: barra de pestañas + selector de período + cards
    // =========================================================================

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(16, 24, 16, 24));

        cuerpo.add(construirBarraSuperior(), BorderLayout.NORTH);
        cuerpo.add(construirCards(),         BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirBarraSuperior() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        barra.setBorder(new EmptyBorder(0, 0, 12, 0));

        // Pestañas
        String[] nombres = {"Estado de resultados", "Gastos", "Flujo de caja", "Presupuesto"};
        String[] claves  = {TAB_RESULTADOS, TAB_GASTOS, TAB_FLUJO, TAB_PRESUPUESTO};
        tabButtons = new JToggleButton[4];
        ButtonGroup grp = new ButtonGroup();

        JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        tabs.setOpaque(false);
        for (int i = 0; i < 4; i++) {
            JToggleButton btn = new JToggleButton(nombres[i]);
            btn.setFont(GalaxTheme.FUENTE_BODY);
            btn.setFocusPainted(false);
            btn.setBorderPainted(false);
            btn.setOpaque(false);
            btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            btn.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            btn.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
            final int idx = i;
            final String clave = claves[i];
            btn.addActionListener(e -> {
                btn.setForeground(GalaxTheme.ACCION_PRIMARIA);
                btn.setFont(GalaxTheme.FUENTE_BODY_BOLD);
                for (int j = 0; j < 4; j++) if (j != idx) {
                    tabButtons[j].setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                    tabButtons[j].setFont(GalaxTheme.FUENTE_BODY);
                }
                cardLayout.show(panelCards, clave);
                refrescarTab(clave);
            });
            tabButtons[i] = btn;
            grp.add(btn);
            tabs.add(btn);

            if (i < 3) {
                JLabel sep = new JLabel(" · ");
                sep.setForeground(GalaxTheme.TEXTO_TERCIARIO);
                sep.setFont(GalaxTheme.FUENTE_BODY);
                tabs.add(sep);
            }
        }
        tabButtons[0].setSelected(true);
        tabButtons[0].setForeground(GalaxTheme.ACCION_PRIMARIA);
        tabButtons[0].setFont(GalaxTheme.FUENTE_BODY_BOLD);
        barra.add(tabs, BorderLayout.WEST);

        // Selector de período
        comboPeriodo = new JComboBox<>();
        comboPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodo.setPreferredSize(new Dimension(130, 30));
        comboPeriodo.addActionListener(e -> {
            if (comboPeriodo.getSelectedItem() != null) refrescarTabActual();
        });
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        der.add(new JLabel("Período:"));
        der.add(comboPeriodo);
        barra.add(der, BorderLayout.EAST);

        return barra;
    }

    private JPanel construirCards() {
        panelCards.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panelCards.add(construirTabResultados(),  TAB_RESULTADOS);
        panelCards.add(construirTabGastos(),      TAB_GASTOS);
        panelCards.add(construirTabFlujo(),       TAB_FLUJO);
        panelCards.add(construirTabPresupuesto(), TAB_PRESUPUESTO);
        cardLayout.show(panelCards, TAB_RESULTADOS);
        return panelCards;
    }

    // =========================================================================
    //   TAB 1 — Estado de resultados (RF-FIN-01)
    // =========================================================================

    private JPanel construirTabResultados() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // Panel resumen arriba
        JPanel resumen = new JPanel(new BorderLayout(0, 0));
        resumen.setBackground(GalaxTheme.FONDO_PANEL);
        resumen.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 16, 12, 16)));

        // Filas del estado de resultados
        resumen.add(crearFilaER(), BorderLayout.CENTER);
        p.add(resumen, BorderLayout.NORTH);

        // Tabla de margen por categoría
        JPanel tablaPanel = new JPanel(new BorderLayout(0, 6));
        tablaPanel.setOpaque(false);

        JLabel tit = new JLabel("Margen por categoría");
        tit.setFont(GalaxTheme.FUENTE_CAPTION);
        tit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tablaPanel.add(tit, BorderLayout.NORTH);

        modeloResultados = new DefaultTableModel(
            new String[]{"Categoría", "Ventas netas (S/)", "Margen bruto (S/)", "% Margen"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloResultados);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(160);
        for (int i = 1; i <= 3; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(130);
        alinearDerecha(tabla, 1); alinearDerecha(tabla, 2); alinearDerecha(tabla, 3);

        tablaPanel.add(new JScrollPane(tabla), BorderLayout.CENTER);

        JLabel nota = new JLabel("Margen = ventas netas − costo a costo promedio (vista vw_margen_item, solo ventas COBRADAS).");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        tablaPanel.add(nota, BorderLayout.SOUTH);

        p.add(tablaPanel, BorderLayout.CENTER);
        return p;
    }

    private JPanel crearFilaER() {
        JPanel contenedor = new JPanel();
        contenedor.setOpaque(false);
        contenedor.setLayout(new BoxLayout(contenedor, BoxLayout.Y_AXIS));

        lblVentasNetas  = new JLabel("—");
        lblCMV          = new JLabel("—");
        lblMargenBruto  = new JLabel("—");
        lblPctMargen    = new JLabel("");
        lblGastosOpER   = new JLabel("—");
        lblResultado    = new JLabel("—");

        contenedor.add(filaEstado("Ventas netas", lblVentasNetas, null, false, false));
        contenedor.add(separadorER());
        contenedor.add(filaEstado("(−) Costo de mercadería vendida", lblCMV, null, false, true));
        contenedor.add(separadorER());
        contenedor.add(filaEstado("Margen bruto", lblMargenBruto, lblPctMargen, true, false));
        contenedor.add(separadorER());
        contenedor.add(filaEstado("(−) Gastos operativos", lblGastosOpER, null, false, true));
        contenedor.add(separadorER());
        contenedor.add(filaEstado("Resultado del período", lblResultado, null, true, false));
        return contenedor;
    }

    private JPanel filaEstado(String etiqueta, JLabel valor, JLabel badge,
                               boolean negrita, boolean apagado) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setBorder(new EmptyBorder(6, 0, 6, 0));

        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        lbl.setForeground(apagado ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.TEXTO_PRINCIPAL);
        fila.add(lbl, BorderLayout.WEST);

        valor.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        valor.setForeground(apagado ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        if (badge != null) der.add(badge);
        der.add(valor);
        fila.add(der, BorderLayout.EAST);
        return fila;
    }

    private JSeparator separadorER() {
        JSeparator s = new JSeparator();
        s.setForeground(GalaxTheme.BORDE_SUTIL);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return s;
    }

    // =========================================================================
    //   TAB 2 — Gastos operativos (RF-FIN-02)
    // =========================================================================

    private JPanel construirTabGastos() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // KPIs por categoría
        lblAlquiler  = new JLabel("—");
        lblServicios = new JLabel("—");
        lblPersonal  = new JLabel("—");
        lblOtros     = new JLabel("—");
        lblTotalGastos = new JLabel("—");

        JPanel kpis = new JPanel(new GridLayout(1, 5, 10, 0));
        kpis.setOpaque(false);
        kpis.add(kpiGasto("Alquiler",  lblAlquiler,  false));
        kpis.add(kpiGasto("Servicios", lblServicios, false));
        kpis.add(kpiGasto("Personal",  lblPersonal,  false));
        kpis.add(kpiGasto("Otros",     lblOtros,     false));
        kpis.add(kpiGasto("Total",     lblTotalGastos, true));
        p.add(kpis, BorderLayout.NORTH);

        // Tabla de gastos
        JPanel tablaPanel = new JPanel(new BorderLayout(0, 6));
        tablaPanel.setOpaque(false);

        // Barra de acciones
        JPanel acciones = new JPanel(new BorderLayout());
        acciones.setOpaque(false);
        acciones.setBorder(new EmptyBorder(0, 0, 6, 0));
        JLabel lbl = new JLabel("Detalle de gastos del período");
        lbl.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        acciones.add(lbl, BorderLayout.WEST);

        JButton btnNuevo = GalaxTheme.botonPrimario("+ Registrar gasto");
        btnNuevo.addActionListener(e -> abrirDialogoGasto());
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        der.setOpaque(false);
        der.add(btnNuevo);
        acciones.add(der, BorderLayout.EAST);
        tablaPanel.add(acciones, BorderLayout.NORTH);

        modeloGastos = new DefaultTableModel(
            new String[]{"Fecha", "Categoría", "Descripción", "Monto (S/)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloGastos);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(340);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(120);
        alinearDerecha(tabla, 3);

        tablaPanel.add(new JScrollPane(tabla), BorderLayout.CENTER);
        p.add(tablaPanel, BorderLayout.CENTER);
        return p;
    }

    private JPanel kpiGasto(String titulo, JLabel valorLabel, boolean esTotal) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(esTotal ? new Color(248, 230, 230) : GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(esTotal ? new Color(232, 196, 196) : GalaxTheme.BORDE, 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        JLabel lbl = new JLabel(titulo);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(esTotal ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_SECUNDARIO);
        card.add(lbl, BorderLayout.NORTH);
        valorLabel.setFont(GalaxTheme.FUENTE_SUBTITULO);
        valorLabel.setForeground(esTotal ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
        card.add(valorLabel, BorderLayout.CENTER);
        return card;
    }

    // =========================================================================
    //   TAB 3 — Flujo de caja (RF-FIN-03)
    // =========================================================================

    private JPanel construirTabFlujo() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // KPIs
        lblIngresos = new JLabel("—");
        lblEgresos  = new JLabel("—");
        lblSaldo    = new JLabel("—");

        JPanel kpis = new JPanel(new GridLayout(1, 3, 10, 0));
        kpis.setOpaque(false);
        kpis.add(kpiFlujoCaja("↓ Ingresos",  lblIngresos, GalaxTheme.EXITO,          false));
        kpis.add(kpiFlujoCaja("↑ Egresos",   lblEgresos,  GalaxTheme.ACCION_PRIMARIA, false));
        kpis.add(kpiFlujoCaja("Saldo neto",  lblSaldo,    GalaxTheme.ACCION_PRIMARIA, true));
        p.add(kpis, BorderLayout.NORTH);

        // Tabla
        modeloFlujo = new DefaultTableModel(
            new String[]{"Concepto", "Efectivo (S/)", "Digital/Transf. (S/)", "Total (S/)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloFlujo);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(260);
        for (int i = 1; i <= 3; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(160);
        alinearDerecha(tabla, 1); alinearDerecha(tabla, 2); alinearDerecha(tabla, 3);

        JPanel tablaPanel = new JPanel(new BorderLayout(0, 6));
        tablaPanel.setOpaque(false);
        JLabel nota = new JLabel("Datos tomados automáticamente de ventas COBRADAS, pagos CxP y gastos del período.");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);

        tablaPanel.add(new JScrollPane(tabla), BorderLayout.CENTER);
        tablaPanel.add(nota, BorderLayout.SOUTH);
        p.add(tablaPanel, BorderLayout.CENTER);
        return p;
    }

    private JPanel kpiFlujoCaja(String titulo, JLabel valorLabel, Color color, boolean fondo) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(fondo ? new Color(248, 230, 230) : GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(fondo ? new Color(232, 196, 196) : GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        JLabel lbl = new JLabel(titulo);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        card.add(lbl, BorderLayout.NORTH);
        valorLabel.setFont(new Font("Segoe UI", Font.BOLD, 18));
        valorLabel.setForeground(color);
        card.add(valorLabel, BorderLayout.CENTER);
        return card;
    }

    // =========================================================================
    //   TAB 4 — Presupuesto vs. ejecución (RF-FIN-04)
    // =========================================================================

    private JPanel construirTabPresupuesto() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // Panel de alerta (se muestra/oculta dinámicamente)
        panelAlerta = new JPanel(new BorderLayout(8, 0));
        panelAlerta.setBackground(new Color(251, 237, 237));
        panelAlerta.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(233, 183, 183), 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        JLabel iconoAlerta = new JLabel("⚠");
        iconoAlerta.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        iconoAlerta.setForeground(GalaxTheme.ACCION_PRIMARIA);
        panelAlerta.add(iconoAlerta, BorderLayout.WEST);
        lblAlertaTexto = new JLabel();
        lblAlertaTexto.setFont(GalaxTheme.FUENTE_BODY);
        lblAlertaTexto.setForeground(GalaxTheme.ACCION_PRIMARIA);
        panelAlerta.add(lblAlertaTexto, BorderLayout.CENTER);
        panelAlerta.setVisible(false);

        // Barra de acciones
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        barra.setBorder(new EmptyBorder(0, 0, 8, 0));

        JLabel titPres = new JLabel("Presupuesto vs. ejecución");
        titPres.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titPres.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titPres, BorderLayout.WEST);

        if (esGerente) {
            JButton btnDef = GalaxTheme.botonPrimario("Definir presupuesto");
            btnDef.addActionListener(e -> abrirDialogoPresupuesto());
            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            der.setOpaque(false);
            der.add(btnDef);
            barra.add(der, BorderLayout.EAST);
        }

        // Tabla
        modeloPresupuesto = new DefaultTableModel(
            new String[]{"Categoría", "Presupuestado (S/)", "Ejecutado (S/)", "Desviación (S/)", "% Avance", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloPresupuesto);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(130);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(80);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(100);
        alinearDerecha(tabla, 1); alinearDerecha(tabla, 2);
        alinearDerecha(tabla, 3); alinearDerecha(tabla, 4);

        JPanel norte = new JPanel(new BorderLayout(0, 6));
        norte.setOpaque(false);
        norte.add(panelAlerta, BorderLayout.NORTH);
        norte.add(barra,       BorderLayout.SOUTH);

        p.add(norte,               BorderLayout.NORTH);
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return p;
    }

    // =========================================================================
    //   CARGA DE DATOS
    // =========================================================================

    private void cargarPeriodosYRefrescar() {
        List<String> periodos = FinanzasController.periodosRecientes(18);
        comboPeriodo.removeAllItems();
        for (String per : periodos) comboPeriodo.addItem(per);
        comboPeriodo.setSelectedItem(FinanzasController.periodoActual());
        refrescarTabActual();
    }

    private String periodoSeleccionado() {
        Object sel = comboPeriodo.getSelectedItem();
        return sel != null ? sel.toString() : FinanzasController.periodoActual();
    }

    private void refrescarTabActual() {
        for (int i = 0; i < tabButtons.length; i++) {
            if (tabButtons[i].isSelected()) {
                String[] claves = {TAB_RESULTADOS, TAB_GASTOS, TAB_FLUJO, TAB_PRESUPUESTO};
                refrescarTab(claves[i]);
                return;
            }
        }
        refrescarTab(TAB_RESULTADOS);
    }

    private void refrescarTab(String clave) {
        String periodo = periodoSeleccionado();
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            @Override protected Void doInBackground() {
                switch (clave) {
                    case TAB_RESULTADOS  -> cargarEstadoResultados(periodo);
                    case TAB_GASTOS      -> cargarGastos(periodo);
                    case TAB_FLUJO       -> cargarFlujoCaja(periodo);
                    case TAB_PRESUPUESTO -> cargarPresupuesto(periodo);
                }
                return null;
            }
        };
        worker.execute();
    }

    // ── Estado de resultados ─────────────────────────────────────────────────

    private void cargarEstadoResultados(String periodo) {
        EstadoResultados er = FinanzasController.obtenerEstadoResultados(token, periodo);
        SwingUtilities.invokeLater(() -> {
            if (er == null) {
                lblVentasNetas.setText("Error");
                return;
            }
            lblVentasNetas.setText("S/ " + fmt2(er.ventasNetas));
            lblCMV.setText("S/ " + fmt2(er.costo));
            lblMargenBruto.setText("S/ " + fmt2(er.margenBruto));
            lblPctMargen.setText(er.pctMargen() + "%");
            lblGastosOpER.setText("S/ " + fmt2(er.gastos));
            lblResultado.setText("S/ " + fmt2(er.resultado));

            modeloResultados.setRowCount(0);
            BigDecimal ventasTotales = er.ventasNetas;
            for (Object[] fila : er.porCategoria) {
                String cat   = (String) fila[0];
                BigDecimal vn = (BigDecimal) fila[1];
                BigDecimal mb = (BigDecimal) fila[3];
                BigDecimal pct = ventasTotales.signum() == 0 ? BigDecimal.ZERO :
                    mb.multiply(BigDecimal.valueOf(100)).divide(ventasTotales, 1, RoundingMode.HALF_UP);
                modeloResultados.addRow(new Object[]{cat, fmt2(vn), fmt2(mb), pct + "%"});
            }
        });
    }

    // ── Gastos ───────────────────────────────────────────────────────────────

    private void cargarGastos(String periodo) {
        List<Gasto>    gastos = FinanzasController.listarGastos(token, periodo);
        List<Object[]> sumas  = FinanzasController.sumasGastoPorCategoria(token, periodo);
        SwingUtilities.invokeLater(() -> {
            // KPIs por categoría
            java.util.Map<String, BigDecimal> map = new java.util.HashMap<>();
            for (Object[] s : sumas) map.put((String) s[0], (BigDecimal) s[1]);
            lblAlquiler .setText("S/ " + fmt2(map.getOrDefault("ALQUILER",  BigDecimal.ZERO)));
            lblServicios.setText("S/ " + fmt2(map.getOrDefault("SERVICIOS", BigDecimal.ZERO)));
            lblPersonal .setText("S/ " + fmt2(map.getOrDefault("PERSONAL",  BigDecimal.ZERO)));
            lblOtros    .setText("S/ " + fmt2(map.getOrDefault("OTROS",     BigDecimal.ZERO)));
            BigDecimal total = map.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            lblTotalGastos.setText("S/ " + fmt2(total));

            // Tabla
            modeloGastos.setRowCount(0);
            for (Gasto g : gastos) {
                modeloGastos.addRow(new Object[]{
                    g.getFecha() != null ? g.getFecha().format(FMT_FECHA) : "—",
                    g.getCategoria(),
                    g.getDescripcion() != null ? g.getDescripcion() : "",
                    "S/ " + fmt2(g.getMonto())
                });
            }
        });
    }

    // ── Flujo de caja ─────────────────────────────────────────────────────────

    private void cargarFlujoCaja(String periodo) {
        FlujoCaja fc = FinanzasController.obtenerFlujoCaja(token, periodo);
        SwingUtilities.invokeLater(() -> {
            if (fc == null) {
                lblIngresos.setText("Error");
                return;
            }
            lblIngresos.setText("S/ " + fmt2(fc.totalIngresos()));
            lblEgresos .setText("S/ " + fmt2(fc.totalEgresos()));
            BigDecimal saldo = fc.saldoNeto();
            lblSaldo.setText("S/ " + fmt2(saldo));
            lblSaldo.setForeground(saldo.signum() >= 0 ? GalaxTheme.EXITO : GalaxTheme.ACCION_PRIMARIA);

            modeloFlujo.setRowCount(0);
            BigDecimal ingEf = fc.ingresosEfectivo;
            BigDecimal ingDig = fc.ingresosDigital;
            modeloFlujo.addRow(new Object[]{
                "Ingresos por ventas",
                "+" + fmt2(ingEf),
                "+" + fmt2(ingDig),
                "+" + fmt2(fc.totalIngresos())
            });
            BigDecimal egCxPEf  = fc.egresosComprasEfectivo;
            BigDecimal egCxPTr  = fc.egresosComprasTransferencia;
            modeloFlujo.addRow(new Object[]{
                "Egresos por compras (pagos CxP)",
                "−" + fmt2(egCxPEf),
                "−" + fmt2(egCxPTr),
                "−" + fmt2(fc.totalEgresosCompras())
            });
            // Gastos no tienen desglose de método en BD; se ponen en total
            modeloFlujo.addRow(new Object[]{
                "Egresos por gastos operativos",
                "—",
                "—",
                "−" + fmt2(fc.egresosGastos)
            });
        });
    }

    // ── Presupuesto ──────────────────────────────────────────────────────────

    private void cargarPresupuesto(String periodo) {
        List<LineaPresupuesto> lineas = FinanzasController.obtenerPresupuesto(token, periodo);
        SwingUtilities.invokeLater(() -> {
            modeloPresupuesto.setRowCount(0);

            java.util.List<String> alertas = new java.util.ArrayList<>();
            for (LineaPresupuesto l : lineas) {
                BigDecimal desv = l.desviacion();
                String desStr = (desv.signum() >= 0 ? "+" : "") + fmt2(desv);
                modeloPresupuesto.addRow(new Object[]{
                    l.categoria,
                    fmt2(l.presupuestado),
                    fmt2(l.ejecutado),
                    desStr,
                    l.pctAvance() + "%",
                    l.estado()
                });
                if ("Excedido".equals(l.estado()))
                    alertas.add(l.categoria + " superó su presupuesto (+" +
                        desv.abs().toPlainString() + ")");
                else if ("Por superar".equals(l.estado()))
                    alertas.add(l.categoria + " está por superar su presupuesto (" +
                        l.pctAvance() + "%)");
            }

            if (!alertas.isEmpty()) {
                lblAlertaTexto.setText("<html><b>" + String.join("</b> · <b>", alertas) + "</b> en este período.</html>");
                panelAlerta.setVisible(true);
            } else {
                panelAlerta.setVisible(false);
            }
        });
    }

    // =========================================================================
    //   DIÁLOGO — Registrar gasto
    // =========================================================================

    private void abrirDialogoGasto() {
        JDialog dlg = new JDialog(this, "Registrar gasto", true);
        dlg.setSize(460, 360);
        dlg.setLocationRelativeTo(this);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        dlg.setLayout(new BorderLayout());

        // Acento superior
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        dlg.add(acento, BorderLayout.NORTH);

        // Cuerpo del formulario
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(14, 18, 8, 18));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1;

        // Categoría — selector tipo botones (simplificado como JComboBox)
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        form.add(etiqueta("Categoría *"), gbc);
        gbc.gridy = 1;
        JComboBox<String> comboCat = new JComboBox<>(Gasto.CATEGORIAS);
        comboCat.setFont(GalaxTheme.FUENTE_BODY);
        form.add(comboCat, gbc);

        // Monto y Fecha en dos columnas
        gbc.gridy = 2; gbc.gridwidth = 1;
        form.add(etiqueta("Monto (S/) *"), gbc);
        gbc.gridx = 1;
        form.add(etiqueta("Fecha *"), gbc);

        gbc.gridy = 3; gbc.gridx = 0;
        JTextField txtMonto = crearCampo();
        form.add(txtMonto, gbc);
        gbc.gridx = 1;
        JTextField txtFecha = crearCampo();
        txtFecha.setText(LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        form.add(txtFecha, gbc);

        gbc.gridy = 4; gbc.gridx = 0; gbc.gridwidth = 2;
        form.add(etiqueta("Descripción (opcional)"), gbc);
        gbc.gridy = 5;
        JTextField txtDesc = crearCampo();
        form.add(txtDesc, gbc);

        // Aviso informativo
        gbc.gridy = 6;
        JPanel aviso = new JPanel(new BorderLayout(8, 0));
        aviso.setBackground(new Color(232, 241, 248));
        aviso.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(156, 196, 228), 1, true),
            new EmptyBorder(8, 10, 8, 10)));
        JLabel lblAviso = new JLabel("<html>Este gasto se sumará al <b>estado de resultados</b> y al <b>flujo de caja</b> del período.</html>");
        lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
        lblAviso.setForeground(new Color(27, 108, 168));
        aviso.add(lblAviso, BorderLayout.CENTER);
        form.add(aviso, gbc);

        dlg.add(form, BorderLayout.CENTER);

        // Botones
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(new MatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancel = GalaxTheme.botonSecundario("Cancelar");
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar gasto");

        btnCancel.addActionListener(e -> dlg.dispose());
        btnGuardar.addActionListener(e -> {
            try {
                String cat   = (String) comboCat.getSelectedItem();
                String montoS = txtMonto.getText().trim().replace(",", ".");
                if (montoS.isEmpty()) { mostrarError(dlg, "Ingrese el monto."); return; }
                BigDecimal monto = new BigDecimal(montoS);
                LocalDate fecha  = LocalDate.parse(
                    txtFecha.getText().trim(), DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                String desc = txtDesc.getText().trim();

                ResultadoFinanzas res = FinanzasController.registrarGasto(
                    token, cat, monto, fecha, desc.isEmpty() ? null : desc);

                if (res.fueExitoso()) {
                    dlg.dispose();
                    JOptionPane.showMessageDialog(this, res.getMensaje(),
                        "Gasto registrado", JOptionPane.INFORMATION_MESSAGE);
                    refrescarTab(TAB_GASTOS);
                    refrescarTab(TAB_RESULTADOS);
                    refrescarTab(TAB_FLUJO);
                    refrescarTab(TAB_PRESUPUESTO);
                } else {
                    mostrarError(dlg, res.getMensaje());
                }
            } catch (NumberFormatException ex) {
                mostrarError(dlg, "El monto debe ser un número válido (ej: 420.00).");
            } catch (Exception ex) {
                mostrarError(dlg, "Fecha inválida. Use el formato dd/MM/yyyy.");
            }
        });

        botones.add(btnCancel);
        botones.add(btnGuardar);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // =========================================================================
    //   DIÁLOGO — Definir presupuesto (solo Gerente)
    // =========================================================================

    private void abrirDialogoPresupuesto() {
        String periodo = periodoSeleccionado();

        JDialog dlg = new JDialog(this, "Definir presupuesto — " + periodo, true);
        dlg.setSize(480, 400);
        dlg.setLocationRelativeTo(this);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        dlg.setLayout(new BorderLayout());

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        dlg.add(acento, BorderLayout.NORTH);

        // Formulario con una fila por categoría
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(14, 18, 10, 18));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.weightx = 1;

        // Cargar presupuestos existentes del período
        List<LineaPresupuesto> existentes = FinanzasController.obtenerPresupuesto(token, periodo);
        java.util.Map<String, BigDecimal> mapPres = new java.util.HashMap<>();
        for (LineaPresupuesto l : existentes) mapPres.put(l.categoria, l.presupuestado);

        JTextField[] campos = new JTextField[Gasto.CATEGORIAS.length];
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        JLabel titForm = new JLabel("Monto presupuestado por categoría (S/) — " + periodo);
        titForm.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        form.add(titForm, gbc);

        for (int i = 0; i < Gasto.CATEGORIAS.length; i++) {
            String cat = Gasto.CATEGORIAS[i];
            gbc.gridy = i * 2 + 1; gbc.gridwidth = 1; gbc.gridx = 0;
            form.add(etiqueta(cat), gbc);
            gbc.gridy = i * 2 + 2;
            JTextField tf = crearCampo();
            BigDecimal val = mapPres.getOrDefault(cat, BigDecimal.ZERO);
            tf.setText(val.signum() > 0 ? fmt2(val) : "");
            tf.setToolTipText("Monto presupuestado para " + cat);
            form.add(tf, gbc);
            campos[i] = tf;
        }

        dlg.add(new JScrollPane(form), BorderLayout.CENTER);

        // Botones
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(new MatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancel = GalaxTheme.botonSecundario("Cancelar");
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar presupuesto");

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
                        mostrarError(dlg, res.getMensaje());
                        hayError = true;
                        break;
                    }
                } catch (NumberFormatException ex) {
                    mostrarError(dlg, "Monto inválido en " + Gasto.CATEGORIAS[i] + ".");
                    hayError = true;
                    break;
                }
            }
            if (!hayError) {
                dlg.dispose();
                JOptionPane.showMessageDialog(this, "Presupuesto actualizado correctamente.",
                    "Presupuesto guardado", JOptionPane.INFORMATION_MESSAGE);
                refrescarTab(TAB_PRESUPUESTO);
            }
        });

        botones.add(btnCancel);
        botones.add(btnGuardar);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    // =========================================================================
    //   UTILIDADES
    // =========================================================================

    private static JTextField crearCampo() {
        JTextField tf = new JTextField();
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }

    private static String fmt2(BigDecimal v) {
        if (v == null) return "0.00";
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(new Color(73, 80, 87));
        return l;
    }

    private static void alinearDerecha(JTable tabla, int col) {
        javax.swing.table.DefaultTableCellRenderer r =
            new javax.swing.table.DefaultTableCellRenderer();
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(col).setCellRenderer(r);
    }

    private static void mostrarError(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }
}

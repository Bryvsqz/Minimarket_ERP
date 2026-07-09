package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.dominio.CuentaPorPagar;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Proveedor;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * CuentasPorPagarPanel — pestaña "Cuentas por pagar" del módulo Compras
 * (Could RF-COM-04), espejo 1:1 de galax_cuentas_pagar_lista.html: 3 KPIs (Total
 * adeudado, Por vencer ≤7d, Vencido) + tabla Proveedor · OC · Vence · Monto ·
 * Saldo · Estado (badges). Sin botonera: como indica el mockup, un clic sobre
 * una cuenta pendiente o parcial abre el registro de pago.
 */
public class CuentasPorPagarPanel extends JPanel {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int COL_VENCE  = 2;
    private static final int COL_ESTADO = 5;

    private static final Color ROJO_BG  = new Color(0xF8, 0xE6, 0xE6);
    private static final Color ROJO_BD  = new Color(0xE8, 0xC4, 0xC4);
    private static final Color BADGE_VENCIDO_BG  = new Color(0xFB, 0xED, 0xED);
    private static final Color BADGE_PARCIAL_BG  = new Color(0xFB, 0xF1, 0xDF);
    private static final Color BADGE_PARCIAL_FG  = new Color(0x9A, 0x6A, 0x1B);
    private static final Color BADGE_PAGADA_BG   = new Color(0xE8, 0xF3, 0xEC);
    private static final Color BADGE_PAGADA_FG   = new Color(0x1F, 0x6B, 0x3B);
    private static final Color GRIS_BG  = new Color(0xF1, 0xF2, 0xF4);

    private final String token;

    private JLabel kpiTotal, kpiPorVencer, kpiVencido;
    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;

    private List<CuentaPorPagar> cxpsCargadas = List.of();
    private List<CuentaPorPagar> cxpsFiltradas = new ArrayList<>();
    private List<OrdenCompra> ordenes = List.of();
    private List<Proveedor> proveedores = List.of();
    private JTextField campoBusqueda;
    private JComboBox<String> cboEstado;

    public CuentasPorPagarPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        JPanel norte = new JPanel(new BorderLayout(0, 10));
        norte.setOpaque(false);
        norte.add(construirKpis(), BorderLayout.NORTH);
        norte.add(construirBarraFiltros(), BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        cargar();
        // Recarga al volver a la pestaña: recepciones y pagos cambian los saldos.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) cargar();
        });
    }

    private JComponent construirKpis() {
        JPanel fila = new JPanel(new GridLayout(1, 3, 10, 0));
        fila.setOpaque(false);
        kpiTotal     = new JLabel("S/ 0");
        kpiPorVencer = new JLabel("S/ 0");
        kpiVencido   = new JLabel("S/ 0");
        fila.add(tarjetaKpi("Total adeudado", kpiTotal, ROJO_BG, ROJO_BD, GalaxTheme.ACCION_PRIMARIA));
        fila.add(tarjetaKpi("Por vencer (≤ 7 d)", kpiPorVencer, GalaxTheme.FONDO_PANEL, GalaxTheme.BORDE, BADGE_PARCIAL_FG));
        fila.add(tarjetaKpi("Vencido", kpiVencido, GalaxTheme.FONDO_PANEL, GalaxTheme.BORDE, GalaxTheme.ACCION_PRIMARIA));
        return fila;
    }

    private JPanel tarjetaKpi(String titulo, JLabel valor, Color fondo, Color borde, Color colorValor) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(fondo);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borde, 1, true), new EmptyBorder(9, 12, 9, 12)));
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(fondo == GalaxTheme.FONDO_PANEL ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.ACCION_PRIMARIA);
        valor.setFont(new Font("Segoe UI", Font.PLAIN, 17));
        valor.setForeground(colorValor);
        p.add(t, BorderLayout.NORTH);
        p.add(valor, BorderLayout.SOUTH);
        return p;
    }

    /** Búsqueda por proveedor (en vivo) + filtro de estado, al estilo de las demás pestañas. */
    private JComponent construirBarraFiltros() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setOpaque(false);
        campoBusqueda = new JTextField(20);
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText", "Buscar por proveedor u OC…");
        campoBusqueda.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filtrar(); }
            public void removeUpdate(DocumentEvent e) { filtrar(); }
            public void changedUpdate(DocumentEvent e) { filtrar(); }
        });
        cboEstado = new JComboBox<>(new String[]{"Todos", "Pendiente", "Parcial", "Pagada"});
        cboEstado.setFont(GalaxTheme.FUENTE_BODY);
        cboEstado.addActionListener(e -> filtrar());
        barra.add(campoBusqueda);
        barra.add(cboEstado);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"Proveedor", "OC", "Vence", "Monto", "Saldo", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {230, 80, 90, 90, 90, 100};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer gris = new DefaultTableCellRenderer();
        gris.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tabla.getColumnModel().getColumn(1).setCellRenderer(gris);
        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(4).setCellRenderer(der);
        tabla.getColumnModel().getColumn(COL_VENCE).setCellRenderer(new VenceRenderer());
        tabla.getColumnModel().getColumn(COL_ESTADO).setCellRenderer(new EstadoRenderer());

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila >= 0 && fila < cxpsFiltradas.size()) abrirPago(cxpsFiltradas.get(fila));
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    private JComponent construirPie() {
        labelMensaje = new JLabel("Clic en una cuenta para registrar un pago total o parcial");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        return labelMensaje;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
        cxpsCargadas = ComprasController.listarCxP(token);
        ordenes      = ComprasController.listarOrdenes(token);
        proveedores  = ComprasController.listarProveedores(token);
        filtrar();
    }

    /** Reconstruye la tabla aplicando búsqueda por proveedor + filtro de estado. */
    private void filtrar() {
        String q = campoBusqueda == null ? "" : campoBusqueda.getText().trim().toLowerCase();
        String estadoSel = cboEstado == null ? "Todos" : (String) cboEstado.getSelectedItem();

        modeloTabla.setRowCount(0);
        cxpsFiltradas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO, porVencer = BigDecimal.ZERO, vencido = BigDecimal.ZERO;
        LocalDate hoy = LocalDate.now();
        for (CuentaPorPagar c : cxpsCargadas) {
            // KPIs sobre TODAS las cuentas (no sobre el filtro visible).
            if (!CuentaPorPagar.PAGADA.equals(c.getEstado()) && c.getFechaVencimiento() != null) {
                total = total.add(c.getSaldo());
                long dias = java.time.temporal.ChronoUnit.DAYS.between(hoy, c.getFechaVencimiento());
                if (dias < 0) vencido = vencido.add(c.getSaldo());
                else if (dias <= 7) porVencer = porVencer.add(c.getSaldo());
            }
            String prov = nombreProveedor(c.getIdOrden());
            if (!"Todos".equals(estadoSel) && !estadoSel.equalsIgnoreCase(c.getEstado())) continue;
            // Matchea proveedor o número de orden ("oc-12", "OC-0012" o el id a secas).
            String ocCorto = "oc-" + c.getIdOrden();
            String ocLargo = String.format("oc-%04d", c.getIdOrden());
            if (!q.isEmpty() && !prov.toLowerCase().contains(q)
                && !ocCorto.contains(q) && !ocLargo.contains(q)
                && !String.valueOf(c.getIdOrden()).contains(q)) continue;
            cxpsFiltradas.add(c);
            modeloTabla.addRow(new Object[]{
                prov,
                "OC-" + c.getIdOrden(),
                c.getFechaVencimiento() != null ? c.getFechaVencimiento().format(FMT) : "—",
                Fmt.entero(c.getMonto().longValue()),
                Fmt.entero(c.getSaldo().longValue()),
                c.getEstado()
            });
        }
        kpiTotal.setText(Fmt.solesMiles(total));
        kpiPorVencer.setText(Fmt.solesMiles(porVencer));
        kpiVencido.setText(Fmt.solesMiles(vencido));

        boolean filtrando = !q.isEmpty() || (estadoSel != null && !"Todos".equals(estadoSel));
        labelMensaje.setText((filtrando
                ? cxpsFiltradas.size() + " de " + cxpsCargadas.size() + " cuenta(s)"
                : cxpsCargadas.size() + " cuenta(s)")
            + "  ·  Clic en una cuenta para registrar un pago total o parcial");
    }

    private String nombreProveedor(int idOrden) {
        return ordenes.stream().filter(oc -> oc.getId() == idOrden).findFirst()
            .map(oc -> proveedores.stream().filter(p -> p.getId() == oc.getIdProveedor())
                .findFirst().map(Proveedor::getRazonSocial).orElse("—"))
            .orElse("—");
    }

    private void abrirPago(CuentaPorPagar cxp) {
        if (CuentaPorPagar.PAGADA.equals(cxp.getEstado())) {
            labelMensaje.setText("Esta cuenta ya está completamente pagada.");
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        PagoCxPDialog dlg = new PagoCxPDialog(owner, token, cxp, nombreProveedor(cxp.getIdOrden()));
        dlg.setVisible(true);
        if (dlg.fueRegistrado()) {
            cargar();
            labelMensaje.setText(dlg.getMensajeResultado());
        }
    }

    // ── Renderers ────────────────────────────────────────────────────────────

    /** Fecha de vencimiento coloreada: rojo si vencida, ámbar si ≤7 días, gris si normal. */
    private class VenceRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            Component c = super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
            Color color = GalaxTheme.TEXTO_SECUNDARIO;
            if (fila < cxpsFiltradas.size()) {
                CuentaPorPagar cxp = cxpsFiltradas.get(fila);
                if (!CuentaPorPagar.PAGADA.equals(cxp.getEstado()) && cxp.getFechaVencimiento() != null) {
                    long dias = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), cxp.getFechaVencimiento());
                    if (dias < 0) color = GalaxTheme.ACCION_PRIMARIA;
                    else if (dias <= 7) color = BADGE_PARCIAL_FG;
                }
            }
            c.setForeground(color);
            return c;
        }
    }

    /** Badge de estado con la paleta exacta del mockup. */
    private class EstadoRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            String estado = String.valueOf(v);
            Color bg, fg;
            switch (estado) {
                case CuentaPorPagar.PAGADA:  bg = BADGE_PAGADA_BG;  fg = BADGE_PAGADA_FG;  break;
                case CuentaPorPagar.PARCIAL: bg = BADGE_PARCIAL_BG; fg = BADGE_PARCIAL_FG; break;
                default:
                    boolean vencida = fila < cxpsFiltradas.size()
                        && cxpsFiltradas.get(fila).getFechaVencimiento() != null
                        && cxpsFiltradas.get(fila).getFechaVencimiento().isBefore(LocalDate.now());
                    bg = vencida ? BADGE_VENCIDO_BG : GRIS_BG;
                    fg = vencida ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_SECUNDARIO;
            }
            String etiqueta = CuentaPorPagar.PAGADA.equals(estado) ? "Pagada"
                : CuentaPorPagar.PARCIAL.equals(estado) ? "Parcial"
                : (bg == BADGE_VENCIDO_BG ? "Vencido" : "Pendiente");
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            wrap.add(Componentes.pill(etiqueta, fg, bg));
            return wrap;
        }
    }
}

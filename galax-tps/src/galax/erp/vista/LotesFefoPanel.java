package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.dominio.Lote;
import galax.erp.dominio.Producto;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LotesFefoPanel — pestaña "Lotes / FEFO" del módulo Inventario (RF-INV-01, Must).
 * Espejo de galax_control_lotes_fefo.html. Muestra los lotes ordenados por
 * fecha de vencimiento (FEFO: primero en vencer, primero en salir), resaltando en
 * ámbar los que vencen en ≤ 30 días y en rojo los ya vencidos.
 *
 * Coherente con el bloqueo FEFO del POS: la venta sólo despacha lotes vendibles
 * (LoteDAO.listarVendiblesFEFO), por lo que aquí los lotes en rojo son justo los que
 * el POS rechaza. Los lotes nuevos nacen únicamente en Compras › Recepción (el stock
 * solo entra por recepción de OC).
 */
public class LotesFefoPanel extends JPanel {

    private final String token;
    private static final int DIAS_ALERTA = 30;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;
    private JLabel kpiTotal, kpiAlerta, kpiVencidos;
    private JCheckBox chkSoloAlertas;
    private JTextField campoBusqueda;
    private JComboBox<String> cboEstado;
    // Cache en memoria para filtrar en vivo sin volver a consultar la BD.
    private final List<Lote> lotesActuales = new ArrayList<>();
    private final Map<Integer, String> nombres = new HashMap<>();

    public LotesFefoPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 13));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        JPanel norte = new JPanel(new BorderLayout(0, 13));
        norte.setOpaque(false);
        norte.add(construirBarra(), BorderLayout.NORTH);
        norte.add(construirPanelKpis(), BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        add(construirPanelTabla(), BorderLayout.CENTER);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(labelMensaje, BorderLayout.SOUTH);

        // Refresco en tiempo real: al volver a esta pestaña se recargan los lotes
        // (una recepción en Compras crea lotes nuevos que deben verse sin relogin).
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) cargarLotes();
        });
        cargarLotes();
    }

    // ── Construcción ─────────────────────────────────────────────────────────

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Control de lotes — FEFO");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titulo, BorderLayout.WEST);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.setOpaque(false);

        campoBusqueda = new JTextField(16);
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText", "Buscar por producto o N.° lote…");
        campoBusqueda.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { aplicarFiltros(); }
            public void removeUpdate(DocumentEvent e) { aplicarFiltros(); }
            public void changedUpdate(DocumentEvent e) { aplicarFiltros(); }
        });

        cboEstado = new JComboBox<>(new String[]{"Todos", "Activo", "Agotado", "Vencido"});
        cboEstado.setFont(GalaxTheme.FUENTE_BODY);
        cboEstado.addActionListener(e -> aplicarFiltros());

        chkSoloAlertas = new JCheckBox("Solo alertas ≤ 30 días");
        chkSoloAlertas.setFont(GalaxTheme.FUENTE_BODY);
        chkSoloAlertas.setOpaque(false);
        chkSoloAlertas.addActionListener(e -> aplicarFiltros());

        JButton btnRef = GalaxTheme.botonSecundario("Refrescar");
        btnRef.addActionListener(e -> cargarLotes());

        acciones.add(campoBusqueda);
        acciones.add(cboEstado);
        acciones.add(chkSoloAlertas);
        acciones.add(btnRef);
        barra.add(acciones, BorderLayout.EAST);
        return barra;
    }

    private JPanel construirPanelKpis() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 12, 0));
        panel.setOpaque(false);
        kpiTotal    = new JLabel("—");
        kpiAlerta   = new JLabel("—");
        kpiVencidos = new JLabel("—");
        panel.add(kpiCard("Lotes activos", kpiTotal,    Tono.NEUTRO));
        panel.add(kpiCard("Alertas ≤ 30d", kpiAlerta,   Tono.ADVERTENCIA));
        panel.add(kpiCard("Vencidos",      kpiVencidos, Tono.CRITICO));
        return panel;
    }

    /** KPI compacto con barra lateral de color (mismo lenguaje que Componentes.kpiCard). */
    private JPanel kpiCard(String titulo, JLabel valorLbl, Tono tono) {
        final Color color;
        switch (tono) {
            case ADVERTENCIA: color = GalaxTheme.ADVERTENCIA; break;
            case CRITICO:     color = GalaxTheme.ACCION_CRITICA; break;
            default:          color = GalaxTheme.TEXTO_TERCIARIO;
        }
        JPanel card = new JPanel(new BorderLayout(0, 4)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(GalaxTheme.BORDE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(color);
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(12, 18, 12, 18));
        JLabel tit = new JLabel(titulo);
        tit.setFont(GalaxTheme.FUENTE_CAPTION);
        tit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        valorLbl.setFont(new Font("Segoe UI", Font.BOLD, 26));
        valorLbl.setForeground(tono == Tono.CRITICO ? GalaxTheme.ACCION_CRITICA : GalaxTheme.TEXTO_PRINCIPAL);
        card.add(tit, BorderLayout.NORTH);
        card.add(valorLbl, BorderLayout.CENTER);
        return card;
    }

    private JComponent construirPanelTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"Producto", "N.° Lote", "Recepción", "Vencimiento", "Stock", "Costo/u.", "Estado", "Alerta"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {200, 130, 100, 100, 55, 85, 80, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        // Colorea la fila según la alerta (rojo = vencido, ámbar = próximo).
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object value, boolean selected, boolean focused, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, value, selected, focused, row, col);
                if (!selected) {
                    String alerta = (String) modeloTabla.getValueAt(row, 7);
                    if ("VENCIDO".equals(alerta))      c.setBackground(new Color(0xFBEDED));
                    else if ("PRÓXIMO".equals(alerta)) c.setBackground(new Color(0xFBF1DF));
                    else                               c.setBackground(GalaxTheme.FONDO_PANEL);
                }
                return c;
            }
        };
        for (int i = 0; i < modeloTabla.getColumnCount(); i++)
            tabla.getColumnModel().getColumn(i).setCellRenderer(renderer);

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    /** Recarga los lotes desde la BD y refresca el catálogo de nombres; luego filtra. */
    private void cargarLotes() {
        nombres.clear();
        for (Producto p : InventarioController.listarProductos(token))
            nombres.put(p.getId(), p.getNombre());
        lotesActuales.clear();
        lotesActuales.addAll(InventarioController.listarTodosLotes(token));
        aplicarFiltros();
    }

    /** Aplica en memoria búsqueda + filtro de estado + alertas sobre {@link #lotesActuales}. */
    private void aplicarFiltros() {
        String q = campoBusqueda == null ? "" : campoBusqueda.getText().trim().toLowerCase();
        String estadoSel = cboEstado == null ? "Todos" : (String) cboEstado.getSelectedItem();
        boolean soloAlertas = chkSoloAlertas != null && chkSoloAlertas.isSelected();

        modeloTabla.setRowCount(0);
        LocalDate hoy = LocalDate.now();
        int cTotal = 0, cAlerta = 0, cVencidos = 0, mostrados = 0;
        for (Lote l : lotesActuales) {
            String alerta = "";
            long dias = hoy.until(l.getFechaVencimiento(), ChronoUnit.DAYS);
            if (dias < 0)                 alerta = "VENCIDO";
            else if (dias <= DIAS_ALERTA) alerta = "PRÓXIMO";
            // KPIs sobre el universo completo (no sobre el filtro visible).
            cTotal++;
            if ("VENCIDO".equals(alerta)) cVencidos++;
            else if ("PRÓXIMO".equals(alerta)) cAlerta++;

            if (soloAlertas && alerta.isEmpty()) continue;
            boolean pasaEstado;
            if ("Todos".equals(estadoSel)) pasaEstado = true;
            else if ("Vencido".equals(estadoSel))
                pasaEstado = "VENCIDO".equalsIgnoreCase(l.getEstado()) || "VENCIDO".equals(alerta);
            else pasaEstado = estadoSel != null && estadoSel.equalsIgnoreCase(l.getEstado());
            if (!pasaEstado) continue;

            String nombre = nombres.getOrDefault(l.getIdProducto(), "Producto " + l.getIdProducto());
            if (!q.isEmpty()
                && !nombre.toLowerCase().contains(q)
                && !(l.getNumeroLote() != null && l.getNumeroLote().toLowerCase().contains(q))) continue;

            mostrados++;
            modeloTabla.addRow(new Object[]{
                nombre,
                l.getNumeroLote(),
                l.getFechaIngreso() != null ? l.getFechaIngreso().format(FMT) : "—",
                l.getFechaVencimiento().format(FMT),
                l.getStockLote(), Fmt.soles(l.getCostoUnitario()),
                l.getEstado(), alerta
            });
        }
        kpiTotal.setText(String.valueOf(cTotal));
        kpiAlerta.setText(String.valueOf(cAlerta));
        kpiVencidos.setText(String.valueOf(cVencidos));

        boolean filtrando = !q.isEmpty() || soloAlertas || (estadoSel != null && !"Todos".equals(estadoSel));
        if (filtrando)
            mostrarInfo("Mostrando " + mostrados + " de " + cTotal + " lote(s)");
        else if (cVencidos > 0 || cAlerta > 0)
            mostrarAdvertencia(cVencidos + " vencido(s) · " + cAlerta + " próximo(s) a vencer");
        else
            mostrarInfo("Lotes cargados: " + cTotal);
    }

    private void mostrarInfo(String msg) {
        labelMensaje.setIcon(null);
        labelMensaje.setText(msg);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
    }
    private void mostrarAdvertencia(String msg) {
        labelMensaje.setIcon(galax.util.Iconos.icono("alerta", 13, new Color(0x9A6A1B)));
        labelMensaje.setIconTextGap(6);
        labelMensaje.setText(msg);
        labelMensaje.setForeground(new Color(0x9A6A1B));
    }
}

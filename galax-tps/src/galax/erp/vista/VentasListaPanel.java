package galax.erp.vista;

import galax.erp.controlador.VentasConsultaController;
import galax.erp.persistencia.dao.VentaDAO.FilaVenta;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * VentasListaPanel — pestaña "Ventas" del módulo (solo lectura para Administrador y
 * Gerente; quien las ejecuta es el cajero en el POS). No tiene mockup propio: refleja
 * el lenguaje visual de las otras listas. Las ventas que tuvieron una devolución o un
 * cambio se etiquetan en la columna Tipo. Se filtra por Hoy / Semana / Mes.
 */
public class VentasListaPanel extends JPanel {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final String token;
    private String rango = VentasConsultaController.MES;
    private final JToggleButton[] botones = new JToggleButton[3];

    private JComboBox<String> comboTipo;
    private List<FilaVenta> todos = new ArrayList<>();
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel lblPie;

    public VentasListaPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirControles(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        lblPie = new JLabel(" ");
        lblPie.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(lblPie, BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirControles() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Ventas registradas");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titulo, BorderLayout.WEST);

        JPanel seg = new JPanel(new GridLayout(1, 3, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setPreferredSize(new Dimension(210, 30));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Hoy", "Semana", "Mes"};
        String[] vals = {VentasConsultaController.DIA, VentasConsultaController.SEMANA, VentasConsultaController.MES};
        for (int i = 0; i < 3; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_CAPTION);
            b.setBorder(new EmptyBorder(5, 0, 5, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(rango));
            b.addActionListener(e -> { rango = val; for (JToggleButton t : botones) estiloToggle(t, t.isSelected()); cargar(); });
            g.add(b);
            botones[i] = b;
            if (val.equals(rango)) b.setSelected(true);
            seg.add(b);
        }
        comboTipo = new JComboBox<>(new String[]{"Todos", "Venta", "Devolución", "Cambio"});
        comboTipo.setFont(GalaxTheme.FUENTE_BODY);
        comboTipo.addActionListener(e -> aplicarFiltro());
        JLabel lblTipo = new JLabel("Tipo:");
        lblTipo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTipo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.setIcon(Iconos.gris("exportar", 13));
        btnExportar.setIconTextGap(6);
        btnExportar.addActionListener(e -> exportar());

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        derecha.add(lblTipo);
        derecha.add(comboTipo);
        derecha.add(seg);
        derecha.add(btnExportar);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private void estiloToggle(JToggleButton b, boolean sel) {
        b.setBackground(sel ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.FONDO_PANEL);
        b.setForeground(sel ? GalaxTheme.TEXTO_INVERSO : GalaxTheme.ACCION_SECUNDARIA);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"Comprobante", "Fecha / hora", "Cliente", "Método", "Total", "Tipo", "Cajero"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {110, 130, 180, 80, 90, 100, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(4).setCellRenderer(der);
        tabla.getColumnModel().getColumn(5).setCellRenderer(new TipoRenderer());

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        todos = VentasConsultaController.listarVentas(token, rango);
        aplicarFiltro();
    }

    /** Filtra en memoria por el tipo seleccionado (Venta / Devolución / Cambio / Todos). */
    private void aplicarFiltro() {
        String tipoSel = comboTipo == null ? "Todos" : (String) comboTipo.getSelectedItem();
        modelo.setRowCount(0);
        int mostradas = 0;
        for (FilaVenta v : todos) {
            if (!coincideTipo(v.tipo, tipoSel)) continue;
            mostradas++;
            modelo.addRow(new Object[]{
                v.correlativo == null ? "—" : v.correlativo,
                v.fechaHora.format(F),
                v.cliente == null ? "—" : v.cliente,
                metodoBonito(v.metodoPago),
                Fmt.soles(v.total),
                v.tipo,
                v.cajero});
        }
        lblPie.setText(mostradas + " de " + todos.size()
            + " venta(s) en el rango  ·  las devoluciones y cambios van etiquetados");
    }

    // ── Exportar: tres tablas (Día / Semana / Mes), cada una con todos los tipos ──
    private void exportar() {
        String[] cols = {"Comprobante", "Fecha / hora", "Cliente", "Método", "Total", "Tipo", "Cajero"};
        Doc doc = new Doc("Ventas registradas");
        agregarTablaRango(doc, "Día",    VentasConsultaController.DIA,    cols);
        agregarTablaRango(doc, "Semana", VentasConsultaController.SEMANA, cols);
        agregarTablaRango(doc, "Mes",    VentasConsultaController.MES,    cols);
        ExportadorErp.exportarDesde(this, "ventas_registradas", doc);
    }

    private void agregarTablaRango(Doc doc, String etiqueta, String rango, String[] cols) {
        List<FilaVenta> ventas = VentasConsultaController.listarVentas(token, rango);
        List<String[]> filas = new ArrayList<>();
        for (FilaVenta v : ventas)
            filas.add(new String[]{
                v.correlativo == null ? "—" : v.correlativo,
                v.fechaHora.format(F),
                v.cliente == null ? "—" : v.cliente,
                metodoBonito(v.metodoPago),
                Fmt.soles(v.total),
                tipoBonito(v.tipo),
                v.cajero});
        doc.seccion(etiqueta + " (" + ventas.size() + " operación" + (ventas.size() == 1 ? "" : "es") + ")");
        doc.tabla(cols, filas);
    }

    private static String tipoBonito(String tipo) {
        if ("DEVOLUCION".equals(tipo)) return "Devolución";
        if ("CAMBIO".equals(tipo))     return "Cambio";
        return "Venta";
    }

    private static boolean coincideTipo(String tipo, String sel) {
        if (sel == null || "Todos".equals(sel)) return true;
        switch (sel) {
            case "Venta":      return "VENTA".equals(tipo);
            case "Devolución": return "DEVOLUCION".equals(tipo);
            case "Cambio":     return "CAMBIO".equals(tipo);
            default:           return true;
        }
    }

    private static String metodoBonito(String m) {
        if (m == null) return "—";
        return m.charAt(0) + m.substring(1).toLowerCase();
    }

    /** Renderer del badge de tipo (Venta / Devolución / Cambio). */
    private static class TipoRenderer implements javax.swing.table.TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                                                                 boolean foco, int row, int col) {
            String tipo = String.valueOf(val);
            String texto; Color fg, bg;
            switch (tipo) {
                case "DEVOLUCION": texto = "Devolución"; fg = new Color(0x9B,0x2C,0x2C); bg = new Color(0xFB,0xED,0xED); break;
                case "CAMBIO":     texto = "Cambio";     fg = new Color(0x1B,0x6C,0xA8); bg = new Color(0xE8,0xF1,0xF8); break;
                default:           texto = "Venta";      fg = new Color(0x6C,0x75,0x7D); bg = new Color(0xF1,0xF2,0xF4); break;
            }
            return Componentes.celdaPill(t, sel, texto, fg, bg);
        }
    }
}

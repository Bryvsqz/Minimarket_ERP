package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.EstadoResultados;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * EstadoResultadosPanel — pestaña "Estado de resultados" del módulo Finanzas
 * (Must RF-FIN-01), espejo 1:1 de galax_estado_resultados_margen.html: ventas
 * netas − CMV = margen bruto; − gastos operativos = resultado del período, más
 * el margen por categoría (vista vw_margen_item, solo ventas COBRADAS) con
 * botón Exportar y filas de categoría DESPLEGABLES (clic para ver el detalle
 * por producto).
 */
public class EstadoResultadosPanel extends JPanel {

    private static final Color VERDE_BG = new Color(0xE6, 0xF2, 0xEB);
    private static final Color VERDE_FG = new Color(0x1F, 0x6B, 0x3B);
    private static final Color GRIS_BG  = new Color(0xF1, 0xF2, 0xF4);

    /** Tipo de fila de la tabla desplegable. */
    private enum Tipo { CATEGORIA, PRODUCTO }

    /** Fila visible: si es CATEGORIA guarda si está expandida; si es PRODUCTO, a qué categoría pertenece. */
    private static final class FilaMargen {
        final Tipo tipo;
        final String categoria;
        boolean expandida;
        FilaMargen(Tipo tipo, String categoria) { this.tipo = tipo; this.categoria = categoria; }
    }

    private final String token;

    private JLabel lblVentasNetas, lblCMV, lblMargenBruto, lblPctMargen;
    private JLabel lblGastosOp, lblResultado;
    private DefaultTableModel modeloResultados;
    private JTable tabla;
    private PeriodoSelector selector;

    /** Filas visibles, alineadas 1:1 con las filas del modelo (categorías + hijos expandidos). */
    private final List<FilaMargen> filas = new ArrayList<>();
    /** Caché de detalle por producto, evita recargar la BD al colapsar/expandir. */
    private final Map<String, List<Object[]>> cacheProductos = new HashMap<>();
    private String categoriaMayor, categoriaMenor;
    private String periodoActual;

    public EstadoResultadosPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);

        refrescar(selector.periodo());
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Estado de resultados");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        der.add(selector);
        der.add(btnExportar);

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirCuerpo() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        // Resumen del estado de resultados (filas con separadores)
        JPanel resumen = new JPanel(new BorderLayout());
        resumen.setBackground(GalaxTheme.FONDO_PANEL);
        resumen.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 16, 12, 16)));
        resumen.add(crearFilas(), BorderLayout.CENTER);
        p.add(resumen, BorderLayout.NORTH);

        // Tabla de margen por categoría (desplegable)
        JPanel tablaPanel = new JPanel(new BorderLayout(0, 6));
        tablaPanel.setOpaque(false);

        JLabel tit = new JLabel("Margen por categoría");
        tit.setFont(GalaxTheme.FUENTE_CAPTION);
        tit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tablaPanel.add(tit, BorderLayout.NORTH);

        modeloResultados = new DefaultTableModel(
            new String[]{"Categoría", "Ventas netas", "Margen", "%", ""}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloResultados);
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(180);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(110);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(70);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(70);
        alinearDerecha(tabla, 1); alinearDerecha(tabla, 2); alinearDerecha(tabla, 3);
        tabla.getColumnModel().getColumn(0).setCellRenderer(new CategoriaRenderer());
        tabla.getColumnModel().getColumn(4).setCellRenderer(new BadgeRenderer());

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila >= 0 && fila < filas.size() && filas.get(fila).tipo == Tipo.CATEGORIA)
                    alternar(fila);
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        tablaPanel.add(sp, BorderLayout.CENTER);

        JLabel nota = new JLabel("Margen = ventas netas − costo a costo promedio (vista vw_margen_item, solo ventas "
            + "COBRADAS). Expande una categoría para el detalle por producto.");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        tablaPanel.add(nota, BorderLayout.SOUTH);

        p.add(tablaPanel, BorderLayout.CENTER);
        return p;
    }

    private JPanel crearFilas() {
        JPanel contenedor = new JPanel();
        contenedor.setOpaque(false);
        contenedor.setLayout(new BoxLayout(contenedor, BoxLayout.Y_AXIS));

        lblVentasNetas = new JLabel("—");
        lblCMV         = new JLabel("—");
        lblMargenBruto = new JLabel("—");
        lblPctMargen   = new JLabel("");
        lblGastosOp    = new JLabel("—");
        lblResultado   = new JLabel("—");

        contenedor.add(fila("Ventas netas", lblVentasNetas, null, false, false));
        contenedor.add(separador());
        contenedor.add(fila("(−) Costo de mercadería vendida", lblCMV, null, false, true));
        contenedor.add(separador());
        contenedor.add(fila("Margen bruto", lblMargenBruto, lblPctMargen, true, false));
        contenedor.add(separador());
        contenedor.add(fila("(−) Gastos operativos", lblGastosOp, null, false, true));
        contenedor.add(separador());
        contenedor.add(fila("Resultado del período", lblResultado, null, true, false));
        return contenedor;
    }

    private JPanel fila(String etiqueta, JLabel valor, JLabel badge,
                        boolean negrita, boolean apagado) {
        JPanel f = new JPanel(new BorderLayout());
        f.setOpaque(false);
        f.setBorder(new EmptyBorder(6, 0, 6, 0));

        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        lbl.setForeground(apagado ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.TEXTO_PRINCIPAL);
        f.add(lbl, BorderLayout.WEST);

        valor.setFont(negrita ? GalaxTheme.FUENTE_BODY_BOLD : GalaxTheme.FUENTE_BODY);
        valor.setForeground(apagado ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        if (badge != null) {
            badge.setFont(GalaxTheme.FUENTE_CAPTION);
            badge.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            der.add(badge);
        }
        der.add(valor);
        f.add(der, BorderLayout.EAST);
        return f;
    }

    private JSeparator separador() {
        JSeparator s = new JSeparator();
        s.setForeground(GalaxTheme.BORDE_SUTIL);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return s;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        periodoActual = periodo;
        SwingWorker<EstadoResultados, Void> worker = new SwingWorker<>() {
            @Override protected EstadoResultados doInBackground() {
                return FinanzasController.obtenerEstadoResultados(token, periodo);
            }
            @Override protected void done() {
                try { pintar(get()); } catch (Exception ignored) { }
            }
        };
        worker.execute();
    }

    private void pintar(EstadoResultados er) {
        if (er == null) { lblVentasNetas.setText("Error"); return; }
        lblVentasNetas.setText(Fmt.soles(er.ventasNetas));
        lblCMV.setText(Fmt.soles(er.costo));
        lblMargenBruto.setText(Fmt.soles(er.margenBruto));
        lblPctMargen.setText(er.pctMargen() + "%");
        lblGastosOp.setText(Fmt.soles(er.gastos));
        lblResultado.setText(Fmt.soles(er.resultado));
        lblResultado.setForeground(er.resultado.signum() >= 0
            ? GalaxTheme.EXITO : GalaxTheme.ACCION_PRIMARIA);

        filas.clear();
        cacheProductos.clear();
        modeloResultados.setRowCount(0);

        // % propio de cada categoría (margen / venta neta de ESA categoría), para
        // el ranking "mayor"/"menor" y la columna % (el mockup no lo divide entre
        // el total del período).
        BigDecimal mejorPct = null, peorPct = null;
        categoriaMayor = null; categoriaMenor = null;
        for (Object[] c : er.porCategoria) {
            BigDecimal pct = pctDe((BigDecimal) c[1], (BigDecimal) c[3]);
            if (mejorPct == null || pct.compareTo(mejorPct) > 0) { mejorPct = pct; categoriaMayor = (String) c[0]; }
            if (peorPct == null || pct.compareTo(peorPct) < 0)  { peorPct  = pct; categoriaMenor = (String) c[0]; }
        }

        for (Object[] c : er.porCategoria) {
            String cat = (String) c[0];
            BigDecimal vn = (BigDecimal) c[1];
            BigDecimal mb = (BigDecimal) c[3];
            modeloResultados.addRow(new Object[]{cat, Fmt.dec(vn), Fmt.dec(mb), pctDe(vn, mb) + "%", ""});
            filas.add(new FilaMargen(Tipo.CATEGORIA, cat));
        }
    }

    private static BigDecimal pctDe(BigDecimal ventaNeta, BigDecimal margenBruto) {
        return ventaNeta.signum() == 0 ? BigDecimal.ZERO
            : margenBruto.multiply(BigDecimal.valueOf(100)).divide(ventaNeta, 1, RoundingMode.HALF_UP);
    }

    /** Expande o colapsa el detalle por producto de una fila de categoría. */
    private void alternar(int fila) {
        FilaMargen f = filas.get(fila);
        if (f.expandida) colapsar(fila);
        else expandir(fila, f);
    }

    private void expandir(int fila, FilaMargen f) {
        f.expandida = true;
        List<Object[]> productos = cacheProductos.computeIfAbsent(f.categoria,
            cat -> FinanzasController.margenPorProducto(token, periodoActual, cat));
        for (int i = 0; i < productos.size(); i++) {
            Object[] pr = productos.get(i);
            BigDecimal vn = (BigDecimal) pr[1];
            BigDecimal mb = (BigDecimal) pr[3];
            modeloResultados.insertRow(fila + 1 + i,
                new Object[]{pr[0], Fmt.dec(vn), Fmt.dec(mb), pctDe(vn, mb) + "%", ""});
            filas.add(fila + 1 + i, new FilaMargen(Tipo.PRODUCTO, f.categoria));
        }
    }

    private void colapsar(int fila) {
        FilaMargen f = filas.get(fila);
        f.expandida = false;
        while (fila + 1 < filas.size() && filas.get(fila + 1).tipo == Tipo.PRODUCTO) {
            modeloResultados.removeRow(fila + 1);
            filas.remove(fila + 1);
        }
    }

    private static void alinearDerecha(JTable tabla, int col) {
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(col).setCellRenderer(r);
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = periodoActual;
        Doc doc = new Doc("Estado de resultados")
            .meta("Período", periodo)
            .meta("Generado por", galax.erp.seguridad.GestorSesion.getUsuario(token).getUsuario())
            .par("Ventas netas", lblVentasNetas.getText())
            .par("(−) Costo de mercadería vendida", lblCMV.getText())
            .par("Margen bruto", lblMargenBruto.getText() + "  (" + lblPctMargen.getText() + ")")
            .par("(−) Gastos operativos", lblGastosOp.getText())
            .par("Resultado del período", lblResultado.getText())
            .seccion("Margen por categoría")
            .tabla(new String[]{"Categoría", "Ventas netas", "Margen", "%"}, filasParaExporte());
        ExportadorErp.exportarDesde(this, "estado_resultados_" + periodo, doc);
    }

    private List<String[]> filasParaExporte() {
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i < modeloResultados.getRowCount(); i++) {
            out.add(new String[]{
                String.valueOf(modeloResultados.getValueAt(i, 0)),
                String.valueOf(modeloResultados.getValueAt(i, 1)),
                String.valueOf(modeloResultados.getValueAt(i, 2)),
                String.valueOf(modeloResultados.getValueAt(i, 3))
            });
        }
        return out;
    }

    // ── Renderers ────────────────────────────────────────────────────────────

    /** Columna Categoría: chevron de expandir/colapsar (Feather, no glifo de texto)
     *  + ícono de la categoría; hijos indentados en gris. */
    private class CategoriaRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            Component c = super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
            if (fila >= filas.size()) return c;
            FilaMargen f = filas.get(fila);
            if (f.tipo == Tipo.CATEGORIA) {
                setText(String.valueOf(v));
                setIcon(new IconoDoble(
                    Iconos.icono(f.expandida ? "chevron-down" : "chevron", 12, GalaxTheme.TEXTO_TERCIARIO),
                    Iconos.iconoCategoria(f.categoria, 14, GalaxTheme.TEXTO_SECUNDARIO), 5));
                setIconTextGap(6);
                setFont(GalaxTheme.FUENTE_BODY);
                setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                setCursor(new Cursor(Cursor.HAND_CURSOR));
            } else {
                setText("      " + v);
                setIcon(null);
                setFont(GalaxTheme.FUENTE_CAPTION);
                setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                setCursor(Cursor.getDefaultCursor());
            }
            return c;
        }
    }

    /** Dos íconos en línea (chevron + categoría) para el único slot de ícono del JLabel. */
    private static final class IconoDoble implements Icon {
        private final Icon a, b;
        private final int gap;
        IconoDoble(Icon a, Icon b, int gap) { this.a = a; this.b = b; this.gap = gap; }
        @Override public int getIconWidth()  { return a.getIconWidth() + gap + b.getIconWidth(); }
        @Override public int getIconHeight() { return Math.max(a.getIconHeight(), b.getIconHeight()); }
        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            int alto = getIconHeight();
            a.paintIcon(c, g, x, y + (alto - a.getIconHeight()) / 2);
            b.paintIcon(c, g, x + a.getIconWidth() + gap, y + (alto - b.getIconHeight()) / 2);
        }
    }

    /** Badge "mayor"/"menor" solo en la categoría de mejor/peor % (como el mockup). */
    private class BadgeRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 6));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            if (fila < filas.size() && filas.get(fila).tipo == Tipo.CATEGORIA) {
                String cat = filas.get(fila).categoria;
                if (cat.equals(categoriaMayor))
                    wrap.add(Componentes.pill("mayor", VERDE_FG, VERDE_BG));
                else if (cat.equals(categoriaMenor) && !cat.equals(categoriaMayor))
                    wrap.add(Componentes.pill("menor", GalaxTheme.TEXTO_SECUNDARIO, GRIS_BG));
            }
            return wrap;
        }
    }
}

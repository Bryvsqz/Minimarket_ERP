package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.EstadoResultados;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * EstadoResultadosPanel — pestaña "Estado de resultados" del módulo Finanzas
 * (Must RF-FIN-01), espejo de galax_estado_resultados_margen.html. Panel in-shell
 * (antes tab interno del JFrame FinanzasView): ventas netas − CMV = margen bruto;
 * − gastos operativos = resultado del período, más el margen por categoría
 * (vista vw_margen_item, solo ventas COBRADAS).
 */
public class EstadoResultadosPanel extends JPanel {

    private final String token;

    private JLabel lblVentasNetas, lblCMV, lblMargenBruto, lblPctMargen;
    private JLabel lblGastosOp, lblResultado;
    private DefaultTableModel modeloResultados;
    private PeriodoSelector selector;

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
        selector = new PeriodoSelector(this::refrescar);
        barra.add(titulo, BorderLayout.WEST);
        barra.add(selector, BorderLayout.EAST);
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
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(180);
        for (int i = 1; i <= 3; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(130);
        alinearDerecha(tabla, 1); alinearDerecha(tabla, 2); alinearDerecha(tabla, 3);

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        tablaPanel.add(sp, BorderLayout.CENTER);

        JLabel nota = new JLabel("Margen = ventas netas − costo a costo promedio (vista vw_margen_item, solo ventas COBRADAS).");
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

        modeloResultados.setRowCount(0);
        BigDecimal ventasTotales = er.ventasNetas;
        for (Object[] fila : er.porCategoria) {
            String cat    = (String) fila[0];
            BigDecimal vn = (BigDecimal) fila[1];
            BigDecimal mb = (BigDecimal) fila[3];
            BigDecimal pct = ventasTotales.signum() == 0 ? BigDecimal.ZERO :
                mb.multiply(BigDecimal.valueOf(100)).divide(ventasTotales, 1, RoundingMode.HALF_UP);
            modeloResultados.addRow(new Object[]{cat, Fmt.dec(vn), Fmt.dec(mb), pct + "%"});
        }
    }

    private static void alinearDerecha(JTable tabla, int col) {
        javax.swing.table.DefaultTableCellRenderer r =
            new javax.swing.table.DefaultTableCellRenderer();
        r.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(col).setCellRenderer(r);
    }
}

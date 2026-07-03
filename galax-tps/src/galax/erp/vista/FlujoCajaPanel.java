package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.FlujoCaja;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * FlujoCajaPanel — pestaña "Flujo de caja" del módulo Finanzas (Could RF-FIN-03),
 * espejo de galax_flujo_caja.html. Panel in-shell (antes tab interno del JFrame
 * FinanzasView): ingresos por ventas cobradas vs. egresos por pagos de CxP y
 * gastos operativos, desglosados por método (efectivo / digital-transferencia).
 */
public class FlujoCajaPanel extends JPanel {

    private final String token;

    private JLabel lblIngresos, lblEgresos, lblSaldo;
    private DefaultTableModel modeloFlujo;
    private PeriodoSelector selector;

    public FlujoCajaPanel(String token) {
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
        JLabel titulo = new JLabel("Flujo de caja");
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

        lblIngresos = new JLabel("—");
        lblEgresos  = new JLabel("—");
        lblSaldo    = new JLabel("—");

        JPanel kpis = new JPanel(new GridLayout(1, 3, 10, 0));
        kpis.setOpaque(false);
        kpis.add(kpiFlujo("Ingresos",   lblIngresos, GalaxTheme.EXITO,           false));
        kpis.add(kpiFlujo("Egresos",    lblEgresos,  GalaxTheme.ACCION_PRIMARIA, false));
        kpis.add(kpiFlujo("Saldo neto", lblSaldo,    GalaxTheme.ACCION_PRIMARIA, true));
        p.add(kpis, BorderLayout.NORTH);

        modeloFlujo = new DefaultTableModel(
            new String[]{"Concepto", "Efectivo (S/)", "Digital/Transf. (S/)", "Total (S/)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloFlujo);
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(280);
        for (int i = 1; i <= 3; i++) {
            tabla.getColumnModel().getColumn(i).setPreferredWidth(150);
            javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
            der.setHorizontalAlignment(SwingConstants.RIGHT);
            tabla.getColumnModel().getColumn(i).setCellRenderer(der);
        }

        JPanel tablaPanel = new JPanel(new BorderLayout(0, 6));
        tablaPanel.setOpaque(false);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        tablaPanel.add(sp, BorderLayout.CENTER);

        JLabel nota = new JLabel("Datos tomados automáticamente de ventas COBRADAS, pagos CxP y gastos del período.");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        tablaPanel.add(nota, BorderLayout.SOUTH);

        p.add(tablaPanel, BorderLayout.CENTER);
        return p;
    }

    private JPanel kpiFlujo(String titulo, JLabel valorLabel, Color color, boolean fondo) {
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

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<FlujoCaja, Void> worker = new SwingWorker<>() {
            @Override protected FlujoCaja doInBackground() {
                return FinanzasController.obtenerFlujoCaja(token, periodo);
            }
            @Override protected void done() {
                try { pintar(get()); } catch (Exception ignored) { }
            }
        };
        worker.execute();
    }

    private void pintar(FlujoCaja fc) {
        if (fc == null) { lblIngresos.setText("Error"); return; }
        lblIngresos.setText(Fmt.soles(fc.totalIngresos()));
        lblEgresos .setText(Fmt.soles(fc.totalEgresos()));
        BigDecimal saldo = fc.saldoNeto();
        lblSaldo.setText(Fmt.soles(saldo));
        lblSaldo.setForeground(saldo.signum() >= 0 ? GalaxTheme.EXITO : GalaxTheme.ACCION_PRIMARIA);

        modeloFlujo.setRowCount(0);
        modeloFlujo.addRow(new Object[]{
            "Ingresos por ventas",
            "+" + Fmt.dec(fc.ingresosEfectivo),
            "+" + Fmt.dec(fc.ingresosDigital),
            "+" + Fmt.dec(fc.totalIngresos())
        });
        modeloFlujo.addRow(new Object[]{
            "Egresos por compras (pagos CxP)",
            "−" + Fmt.dec(fc.egresosComprasEfectivo),
            "−" + Fmt.dec(fc.egresosComprasTransferencia),
            "−" + Fmt.dec(fc.totalEgresosCompras())
        });
        // Los gastos no desglosan método en la BD: se muestran solo en el total.
        modeloFlujo.addRow(new Object[]{
            "Egresos por gastos operativos",
            "—",
            "—",
            "−" + Fmt.dec(fc.egresosGastos)
        });
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        List<String[]> filas = new java.util.ArrayList<>();
        for (int i = 0; i < modeloFlujo.getRowCount(); i++)
            filas.add(new String[]{
                String.valueOf(modeloFlujo.getValueAt(i, 0)), String.valueOf(modeloFlujo.getValueAt(i, 1)),
                String.valueOf(modeloFlujo.getValueAt(i, 2)), String.valueOf(modeloFlujo.getValueAt(i, 3))
            });
        Doc doc = new Doc("Flujo de caja")
            .meta("Período", periodo)
            .par("Ingresos", lblIngresos.getText())
            .par("Egresos", lblEgresos.getText())
            .par("Saldo neto", lblSaldo.getText())
            .seccion("Detalle por concepto")
            .tabla(new String[]{"Concepto", "Efectivo (S/)", "Digital/Transf. (S/)", "Total (S/)"}, filas);
        ExportadorErp.exportarDesde(this, "flujo_caja_" + periodo, doc);
    }
}

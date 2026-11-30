package galax.erp.vista;

import galax.erp.controlador.FacturacionController;
import galax.erp.dominio.ComprobanteElectronico;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * ComprobantesPanel — pestaña "Comprobantes" del módulo Finanzas: consulta de las
 * boletas/facturas electrónicas emitidas por el POS (tabla comprobante_electronico).
 * Panel in-shell, mismo patrón que Gastos: barra (período + estado + exportar),
 * KPIs del período y detalle en tabla.
 *
 * Solo lectura: la emisión ocurre en el POS tras el cobro; aquí se consultan. En
 * modo REAL los comprobantes traen enlace al PDF de Nubefact (doble clic para abrir);
 * en SIMULACION no hay enlace (se avisa). Los montos por período se suman en memoria
 * desde las filas visibles tras aplicar el filtro de estado.
 */
public class ComprobantesPanel extends JPanel {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] COLUMNAS = {
        "Comprobante", "Tipo", "Fecha", "Gravado (S/)", "IGV (S/)", "Total (S/)", "Estado", "Modo", "Venta"};

    private final String token;

    private JLabel lblCantidad, lblGravado, lblIgv, lblTotal;
    private DefaultTableModel modeloTabla;
    private PeriodoSelector selector;
    private JComboBox<String> comboEstado;

    /** Comprobantes del período cargado (sin filtrar) y los actualmente visibles (tras filtro). */
    private final List<ComprobanteElectronico> cargados = new ArrayList<>();
    private final List<ComprobanteElectronico> visibles = new ArrayList<>();

    public ComprobantesPanel(String token) {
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
        JLabel titulo = new JLabel("Comprobantes electrónicos");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);

        JLabel lblEstado = new JLabel("Estado:");
        lblEstado.setFont(GalaxTheme.FUENTE_BODY);
        lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        comboEstado = new JComboBox<>(new String[]{"Todos", "ACEPTADO", "SIMULADO", "RECHAZADO", "PENDIENTE"});
        comboEstado.setFont(GalaxTheme.FUENTE_BODY);
        comboEstado.setPreferredSize(new Dimension(130, 28));
        comboEstado.addActionListener(e -> aplicarFiltroYPintar());   // filtra en memoria, sin recargar BD

        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());

        der.add(selector);
        der.add(lblEstado);
        der.add(comboEstado);
        der.add(btnExportar);

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirCuerpo() {
        JPanel p = new JPanel(new BorderLayout(0, 12));
        p.setOpaque(false);

        lblCantidad = new JLabel("—");
        lblGravado  = new JLabel("—");
        lblIgv      = new JLabel("—");
        lblTotal    = new JLabel("—");

        JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
        kpis.setOpaque(false);
        kpis.add(kpi("Comprobantes", lblCantidad, false));
        kpis.add(kpi("Base gravada", lblGravado,  false));
        kpis.add(kpi("IGV",          lblIgv,      false));
        kpis.add(kpi("Total facturado", lblTotal, true));
        p.add(kpis, BorderLayout.NORTH);

        modeloTabla = new DefaultTableModel(COLUMNAS, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {130, 80, 130, 100, 90, 100, 90, 100, 70};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        // Montos alineados a la derecha (Gravado, IGV, Total).
        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c : new int[]{3, 4, 5}) tabla.getColumnModel().getColumn(c).setCellRenderer(der);

        // Doble clic: abre el PDF de Nubefact si el comprobante lo tiene (modo REAL).
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int fila = tabla.getSelectedRow();
                    if (fila >= 0 && fila < visibles.size()) abrirPdf(visibles.get(fila));
                }
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private JPanel kpi(String titulo, JLabel valorLabel, boolean esTotal) {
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

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<List<ComprobanteElectronico>, Void> worker = new SwingWorker<>() {
            @Override protected List<ComprobanteElectronico> doInBackground() {
                return FacturacionController.listarPorPeriodo(token, periodo);
            }
            @Override protected void done() {
                try {
                    cargados.clear();
                    cargados.addAll(get());
                } catch (Exception ignore) { cargados.clear(); }
                aplicarFiltroYPintar();
            }
        };
        worker.execute();
    }

    /** Aplica el filtro de estado (en memoria) sobre lo cargado y repinta tabla + KPIs. */
    private void aplicarFiltroYPintar() {
        String filtro = comboEstado == null ? "Todos" : (String) comboEstado.getSelectedItem();
        visibles.clear();
        for (ComprobanteElectronico c : cargados)
            if ("Todos".equals(filtro) || filtro.equals(c.getEstado())) visibles.add(c);

        BigDecimal gravado = BigDecimal.ZERO, igv = BigDecimal.ZERO, total = BigDecimal.ZERO;
        modeloTabla.setRowCount(0);
        for (ComprobanteElectronico c : visibles) {
            modeloTabla.addRow(new Object[]{
                c.getNumeroFormateado(),
                c.getTipo(),
                c.getFechaEmision() != null ? c.getFechaEmision().format(FMT_FECHA) : "—",
                Fmt.dec(c.getTotalGravado()),
                Fmt.dec(c.getTotalIgv()),
                Fmt.dec(c.getTotal()),
                c.getEstado(),
                c.getModo(),
                c.getIdVenta()
            });
            gravado = gravado.add(c.getTotalGravado());
            igv     = igv.add(c.getTotalIgv());
            total   = total.add(c.getTotal());
        }
        lblCantidad.setText(Fmt.entero(visibles.size()));
        lblGravado.setText(Fmt.soles(gravado));
        lblIgv.setText(Fmt.soles(igv));
        lblTotal.setText(Fmt.soles(total));
    }

    // ── Abrir PDF (modo REAL) ────────────────────────────────────────────────

    private void abrirPdf(ComprobanteElectronico c) {
        String url = c.getEnlacePdf();
        if (url == null || url.isBlank()) {
            JOptionPane.showMessageDialog(this,
                "Este comprobante no tiene PDF: se generó en modo SIMULACIÓN (no se emitió ante SUNAT).",
                "Sin PDF disponible", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        try {
            if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(new java.net.URI(url));
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "No se pudo abrir el PDF: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        List<String[]> filas = new ArrayList<>();
        for (ComprobanteElectronico c : visibles)
            filas.add(new String[]{
                c.getNumeroFormateado(),
                c.getTipo(),
                c.getFechaEmision() != null ? c.getFechaEmision().format(FMT_FECHA) : "—",
                Fmt.dec(c.getTotalGravado()),
                Fmt.dec(c.getTotalIgv()),
                Fmt.dec(c.getTotal()),
                c.getEstado(),
                c.getModo(),
                String.valueOf(c.getIdVenta())
            });
        Doc doc = new Doc("Comprobantes electrónicos")
            .meta("Período", periodo)
            .meta("Estado", comboEstado.getSelectedItem() == null ? "Todos" : comboEstado.getSelectedItem().toString())
            .par("Comprobantes", lblCantidad.getText())
            .par("Base gravada", lblGravado.getText())
            .par("IGV", lblIgv.getText())
            .par("Total facturado", lblTotal.getText())
            .seccion("Detalle del período")
            .tabla(COLUMNAS, filas);
        ExportadorErp.exportarDesde(this, "comprobantes_" + periodo, doc);
    }
}

package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.LineaLibro;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * LibrosContablesPanel — pestaña "Libros" del módulo Finanzas (agregado de nota):
 * libro de ventas (tickets de ventas cobradas) y libro de compras (recepciones de
 * mercadería), con base e IGV DERIVADOS del total (precios finales, IGV incluido).
 * Contabilidad derivada de datos ya capturados: no hay asientos ni doble partida.
 */
public class LibrosContablesPanel extends JPanel {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final String token;

    private DefaultTableModel modeloVentas, modeloCompras;
    private JLabel lblTotVentas, lblTotCompras;
    private PeriodoSelector selector;

    public LibrosContablesPanel(String token) {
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

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel titulo = new JLabel("Libros contables del período");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel sub = new JLabel("Registros derivados de ventas cobradas y recepciones de mercadería · base e IGV calculados del total.");
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setBorder(new EmptyBorder(2, 0, 0, 3));
        izq.add(titulo);
        izq.add(sub);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        der.add(selector);
        der.add(btnExportar);

        barra.add(izq, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirCuerpo() {
        JPanel cuerpo = new JPanel(new GridLayout(2, 1, 0, 12));
        cuerpo.setOpaque(false);

        // ── Libro de ventas ──────────────────────────────────────────────
        modeloVentas = nuevoModelo("Cliente");
        lblTotVentas = new JLabel(" ");
        cuerpo.add(bloqueLibro("Libro de ventas", modeloVentas, lblTotVentas));

        // ── Libro de compras ─────────────────────────────────────────────
        modeloCompras = nuevoModelo("Proveedor (RUC)");
        lblTotCompras = new JLabel(" ");
        cuerpo.add(bloqueLibro("Libro de compras", modeloCompras, lblTotCompras));

        return cuerpo;
    }

    private DefaultTableModel nuevoModelo(String tercero) {
        return new DefaultTableModel(
            new String[]{"Fecha", "Documento", tercero, "Base (S/)", "IGV (S/)", "Total (S/)"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    private JComponent bloqueLibro(String titulo, DefaultTableModel modelo, JLabel lblTotal) {
        JPanel bloque = new JPanel(new BorderLayout(0, 6));
        bloque.setOpaque(false);

        JPanel cab = new JPanel(new BorderLayout());
        cab.setOpaque(false);
        JLabel tit = new JLabel(titulo);
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblTotal.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTotal.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblTotal.setBorder(new EmptyBorder(0, 0, 0, 3));
        cab.add(tit, BorderLayout.WEST);
        cab.add(lblTotal, BorderLayout.EAST);
        bloque.add(cab, BorderLayout.NORTH);

        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {120, 130, 250, 95, 90, 100};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        for (int i = 3; i <= 5; i++) {
            javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
            der.setHorizontalAlignment(SwingConstants.RIGHT);
            tabla.getColumnModel().getColumn(i).setCellRenderer(der);
        }
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        bloque.add(sp, BorderLayout.CENTER);
        return bloque;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            List<LineaLibro> ventas, compras;
            @Override protected Void doInBackground() {
                ventas  = FinanzasController.libroVentas(token, periodo);
                compras = FinanzasController.libroCompras(token, periodo);
                return null;
            }
            @Override protected void done() {
                pintar(modeloVentas, lblTotVentas, ventas);
                pintar(modeloCompras, lblTotCompras, compras);
            }
        };
        worker.execute();
    }

    private void pintar(DefaultTableModel modelo, JLabel lblTotal, List<LineaLibro> lineas) {
        modelo.setRowCount(0);
        BigDecimal base = BigDecimal.ZERO, igv = BigDecimal.ZERO, total = BigDecimal.ZERO;
        for (LineaLibro l : lineas) {
            modelo.addRow(new Object[]{
                l.fecha.format(FMT), l.documento, l.tercero,
                Fmt.dec(l.base), Fmt.dec(l.igv), Fmt.dec(l.total)
            });
            base = base.add(l.base);
            igv = igv.add(l.igv);
            total = total.add(l.total);
        }
        lblTotal.setText(lineas.size() + " registro(s)  ·  Base " + Fmt.soles(base)
            + "  ·  IGV " + Fmt.soles(igv) + "  ·  Total " + Fmt.soles(total));
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        Doc doc = new Doc("Libros contables")
            .meta("Período", periodo)
            .seccion("Libro de ventas")
            .tabla(new String[]{"Fecha", "Documento", "Cliente", "Base (S/)", "IGV (S/)", "Total (S/)"},
                filasDe(modeloVentas))
            .seccion("Libro de compras")
            .tabla(new String[]{"Fecha", "Documento", "Proveedor (RUC)", "Base (S/)", "IGV (S/)", "Total (S/)"},
                filasDe(modeloCompras));
        ExportadorErp.exportarDesde(this, "libros_contables_" + periodo, doc);
    }

    private List<String[]> filasDe(DefaultTableModel modelo) {
        List<String[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < modelo.getRowCount(); i++)
            out.add(new String[]{
                String.valueOf(modelo.getValueAt(i, 0)), String.valueOf(modelo.getValueAt(i, 1)),
                String.valueOf(modelo.getValueAt(i, 2)), String.valueOf(modelo.getValueAt(i, 3)),
                String.valueOf(modelo.getValueAt(i, 4)), String.valueOf(modelo.getValueAt(i, 5))
            });
        return out;
    }
}

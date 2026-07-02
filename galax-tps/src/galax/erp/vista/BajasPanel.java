package galax.erp.vista;

import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.PerdidasMes;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.BajaInventario;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * BajasPanel — pestaña "Bajas" del módulo Inventario (RF-INV-03, Should). Espejo de
 * galax_bajas_lista.html: KPIs de pérdida valorizada del mes por motivo, botón
 * "Registrar baja" (abre {@link BajaRegistroDialog}) y el historial completo.
 */
public class BajasPanel extends JPanel {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int COL_MOTIVO = 4;

    private final String token;

    private JLabel kpiVencido, kpiMerma, kpiDanado, kpiTotal;
    private DefaultTableModel modelo;
    private JLabel lblPie;

    public BajasPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        JPanel norte = new JPanel(new BorderLayout(0, 10));
        norte.setOpaque(false);
        norte.add(construirKpis(), BorderLayout.NORTH);
        norte.add(construirBarraAccion(), BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);

        add(construirTabla(), BorderLayout.CENTER);

        lblPie = new JLabel(" ");
        lblPie.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(lblPie, BorderLayout.SOUTH);

        cargar();
    }

    // ── Construcción ─────────────────────────────────────────────────────────

    private JPanel construirKpis() {
        JPanel fila = new JPanel(new GridLayout(1, 4, 10, 0));
        fila.setOpaque(false);
        kpiVencido = new JLabel("—");
        kpiMerma   = new JLabel("—");
        kpiDanado  = new JLabel("—");
        kpiTotal   = new JLabel("—");
        fila.add(kpiCard("Vencido (mes)", kpiVencido, GalaxTheme.ACCION_PRIMARIA));
        fila.add(kpiCard("Merma (mes)", kpiMerma, new Color(0x9A, 0x6A, 0x1B)));
        fila.add(kpiCard("Dañado (mes)", kpiDanado, GalaxTheme.ACCION_SECUNDARIA));
        fila.add(kpiCard("Total mes", kpiTotal, GalaxTheme.TEXTO_PRINCIPAL));
        return fila;
    }

    private JPanel kpiCard(String titulo, JLabel valorLbl, Color colorValor) {
        JPanel card = new JPanel(new BorderLayout(0, 3));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(9, 12, 9, 12)));
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.setBorder(new EmptyBorder(0, 0, 0, 3));
        valorLbl.setFont(new Font("Segoe UI", Font.BOLD, 16));
        valorLbl.setForeground(colorValor);
        valorLbl.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(t, BorderLayout.NORTH);
        card.add(valorLbl, BorderLayout.CENTER);
        return card;
    }

    private JComponent construirBarraAccion() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        barra.setOpaque(false);
        JButton btnRegistrar = GalaxTheme.botonPrimario("Registrar baja");
        btnRegistrar.addActionListener(e -> abrirRegistro());
        barra.add(btnRegistrar);
        return barra;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"Fecha", "Producto", "Lote", "Cant.", "Motivo", "Costo", "Responsable"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {110, 200, 90, 55, 90, 90, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(5).setCellRenderer(der);
        tabla.getColumnModel().getColumn(COL_MOTIVO).setCellRenderer(new MotivoRenderer());

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void abrirRegistro() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        BajaRegistroDialog dlg = new BajaRegistroDialog(owner, token, this::cargar);
        dlg.setVisible(true);
    }

    private void cargar() {
        PerdidasMes p = InventarioConsultaController.perdidasMes(token);
        kpiVencido.setText(Fmt.soles(p.vencido));
        kpiMerma.setText(Fmt.soles(p.merma));
        kpiDanado.setText(Fmt.soles(p.danado));
        kpiTotal.setText(Fmt.soles(p.total));

        modelo.setRowCount(0);
        List<BajaInventario> bajas = InventarioController.listarBajas(token);
        for (BajaInventario b : bajas) {
            BigDecimal costoTotal = b.getCostoUnitario().multiply(BigDecimal.valueOf(b.getCantidad()));
            modelo.addRow(new Object[]{
                b.getFechaHora() != null ? b.getFechaHora().toLocalDate().format(FMT) : "—",
                b.getNombreProducto(),
                b.getIdLote() != null ? "Lote " + b.getIdLote() : "—",
                b.getCantidad(),
                b.getMotivo(),
                Fmt.soles(costoTotal),
                b.getNombreResponsable()
            });
        }
        lblPie.setText(bajas.size() + " registro(s) en el historial");
    }

    /** Badge del motivo (Vencido/Dañado/Merma), mismos colores del mockup. */
    private static class MotivoRenderer extends JLabel implements javax.swing.table.TableCellRenderer {
        private Color bg = GalaxTheme.FONDO_PANEL;
        private Color fondoCelda = GalaxTheme.FONDO_PANEL;
        MotivoRenderer() { setOpaque(false); setBorder(new EmptyBorder(0, 4, 0, 4)); }
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                                                                 boolean foco, int row, int col) {
            String motivo = String.valueOf(val);
            String texto; Color fg;
            switch (motivo) {
                case BajaInventario.VENCIDO: texto = "Vencido"; fg = new Color(0x9B, 0x2C, 0x2C); bg = new Color(0xFB, 0xED, 0xED); break;
                case BajaInventario.MERMA:   texto = "Merma";   fg = new Color(0x9A, 0x6A, 0x1B); bg = new Color(0xFB, 0xF1, 0xDF); break;
                default:                     texto = "Dañado";  fg = new Color(0x6C, 0x75, 0x7D); bg = new Color(0xF1, 0xF2, 0xF4); break;
            }
            setText(texto);
            setFont(new Font("Segoe UI", Font.PLAIN, 11));
            setForeground(fg);
            fondoCelda = sel ? t.getSelectionBackground() : t.getBackground();
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondoCelda);
            g2.fillRect(0, 0, getWidth(), getHeight());
            FontMetrics fm = g2.getFontMetrics(getFont());
            int tw = fm.stringWidth(getText()) + 20;
            int th = fm.getHeight() + 2;
            int y = (getHeight() - th) / 2;
            g2.setColor(bg);
            g2.fillRoundRect(4, y, Math.min(tw, getWidth() - 8), th, th, th);
            g2.dispose();
            super.paintComponent(g);
        }
    }
}

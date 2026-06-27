package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.dominio.Lote;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * LotesFEFOView — control de lotes y alertas de vencimiento (RF-INV-01).
 * Espejo de galax_control_lotes_fefo.html.
 *
 * Muestra todos los lotes activos ordenados por fecha de vencimiento (FEFO).
 * Resalta en naranja los lotes que vencen en ≤ 30 días y en rojo los ya vencidos.
 *
 * Atajos: F3 refrescar, F5 filtrar próximos a vencer (30 días), Esc cerrar.
 */
public class LotesFEFOView extends JFrame {

    private final String token;
    private static final int DIAS_ALERTA = 30;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;
    private JLabel kpiTotal;
    private JLabel kpiAlerta;
    private JLabel kpiVencidos;
    private JCheckBox chkSoloAlertas;

    public LotesFEFOView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Control de lotes FEFO");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(960, 540));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirPanelKpis(), BorderLayout.NORTH);
        cuerpo.add(construirPanelTabla(), BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Refrescar  ·  F5 Solo alertas  ·  Esc cerrar");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargarLotes(false);
    }

    // ── Paneles ──────────────────────────────────────────────────────────────

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Control de lotes — FEFO");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        acciones.setOpaque(false);
        chkSoloAlertas = new JCheckBox("Solo alertas ≤ 30 días");
        chkSoloAlertas.setFont(GalaxTheme.FUENTE_BODY);
        chkSoloAlertas.setOpaque(false);
        chkSoloAlertas.addActionListener(e -> cargarLotes(chkSoloAlertas.isSelected()));
        JButton btnRef = GalaxTheme.botonSecundario("F3  Refrescar");
        btnRef.addActionListener(e -> cargarLotes(chkSoloAlertas.isSelected()));
        JButton btnCerrar = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnCerrar.addActionListener(e -> dispose());
        acciones.add(chkSoloAlertas);
        acciones.add(btnRef);
        acciones.add(btnCerrar);

        enc.add(titulo, BorderLayout.WEST);
        enc.add(acciones, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelKpis() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 12, 0));
        panel.setOpaque(false);

        kpiTotal    = new JLabel("—");
        kpiAlerta   = new JLabel("—");
        kpiVencidos = new JLabel("—");

        panel.add(kpiCard("Lotes activos",  kpiTotal,    new Color(0x1565C0)));
        panel.add(kpiCard("Alertas ≤ 30d",  kpiAlerta,   new Color(0xE65100)));
        panel.add(kpiCard("Vencidos",        kpiVencidos, new Color(0xC62828)));
        return panel;
    }

    private JPanel kpiCard(String titulo, JLabel valorLbl, Color colorValor) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(14, 18, 14, 18)));
        JLabel tit = new JLabel(titulo);
        tit.setFont(GalaxTheme.FUENTE_CAPTION);
        tit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        valorLbl.setFont(new Font("Segoe UI", Font.BOLD, 28));
        valorLbl.setForeground(colorValor);
        card.add(tit, BorderLayout.NORTH);
        card.add(valorLbl, BorderLayout.CENTER);
        return card;
    }

    private JPanel construirPanelTabla() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        modeloTabla = new DefaultTableModel(
            new Object[]{"ID Lote", "ID Prod.", "N.° Lote", "Vencimiento", "Stock", "Costo/u.", "Estado", "Alerta"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(30);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tabla.setGridColor(GalaxTheme.BORDE_SUTIL);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        tabla.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {60, 60, 130, 100, 60, 80, 80, 120};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        // Renderer para colorear filas según alerta
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object value, boolean selected, boolean focused, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, value, selected, focused, row, col);
                if (!selected) {
                    String alerta = (String) modeloTabla.getValueAt(row, 7);
                    if ("VENCIDO".equals(alerta))       c.setBackground(new Color(0xFFEBEE));
                    else if ("PRÓXIMO".equals(alerta))  c.setBackground(new Color(0xFFF3E0));
                    else                                c.setBackground(GalaxTheme.FONDO_PANEL);
                }
                return c;
            }
        };
        for (int i = 0; i < modeloTabla.getColumnCount(); i++)
            tabla.getColumnModel().getColumn(i).setCellRenderer(renderer);

        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return p;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void cargarLotes(boolean soloAlertas) {
        modeloTabla.setRowCount(0);
        List<Lote> lotes = soloAlertas
            ? InventarioController.listarLotesProximosVencer(token, DIAS_ALERTA)
            : InventarioController.listarTodosLotes(token);

        LocalDate hoy = LocalDate.now();
        int cTotal = 0, cAlerta = 0, cVencidos = 0;

        for (Lote l : lotes) {
            String alerta = "";
            long dias = hoy.until(l.getFechaVencimiento(),
                java.time.temporal.ChronoUnit.DAYS);
            if (dias < 0)              { alerta = "VENCIDO"; cVencidos++; }
            else if (dias <= DIAS_ALERTA) { alerta = "PRÓXIMO";  cAlerta++;  }
            cTotal++;

            modeloTabla.addRow(new Object[]{
                l.getId(), l.getIdProducto(), l.getNumeroLote(),
                l.getFechaVencimiento().format(FMT),
                l.getStockLote(),
                "S/ " + l.getCostoUnitario().setScale(2),
                l.getEstado(),
                alerta
            });
        }

        kpiTotal.setText(String.valueOf(cTotal));
        kpiAlerta.setText(String.valueOf(cAlerta));
        kpiVencidos.setText(String.valueOf(cVencidos));

        if (cVencidos > 0 || cAlerta > 0)
            mostrarAdvertencia(cVencidos + " vencidos · " + cAlerta + " próximos a vencer");
        else
            mostrarExito("Lotes cargados: " + cTotal);
    }

    // ── Atajos ───────────────────────────────────────────────────────────────

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "refrescar");
        am.put("refrescar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                cargarLotes(chkSoloAlertas.isSelected()); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "alertas");
        am.put("alertas", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                chkSoloAlertas.setSelected(!chkSoloAlertas.isSelected());
                cargarLotes(chkSoloAlertas.isSelected());
            }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    private void mostrarExito(String msg) {
        labelMensaje.setText("  ✓  " + msg);
        labelMensaje.setForeground(new Color(0x2E7D32));
    }
    private void mostrarAdvertencia(String msg) {
        labelMensaje.setText("  ⚠  " + msg);
        labelMensaje.setForeground(new Color(0xE65100));
    }
}

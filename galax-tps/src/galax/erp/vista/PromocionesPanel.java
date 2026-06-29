package galax.erp.vista;

import galax.erp.controlador.PromocionController;
import galax.erp.controlador.PromocionController.FilaPromo;
import galax.erp.dominio.Promocion;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * PromocionesPanel — pestaña "Promociones" del módulo Ventas (RF-VEN-02).
 * Espejo de galax_promociones_lista.html: buscador + filtro por estado + alta, y la
 * tabla con tipo, condición, valor, vigencia y estado. Doble clic edita (admin).
 */
public class PromocionesPanel extends JPanel {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM");

    private final String token;
    private final boolean esAdmin;

    private JTextField campoBuscar;
    private JComboBox<String> comboEstado;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel lblPie;

    private List<FilaPromo> todas = new ArrayList<>();
    private List<FilaPromo> visibles = new ArrayList<>();

    public PromocionesPanel(String token) {
        this.token = token;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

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
        JPanel barra = new JPanel(new BorderLayout(8, 0));
        barra.setOpaque(false);

        campoBuscar = new JTextField();
        GalaxTheme.estilizarCampo(campoBuscar);
        campoBuscar.putClientProperty("JTextField.placeholderText", "Buscar promoción…");
        campoBuscar.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) { filtrar(); }
            public void removeUpdate(javax.swing.event.DocumentEvent e) { filtrar(); }
            public void changedUpdate(javax.swing.event.DocumentEvent e) { filtrar(); }
        });

        comboEstado = new JComboBox<>(new String[]{"Todas", "Vigente", "Programada", "Vencida", "Inactiva"});
        comboEstado.setFont(GalaxTheme.FUENTE_BODY);
        comboEstado.addActionListener(e -> filtrar());

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        JLabel lblE = new JLabel("Estado:");
        lblE.setFont(GalaxTheme.FUENTE_CAPTION);
        lblE.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        derecha.add(lblE);
        derecha.add(comboEstado);
        if (esAdmin) {
            JButton nueva = GalaxTheme.botonPrimario("+  Nueva promoción");
            nueva.addActionListener(e -> abrirEditor(null));
            derecha.add(nueva);
        }

        barra.add(campoBuscar, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"Promoción", "Tipo", "Condición", "Valor", "Vigencia", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {200, 90, 175, 70, 120, 100};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(5).setCellRenderer(new EstadoRenderer());

        if (esAdmin) {
            tabla.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) {
                        int fila = tabla.getSelectedRow();
                        if (fila >= 0 && fila < visibles.size()) abrirEditor(visibles.get(fila).promo);
                    }
                }
            });
        }

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        todas = PromocionController.listar(token);
        filtrar();
    }

    private void filtrar() {
        String q = campoBuscar.getText().trim().toLowerCase();
        String est = (String) comboEstado.getSelectedItem();
        modelo.setRowCount(0);
        visibles = new ArrayList<>();
        int vig = 0, prog = 0, venc = 0;
        for (FilaPromo f : todas) {
            Promocion p = f.promo;
            if (!q.isEmpty() && !p.getNombre().toLowerCase().contains(q)) continue;
            if (est != null && !"Todas".equals(est) && !est.equalsIgnoreCase(legible(f.estadoVigente))) continue;
            visibles.add(f);
            modelo.addRow(new Object[]{
                p.getNombre(), legible(p.getTipo()), condicion(f), valor(p),
                p.getFechaInicio().format(F) + " – " + p.getFechaFin().format(F),
                f.estadoVigente});
            switch (f.estadoVigente) {
                case Promocion.VIGENTE:    vig++; break;
                case Promocion.PROGRAMADA: prog++; break;
                case Promocion.VENCIDA:    venc++; break;
                default: break;
            }
        }
        lblPie.setText(vig + " vigentes  ·  " + prog + " programada(s)  ·  " + venc + " vencida(s)");
    }

    private void abrirEditor(Promocion promo) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        new PromocionEditorDialog(owner, token, promo,
            PromocionController.categoriasActivas(token), this::cargar).setVisible(true);
    }

    // ── Formato ──────────────────────────────────────────────────────────────
    private String condicion(FilaPromo f) {
        Promocion p = f.promo;
        if (Promocion.TIPO_VOLUMEN.equals(p.getTipo()))
            return "≥ " + (p.getCantidadMin() == null ? "?" : p.getCantidadMin()) + " unidades";
        return f.categoriaNombre == null ? "—" : "Cat. " + capitalizar(f.categoriaNombre);
    }

    private String valor(Promocion p) {
        if (Promocion.TIPO_COMBO.equals(p.getTipo()))
            return (p.getCantidadMin() == null ? "?" : p.getCantidadMin()) + "×"
                 + (p.getCantidadPaga() == null ? "?" : p.getCantidadPaga());
        if (p.getPorcentaje() != null)
            return "−" + p.getPorcentaje().stripTrailingZeros().toPlainString() + "%";
        return "—";
    }

    private static String legible(String estadoOTipo) {
        if (estadoOTipo == null || estadoOTipo.isEmpty()) return "";
        return estadoOTipo.charAt(0) + estadoOTipo.substring(1).toLowerCase();
    }

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    /** Renderer del badge de estado de la promoción. */
    private static class EstadoRenderer extends JLabel implements javax.swing.table.TableCellRenderer {
        private Color bg = GalaxTheme.FONDO_PANEL;
        private Color fondoCelda = GalaxTheme.FONDO_PANEL;
        EstadoRenderer() { setOpaque(false); setBorder(new EmptyBorder(0, 4, 0, 4)); }
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                                                                 boolean foco, int row, int col) {
            String e = String.valueOf(val);
            Color fg;
            switch (e) {
                case Promocion.VIGENTE:    fg = new Color(0x1F,0x6B,0x3B); bg = new Color(0xE8,0xF3,0xEC); break;
                case Promocion.PROGRAMADA: fg = new Color(0x1B,0x6C,0xA8); bg = new Color(0xE8,0xF1,0xF8); break;
                default:                   fg = new Color(0x6C,0x75,0x7D); bg = new Color(0xF1,0xF2,0xF4); break;
            }
            setText(legible(e));
            setFont(new Font("Segoe UI", Font.PLAIN, 11));
            setForeground(fg);
            this.fondoCelda = sel ? t.getSelectionBackground() : t.getBackground();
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

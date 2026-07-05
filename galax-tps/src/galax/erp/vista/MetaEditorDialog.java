package galax.erp.vista;

import galax.erp.controlador.MetaController;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.MetaVenta;
import galax.erp.dominio.Usuario;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * MetaEditorDialog — alta de una meta de venta (RF-VEN-04), espejo del flujo de
 * galax_metas_venta.html ("Nueva meta"): período, alcance (Global / Cajero /
 * Categoría) con su selector según el caso, y monto objetivo. Solo el Gerente.
 */
public class MetaEditorDialog extends JDialog {

    private final String token;
    private final Runnable onSaved;
    private final List<Categoria> categorias;
    private final List<Usuario> cajeros;

    private JTextField txtPeriodo;
    private String alcanceSel = MetaVenta.GLOBAL;
    private final JToggleButton[] alcances = new JToggleButton[3];
    private JPanel panelSelector;
    private JComboBox<ItemRef> combo;   // cajero o categoría según alcance
    private JTextField txtMonto;

    public MetaEditorDialog(Window owner, String token, List<Categoria> categorias,
                            List<Usuario> cajeros, Runnable onSaved) {
        super(owner, "Nueva meta de venta", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.categorias = categorias;
        this.cajeros = cajeros;
        this.onSaved = onSaved;

        setSize(440, 430);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        construir();
    }

    private void construir() {
        setLayout(new BorderLayout());
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        add(acento, BorderLayout.NORTH);

        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(16, 18, 8, 18));

        cuerpo.add(etiqueta("Período (YYYY-MM) *"));
        txtPeriodo = campo(LocalDate.now().toString().substring(0, 7));
        cuerpo.add(txtPeriodo);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        cuerpo.add(etiqueta("Alcance *"));
        cuerpo.add(construirToggle());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        panelSelector = new JPanel(new BorderLayout());
        panelSelector.setOpaque(false);
        panelSelector.setAlignmentX(Component.LEFT_ALIGNMENT);
        panelSelector.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        cuerpo.add(panelSelector);
        reconstruirSelector();

        cuerpo.add(Box.createRigidArea(new Dimension(0, 6)));
        cuerpo.add(etiqueta("Monto objetivo (S/) *"));
        txtMonto = campo("");
        cuerpo.add(txtMonto);

        add(cuerpo, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    private JComponent construirToggle() {
        JPanel seg = new JPanel(new GridLayout(1, 3, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Global", "Cajero", "Categoría"};
        String[] vals = {MetaVenta.GLOBAL, MetaVenta.CAJERO, MetaVenta.CATEGORIA};
        for (int i = 0; i < 3; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_BODY);
            b.setBorder(new EmptyBorder(8, 0, 8, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(alcanceSel));
            b.addActionListener(e -> { alcanceSel = val; for (JToggleButton t : alcances) estiloToggle(t, t.isSelected()); reconstruirSelector(); });
            g.add(b);
            alcances[i] = b;
            if (val.equals(alcanceSel)) b.setSelected(true);
            seg.add(b);
        }
        return seg;
    }

    private void estiloToggle(JToggleButton b, boolean sel) {
        b.setBackground(sel ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.FONDO_PANEL);
        b.setForeground(sel ? GalaxTheme.TEXTO_INVERSO : GalaxTheme.ACCION_SECUNDARIA);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
    }

    private void reconstruirSelector() {
        panelSelector.removeAll();
        combo = null;
        if (MetaVenta.CAJERO.equals(alcanceSel)) {
            JPanel p = bloque("Cajero *");
            combo = new JComboBox<>();
            for (Usuario u : cajeros) combo.addItem(new ItemRef(u.getId(), u.getUsuario()));
            estilizarCombo(combo);
            p.add(combo);
            panelSelector.add(p, BorderLayout.CENTER);
        } else if (MetaVenta.CATEGORIA.equals(alcanceSel)) {
            JPanel p = bloque("Categoría *");
            combo = new JComboBox<>();
            for (Categoria c : categorias) combo.addItem(new ItemRef(c.getId(), c.getNombre()));
            estilizarCombo(combo);
            p.add(combo);
            panelSelector.add(p, BorderLayout.CENTER);
        } else {
            JLabel l = new JLabel("Meta sobre todas las ventas del período.");
            l.setFont(GalaxTheme.FUENTE_CAPTION);
            l.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            panelSelector.add(l, BorderLayout.CENTER);
        }
        panelSelector.revalidate();
        panelSelector.repaint();
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        JButton cancelar = GalaxTheme.botonSecundario("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton guardar = GalaxTheme.botonPrimario("Guardar meta");
        guardar.addActionListener(e -> guardar());
        pie.add(cancelar);
        pie.add(guardar);
        return pie;
    }

    private void guardar() {
        try {
            String periodo = txtPeriodo.getText().trim();
            BigDecimal monto = new BigDecimal(txtMonto.getText().trim());
            Integer idCat = null, idCaj = null;
            if (MetaVenta.CAJERO.equals(alcanceSel)) idCaj = combo == null ? null : ((ItemRef) combo.getSelectedItem()).id;
            if (MetaVenta.CATEGORIA.equals(alcanceSel)) idCat = combo == null ? null : ((ItemRef) combo.getSelectedItem()).id;
            MetaController.Resultado r = MetaController.crear(token, periodo, alcanceSel, idCat, idCaj, monto);
            if (r.fueExitoso()) {
                if (onSaved != null) onSaved.run();
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, r.getMensaje(), "Meta", JOptionPane.WARNING_MESSAGE);
            }
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "El monto objetivo debe ser numérico.",
                "Meta", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ── Helpers ─────────────────────────────────────────────────────────────
    private JPanel bloque(String etq) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.add(etiqueta(etq));
        return p;
    }

    private void estilizarCombo(JComboBox<?> c) {
        c.setFont(GalaxTheme.FUENTE_BODY);
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
    }

    private JLabel etiqueta(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(new Color(0x49, 0x50, 0x57));
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 0, 4, 0));
        return l;
    }

    private JTextField campo(String val) {
        JTextField f = new JTextField(val);
        GalaxTheme.estilizarCampo(f);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    private static class ItemRef {
        final Integer id; final String nombre;
        ItemRef(Integer id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }
}

package galax.erp.vista;

import galax.erp.controlador.PromocionController;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Promocion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * PromocionEditorDialog — alta/edición de una promoción (RF-VEN-02), espejo de
 * galax_promocion_editor.html: nombre, selector de tipo (Categoría/Combo/Volumen),
 * campos según el tipo, vigencia y aviso de aplicación automática en el POS.
 */
public class PromocionEditorDialog extends JDialog {

    private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final Promocion original;       // null en alta
    private final List<Categoria> categorias;
    private final Runnable onSaved;

    private JTextField txtNombre;
    private String tipoSel = Promocion.TIPO_CATEGORIA;
    private final JToggleButton[] tipos = new JToggleButton[3];

    private JPanel panelCampos;
    private JComboBox<ItemCat> cmbCategoria;
    private JTextField txtDescuento;
    private JTextField txtLleva;
    private JTextField txtPaga;
    private JTextField txtCantMin;

    private JTextField txtDesde;
    private JTextField txtHasta;

    public PromocionEditorDialog(Window owner, String token, Promocion original,
                                 List<Categoria> categorias, Runnable onSaved) {
        super(owner, original == null ? "Nueva promoción" : "Editar promoción",
              ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.original = original;
        this.categorias = categorias;
        this.onSaved = onSaved;
        if (original != null) this.tipoSel = original.getTipo();

        setSize(480, 560);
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

        cuerpo.add(etiqueta("Nombre *"));
        txtNombre = campo(original == null ? "" : original.getNombre());
        cuerpo.add(txtNombre);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        cuerpo.add(etiqueta("Tipo *"));
        cuerpo.add(construirToggleTipo());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        panelCampos = new JPanel();
        panelCampos.setLayout(new BoxLayout(panelCampos, BoxLayout.Y_AXIS));
        panelCampos.setOpaque(false);
        panelCampos.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(panelCampos);
        reconstruirCampos();

        cuerpo.add(Box.createRigidArea(new Dimension(0, 6)));
        cuerpo.add(construirVigencia());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));
        cuerpo.add(bannerInfo());

        add(cuerpo, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    private JComponent construirToggleTipo() {
        JPanel seg = new JPanel(new GridLayout(1, 3, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Categoría", "Combo", "Volumen"};
        String[] vals = {Promocion.TIPO_CATEGORIA, Promocion.TIPO_COMBO, Promocion.TIPO_VOLUMEN};
        for (int i = 0; i < 3; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_BODY);
            b.setBorder(new EmptyBorder(8, 0, 8, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(tipoSel));
            b.addActionListener(e -> { tipoSel = val; for (JToggleButton t : tipos) estiloToggle(t, t.isSelected()); reconstruirCampos(); });
            g.add(b);
            tipos[i] = b;
            if (val.equals(tipoSel)) b.setSelected(true);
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

    /** Reconstruye los campos según el tipo elegido (CardLayout manual). */
    private void reconstruirCampos() {
        panelCampos.removeAll();
        cmbCategoria = null; txtDescuento = null; txtLleva = null; txtPaga = null; txtCantMin = null;

        if (Promocion.TIPO_CATEGORIA.equals(tipoSel)) {
            JPanel fila = filaDoble();
            JPanel izq = bloque("Categoría *", cmbCategoria = comboCategoria(false), 1.4f);
            JPanel der = bloque("Descuento (%) *", txtDescuento = campoCorto(), 0.9f);
            fila.add(izq); fila.add(der);
            panelCampos.add(fila);
        } else if (Promocion.TIPO_VOLUMEN.equals(tipoSel)) {
            JPanel fila = filaDoble();
            fila.add(bloque("Cantidad mínima *", txtCantMin = campoCorto(), 1f));
            fila.add(bloque("Descuento (%) *", txtDescuento = campoCorto(), 1f));
            panelCampos.add(fila);
            panelCampos.add(Box.createRigidArea(new Dimension(0, 10)));
            panelCampos.add(bloque("Categoría (opcional)", cmbCategoria = comboCategoria(true), 1f));
        } else { // COMBO
            panelCampos.add(bloque("Categoría *", cmbCategoria = comboCategoria(false), 1f));
            panelCampos.add(Box.createRigidArea(new Dimension(0, 10)));
            JPanel fila = filaDoble();
            fila.add(bloque("Lleva (unid.) *", txtLleva = campoCorto(), 1f));
            fila.add(bloque("Paga (unid.) *", txtPaga = campoCorto(), 1f));
            panelCampos.add(fila);
        }
        precargar();
        panelCampos.revalidate();
        panelCampos.repaint();
    }

    /** Rellena los campos al editar una promoción existente. */
    private void precargar() {
        if (original == null) return;
        if (cmbCategoria != null && original.getIdCategoria() != null) seleccionarCat(original.getIdCategoria());
        if (txtDescuento != null && original.getPorcentaje() != null)
            txtDescuento.setText(original.getPorcentaje().stripTrailingZeros().toPlainString());
        if (txtCantMin != null && original.getCantidadMin() != null) txtCantMin.setText(String.valueOf(original.getCantidadMin()));
        if (txtLleva != null && original.getCantidadMin() != null) txtLleva.setText(String.valueOf(original.getCantidadMin()));
        if (txtPaga != null && original.getCantidadPaga() != null) txtPaga.setText(String.valueOf(original.getCantidadPaga()));
    }

    private JComponent construirVigencia() {
        JPanel fila = filaDoble();
        txtDesde = campoCorto();
        txtHasta = campoCorto();
        txtDesde.setText((original == null ? LocalDate.now() : original.getFechaInicio()).format(F));
        txtHasta.setText((original == null ? LocalDate.now().plusDays(30) : original.getFechaFin()).format(F));
        fila.add(bloque("Vigencia desde *", txtDesde, 1f));
        fila.add(bloque("Vigencia hasta *", txtHasta, 1f));
        return fila;
    }

    private JComponent bannerInfo() {
        JLabel l = new JLabel("<html><div style='width:400px;'>Se aplicará <b>automáticamente</b> "
            + "en el POS dentro del rango de vigencia. Fuera de esas fechas no aplica.</div></html>");
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(new Color(0x1B, 0x6C, 0xA8));
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0xE8, 0xF1, 0xF8));
        p.setBorder(new EmptyBorder(10, 12, 10, 12));
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l, BorderLayout.CENTER);
        return p;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        JButton cancelar = GalaxTheme.botonSecundario("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton guardar = GalaxTheme.botonPrimario("Guardar promoción");
        guardar.addActionListener(e -> guardar());
        pie.add(cancelar);
        pie.add(guardar);
        return pie;
    }

    // ── Guardar ──────────────────────────────────────────────────────────────
    private void guardar() {
        try {
            String nombre = txtNombre.getText().trim();
            Integer idCat = cmbCategoria == null ? null : catSeleccionada();
            BigDecimal desc = txtDescuento == null || txtDescuento.getText().isBlank()
                ? null : new BigDecimal(txtDescuento.getText().trim());
            Integer lleva = txtLleva == null || txtLleva.getText().isBlank() ? null : Integer.parseInt(txtLleva.getText().trim());
            Integer paga  = txtPaga == null || txtPaga.getText().isBlank() ? null : Integer.parseInt(txtPaga.getText().trim());
            Integer cantMin = txtCantMin == null || txtCantMin.getText().isBlank() ? null : Integer.parseInt(txtCantMin.getText().trim());
            Integer cantidadMin = Promocion.TIPO_COMBO.equals(tipoSel) ? lleva : cantMin;
            LocalDate desde = LocalDate.parse(txtDesde.getText().trim(), F);
            LocalDate hasta = LocalDate.parse(txtHasta.getText().trim(), F);

            PromocionController.Resultado r = PromocionController.guardar(token,
                original == null ? null : original.getId(),
                nombre, tipoSel, idCat, cantidadMin, paga, desc, desde, hasta);
            if (r.fueExitoso()) {
                if (onSaved != null) onSaved.run();
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, r.getMensaje(), "Promoción", JOptionPane.WARNING_MESSAGE);
            }
        } catch (java.time.format.DateTimeParseException ex) {
            JOptionPane.showMessageDialog(this, "Fechas inválidas. Use el formato dd/MM/yyyy.",
                "Promoción", JOptionPane.WARNING_MESSAGE);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Revise que los valores numéricos sean correctos.",
                "Promoción", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────
    private JComboBox<ItemCat> comboCategoria(boolean conTodas) {
        JComboBox<ItemCat> c = new JComboBox<>();
        if (conTodas) c.addItem(new ItemCat(null, "— Todas —"));
        for (Categoria cat : categorias) c.addItem(new ItemCat(cat.getId(), cat.getNombre()));
        c.setFont(GalaxTheme.FUENTE_BODY);
        c.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return c;
    }

    private void seleccionarCat(int idCat) {
        for (int i = 0; i < cmbCategoria.getItemCount(); i++)
            if (cmbCategoria.getItemAt(i).id != null && cmbCategoria.getItemAt(i).id == idCat) { cmbCategoria.setSelectedIndex(i); return; }
    }

    private Integer catSeleccionada() {
        ItemCat it = (ItemCat) cmbCategoria.getSelectedItem();
        return it == null ? null : it.id;
    }

    private JPanel filaDoble() {
        JPanel f = new JPanel(new GridLayout(1, 2, 10, 0));
        f.setOpaque(false);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        return f;
    }

    private JPanel bloque(String etq, JComponent campo, float peso) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        p.add(etiqueta(etq));
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(campo);
        return p;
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

    private JTextField campoCorto() {
        JTextField f = new JTextField();
        GalaxTheme.estilizarCampo(f);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    /** Item del combo de categorías (id + nombre legible). */
    private static class ItemCat {
        final Integer id; final String nombre;
        ItemCat(Integer id, String nombre) { this.id = id; this.nombre = nombre; }
        @Override public String toString() { return nombre; }
    }
}

package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.BajaInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Lote;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * BajaRegistroDialog — registro de una baja de inventario (RF-INV-03). Espejo de
 * galax_baja_registro.html: producto, lote (si perecible, resaltando el vencido),
 * cantidad, motivo (segmentado Vencido/Dañado/Merma), responsable de la sesión
 * actual y la pérdida valorizada que se descontará del stock al confirmar.
 */
public class BajaRegistroDialog extends JDialog {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final List<Categoria> categorias;
    private final Runnable onSaved;
    private final ProductoAutocompletar buscador;

    private final JPanel panelInfo = new JPanel();
    private JComboBox<ItemLote> cmbLote;
    private JTextField campoCantidad;
    private String motivoSel = BajaInventario.VENCIDO;
    private final JToggleButton[] motivos = new JToggleButton[3];
    private JLabel lblPerdida;
    private JLabel lblHint;

    private Producto productoActual;
    private List<Lote> lotesDelProducto = new ArrayList<>();

    public BajaRegistroDialog(Window owner, String token, Runnable onSaved) {
        super(owner, "Registrar baja de inventario", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.onSaved = onSaved;
        this.categorias = InventarioController.listarCategorias(token);
        this.buscador = new ProductoAutocompletar(
            InventarioController.listarProductos(token), this::seleccionar);

        setSize(500, 600);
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

        cuerpo.add(etiqueta("Producto *"));
        JTextField campoProd = buscador.getCampo();
        campoProd.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoProd.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        cuerpo.add(campoProd);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 6)));

        panelInfo.setLayout(new BoxLayout(panelInfo, BoxLayout.Y_AXIS));
        panelInfo.setOpaque(false);
        panelInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(panelInfo);
        reconstruirInfo();
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        cuerpo.add(etiqueta("Lote *"));
        cmbLote = new JComboBox<>();
        cmbLote.setFont(GalaxTheme.FUENTE_BODY);
        cmbLote.setAlignmentX(Component.LEFT_ALIGNMENT);
        cmbLote.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        cmbLote.setRenderer(new LoteRenderer());
        cmbLote.addActionListener(e -> actualizarPerdida());
        cuerpo.add(cmbLote);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        JPanel filaCantMot = filaDoble();
        campoCantidad = campoCorto();
        campoCantidad.setText("1");
        campoCantidad.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e) { actualizarPerdida(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e) { actualizarPerdida(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizarPerdida(); }
        });
        filaCantMot.add(bloque("Cantidad *", campoCantidad));
        filaCantMot.add(bloque("Motivo *", construirToggleMotivo()));
        cuerpo.add(filaCantMot);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        cuerpo.add(etiqueta("Responsable"));
        Usuario u = GestorSesion.getUsuario(token);
        JLabel lblResp = new JLabel((u != null ? u.getUsuario() : "—") + "  (sesión actual)");
        lblResp.setFont(GalaxTheme.FUENTE_BODY);
        lblResp.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblResp.setOpaque(true);
        lblResp.setBackground(GalaxTheme.FONDO_ALTERNO);
        lblResp.setBorder(new EmptyBorder(8, 10, 8, 10));
        lblResp.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblResp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        cuerpo.add(lblResp);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 14)));

        cuerpo.add(construirPerdida());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 8)));

        lblHint = new JLabel(" ");
        lblHint.setFont(GalaxTheme.FUENTE_CAPTION);
        lblHint.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        lblHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblHint.setBorder(new EmptyBorder(0, 0, 0, 4));
        cuerpo.add(lblHint);

        add(cuerpo, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    // ── Bloques ──────────────────────────────────────────────────────────────

    private void reconstruirInfo() {
        panelInfo.removeAll();
        if (productoActual == null) {
            JLabel vacio = new JLabel("Busque un producto para continuar.");
            vacio.setFont(GalaxTheme.FUENTE_CAPTION);
            vacio.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            vacio.setBorder(new EmptyBorder(0, 0, 0, 4));
            panelInfo.add(vacio);
        } else {
            JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            fila.setOpaque(false);
            fila.setAlignmentX(Component.LEFT_ALIGNMENT);
            fila.setBorder(null);
            if (productoActual.isEsPerecible())
                fila.add(Componentes.pill("Perecible", new Color(0x85, 0x4F, 0x0B), new Color(0xFA, 0xEE, 0xDA)));
            JLabel info = new JLabel("Costo prom.: " + Fmt.soles(productoActual.getCostoPromedio())
                + "   ·   Stock: " + productoActual.getStock());
            info.setFont(GalaxTheme.FUENTE_CAPTION);
            info.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            info.setBorder(new EmptyBorder(0, 0, 0, 3));
            fila.add(info);
            panelInfo.add(fila);
        }
        panelInfo.revalidate();
        panelInfo.repaint();
    }

    private JComponent construirToggleMotivo() {
        JPanel seg = new JPanel(new GridLayout(1, 3, 0, 0));
        seg.setOpaque(false);
        seg.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        seg.setAlignmentX(Component.LEFT_ALIGNMENT);
        seg.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        ButtonGroup g = new ButtonGroup();
        String[] etqs = {"Vencido", "Dañado", "Merma"};
        String[] vals = {BajaInventario.VENCIDO, BajaInventario.DANADO, BajaInventario.MERMA};
        for (int i = 0; i < 3; i++) {
            JToggleButton b = new JToggleButton(etqs[i]);
            b.setFocusPainted(false);
            b.setFont(GalaxTheme.FUENTE_CAPTION);
            b.setBorder(new EmptyBorder(8, 0, 8, 0));
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String val = vals[i];
            estiloToggle(b, val.equals(motivoSel));
            b.addActionListener(e -> { motivoSel = val; for (JToggleButton t : motivos) estiloToggle(t, t.isSelected()); });
            g.add(b);
            motivos[i] = b;
            if (val.equals(motivoSel)) b.setSelected(true);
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

    private JComponent construirPerdida() {
        JPanel caja = new JPanel(new BorderLayout());
        caja.setBackground(new Color(0xFB, 0xED, 0xED));
        caja.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0xE9, 0xB7, 0xB7), 1, true),
            new EmptyBorder(9, 12, 9, 12)));
        caja.setAlignmentX(Component.LEFT_ALIGNMENT);
        caja.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        JLabel etq = new JLabel("Pérdida valorizada");
        etq.setFont(GalaxTheme.FUENTE_CAPTION);
        etq.setForeground(GalaxTheme.ACCION_PRIMARIA);
        etq.setBorder(new EmptyBorder(0, 0, 0, 4));
        caja.add(etq, BorderLayout.WEST);

        lblPerdida = new JLabel("S/ 0.00");
        lblPerdida.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblPerdida.setForeground(GalaxTheme.ACCION_PRIMARIA);
        lblPerdida.setBorder(new EmptyBorder(0, 0, 0, 3));
        caja.add(lblPerdida, BorderLayout.EAST);
        return caja;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        JButton cancelar = GalaxTheme.botonSecundario("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton registrar = GalaxTheme.botonPrimario("Registrar baja");
        registrar.addActionListener(e -> registrarBaja());
        pie.add(cancelar);
        pie.add(registrar);
        return pie;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    /** Callback del autocompletar: fija el producto elegido y carga sus lotes. */
    private void seleccionar(Producto p) {
        productoActual = p;
        reconstruirInfo();
        cargarLotes();
    }

    private void cargarLotes() {
        cmbLote.removeAllItems();
        lotesDelProducto.clear();
        if (productoActual != null && productoActual.isEsPerecible()) {
            lotesDelProducto = InventarioController.listarLotesFEFO(token, productoActual.getId());
            for (Lote l : lotesDelProducto) cmbLote.addItem(new ItemLote(l));
            cmbLote.setEnabled(!lotesDelProducto.isEmpty());
        } else {
            cmbLote.addItem(new ItemLote(null));
            cmbLote.setEnabled(false);
        }
        actualizarPerdida();
    }

    /** Recalcula la pérdida valorizada (cantidad × costo) y el aviso de impacto en stock. */
    private void actualizarPerdida() {
        if (productoActual == null) {
            lblPerdida.setText("S/ 0.00");
            lblHint.setText(" ");
            return;
        }
        int cantidad;
        try {
            cantidad = Integer.parseInt(campoCantidad.getText().trim());
        } catch (NumberFormatException ex) {
            cantidad = 0;
        }
        BigDecimal costo = productoActual.getCostoPromedio();
        BigDecimal perdida = costo.multiply(BigDecimal.valueOf(Math.max(0, cantidad)));
        lblPerdida.setText(Fmt.soles(perdida));

        ItemLote item = (ItemLote) cmbLote.getSelectedItem();
        String loteTxt = (item != null && item.lote != null) ? item.lote.getNumeroLote() : null;
        lblHint.setText(loteTxt != null
            ? "Al confirmar, el stock baja " + Math.max(0, cantidad) + " u. y se descuenta del lote " + loteTxt + "."
            : "Al confirmar, el stock baja " + Math.max(0, cantidad) + " u.");
    }

    private void registrarBaja() {
        if (productoActual == null) {
            JOptionPane.showMessageDialog(this, "Busque y seleccione un producto primero.",
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cantidad;
        try {
            cantidad = Integer.parseInt(campoCantidad.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cantidad inválida.",
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (productoActual.isEsPerecible() && lotesDelProducto.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Este producto perecible no tiene lotes con stock.",
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Integer idLote = null;
        ItemLote item = (ItemLote) cmbLote.getSelectedItem();
        boolean loteVencido = item != null && item.lote != null
            && item.lote.getFechaVencimiento().isBefore(LocalDate.now());
        if (item != null && item.lote != null) idLote = item.lote.getId();

        // Motivo vs. lote, en ambos sentidos (feedback inmediato antes de ir al controlador).
        if (BajaInventario.VENCIDO.equals(motivoSel) && !loteVencido) {
            JOptionPane.showMessageDialog(this,
                "El motivo \"Vencido\" solo aplica sobre un lote ya vencido.",
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
            return;
        }
        if (!BajaInventario.VENCIDO.equals(motivoSel) && loteVencido) {
            JOptionPane.showMessageDialog(this,
                "Ese lote está vencido: use el motivo \"Vencido\".",
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
            return;
        }

        ResultadoInventario r = InventarioController.registrarBaja(
            token, productoActual.getId(), idLote, cantidad, motivoSel);

        if (r.fueExitoso()) {
            if (onSaved != null) onSaved.run();
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "Baja de inventario", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────

    private JPanel filaDoble() {
        JPanel f = new JPanel(new GridLayout(1, 2, 10, 0));
        f.setOpaque(false);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));
        return f;
    }

    private JPanel bloque(String etq, JComponent campo) {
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
        l.setBorder(new EmptyBorder(0, 0, 4, 3));
        return l;
    }

    private JTextField campoCorto() {
        JTextField f = new JTextField();
        GalaxTheme.estilizarCampo(f);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        return f;
    }

    /** Ítem del combo de lotes: null = producto no perecible ("— sin lote —"). */
    private static class ItemLote {
        final Lote lote;
        ItemLote(Lote lote) { this.lote = lote; }
        @Override public String toString() {
            if (lote == null) return "— sin lote —";
            return lote.getNumeroLote() + "  ·  vence " + lote.getFechaVencimiento().format(FMT)
                + "  ·  " + lote.getStockLote() + " u";
        }
    }

    /** Resalta en rojo los lotes ya vencidos (mismo criterio que el bloqueo FEFO del POS). */
    private static class LoteRenderer extends JLabel implements javax.swing.ListCellRenderer<ItemLote> {
        @Override public Component getListCellRendererComponent(JList<? extends ItemLote> list, ItemLote value,
                int index, boolean isSelected, boolean cellHasFocus) {
            setOpaque(true);
            setFont(GalaxTheme.FUENTE_BODY);
            setBorder(new EmptyBorder(4, 8, 4, 8));
            setBackground(isSelected ? new Color(248, 230, 230) : Color.WHITE);
            if (value == null || value.lote == null) {
                setText("— sin lote —");
                setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            } else {
                setText(value.toString());
                boolean vencido = value.lote.getFechaVencimiento().isBefore(LocalDate.now());
                setForeground(vencido ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
            }
            return this;
        }
    }
}

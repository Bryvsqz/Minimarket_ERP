package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.controlador.InventarioController.ResultadoInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Producto;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * IngresoMercaderiaDialog — registro de ingreso DIRECTO de mercadería (sin orden de
 * compra: carga inicial, compra de contado, ajuste) con soporte de lote y vencimiento
 * (Must RF-INV-01). Espejo de galax_ingreso_mercaderia_lote.html: modal compacto de
 * una sola columna. La búsqueda de producto es EN VIVO (autocompletar).
 *
 * Las entradas que provienen de una OC se registran en Compras › Recepción (RF-COM-03),
 * que comparte el mismo núcleo de entrada de stock (InventarioController.aplicarEntradaStock).
 *
 * Se abre desde la pestaña "Lotes"; al confirmar se cierra y el llamador recarga los
 * lotes. Si el producto es perecible, aparece el bloque de lote + vencimiento con su
 * aviso; si no, se omite. El diálogo se ajusta a su contenido (sin huecos en blanco).
 */
public class IngresoMercaderiaDialog extends JDialog {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int ANCHO = 500;

    private final String token;
    private final List<Categoria> categorias;
    private final ProductoAutocompletar buscador;

    private final JPanel panelInfo = new JPanel();
    private final JPanel panelLote = new JPanel();
    private JTextField campoQty;
    private JTextField campoCosto;
    private JTextField campoNumLote;
    private JTextField campoFechaVenc;
    private JLabel lblPreviewStock;
    private JLabel lblPreviewCosto;

    private Producto productoActual;

    public IngresoMercaderiaDialog(Window owner, String token) {
        super(owner, "Registrar ingreso directo (sin orden)", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.categorias = InventarioController.listarCategorias(token);
        this.buscador = new ProductoAutocompletar(
            InventarioController.listarProductos(token), this::seleccionar);

        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        construir();
        ajustar();
        setLocationRelativeTo(owner);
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
        cuerpo.setBorder(new EmptyBorder(16, 18, 10, 18));

        // Aclara el canal: este diálogo es para entradas SIN orden de compra.
        JLabel notaCanal = new JLabel("Entrada sin orden de compra · si la mercadería viene de una OC, regístrala en Compras › Recepción.");
        notaCanal.setFont(GalaxTheme.FUENTE_CAPTION);
        notaCanal.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        notaCanal.setAlignmentX(Component.LEFT_ALIGNMENT);
        notaCanal.setBorder(new EmptyBorder(0, 0, 10, 3));
        cuerpo.add(notaCanal);

        // Producto (búsqueda en vivo)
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
        cuerpo.add(Box.createRigidArea(new Dimension(0, 14)));

        // Cantidad + costo unitario
        JPanel filaCant = filaDoble();
        campoQty = campoCorto();
        campoQty.setText("1");
        campoCosto = campoCorto();
        campoCosto.setText("0.00");
        filaCant.add(bloque("Cantidad *", campoQty));
        filaCant.add(bloque("Costo unitario (S/) *", campoCosto));
        cuerpo.add(filaCant);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));
        enVivo(campoQty);
        enVivo(campoCosto);

        // Lote (dinámico: solo si el producto es perecible)
        panelLote.setLayout(new BoxLayout(panelLote, BoxLayout.Y_AXIS));
        panelLote.setOpaque(false);
        panelLote.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(panelLote);
        reconstruirLote();

        cuerpo.add(construirPreview());

        add(cuerpo, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    /** Ajusta la altura del diálogo a su contenido (evita huecos en blanco). */
    private void ajustar() {
        pack();
        setSize(ANCHO, getHeight());
    }

    // ── Bloques dinámicos ────────────────────────────────────────────────────

    /** Insignias de categoría/perecible + stock y costo actuales (espejo del mockup). */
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
            fila.add(Componentes.pill(nombreCategoria(productoActual.getIdCategoria()),
                new Color(0x49, 0x50, 0x57), new Color(0xF1, 0xF2, 0xF4)));
            if (productoActual.isEsPerecible())
                fila.add(Componentes.pill("Perecible", new Color(0x85, 0x4F, 0x0B), new Color(0xFA, 0xEE, 0xDA)));
            JLabel info = new JLabel("Stock actual: " + productoActual.getStock()
                + "   ·   Costo prom.: " + Fmt.soles(productoActual.getCostoPromedio()));
            info.setFont(GalaxTheme.FUENTE_CAPTION);
            info.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            info.setBorder(new EmptyBorder(0, 0, 0, 3));
            fila.add(info);
            panelInfo.add(fila);
        }
        panelInfo.revalidate();
        panelInfo.repaint();
    }

    /** Aviso + campos de lote/vencimiento, SOLO si el producto es perecible (RF-INV-01). */
    private void reconstruirLote() {
        panelLote.removeAll();
        campoNumLote = null;
        campoFechaVenc = null;
        if (productoActual != null && productoActual.isEsPerecible()) {
            JPanel hint = new JPanel(new BorderLayout(8, 0));
            hint.setBackground(GalaxTheme.FONDO_ALTERNO);
            hint.setBorder(new EmptyBorder(9, 11, 9, 11));
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);
            hint.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
            JLabel txt = new JLabel("<html><div style='width:360px;'>Producto <b>perecible</b>: "
                + "el lote y la fecha de vencimiento son obligatorios. Sin ellos el ingreso no se guarda.</div></html>");
            txt.setFont(GalaxTheme.FUENTE_CAPTION);
            txt.setForeground(new Color(0x49, 0x50, 0x57));
            hint.add(txt, BorderLayout.CENTER);
            panelLote.add(hint);
            panelLote.add(Box.createRigidArea(new Dimension(0, 12)));

            JPanel filaLote = filaDoble();
            campoNumLote = campoCorto();
            campoNumLote.putClientProperty("JTextField.placeholderText", "L-2026-0612");
            campoFechaVenc = campoCorto();
            campoFechaVenc.putClientProperty("JTextField.placeholderText", "15/09/2026");
            filaLote.add(bloque("N.° de lote *", campoNumLote));
            filaLote.add(bloque("Fecha de vencimiento *", campoFechaVenc));
            panelLote.add(filaLote);
            panelLote.add(Box.createRigidArea(new Dimension(0, 12)));
        }
        panelLote.revalidate();
        panelLote.repaint();
    }

    /** Resumen "stock antes → después" y "costo promedio antes → después" (vista previa). */
    private JComponent construirPreview() {
        JPanel caja = new JPanel(new GridLayout(1, 2, 12, 0));
        caja.setBackground(GalaxTheme.FONDO_ALTERNO);
        caja.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        caja.setAlignmentX(Component.LEFT_ALIGNMENT);
        caja.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel tStock = new JLabel("Stock");
        tStock.setFont(GalaxTheme.FUENTE_CAPTION);
        tStock.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tStock.setBorder(new EmptyBorder(0, 0, 0, 4));
        lblPreviewStock = new JLabel("—");
        lblPreviewStock.setFont(GalaxTheme.FUENTE_BODY);
        lblPreviewStock.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblPreviewStock.setBorder(new EmptyBorder(0, 0, 0, 3));
        izq.add(tStock);
        izq.add(lblPreviewStock);

        JPanel der = new JPanel();
        der.setLayout(new BoxLayout(der, BoxLayout.Y_AXIS));
        der.setOpaque(false);
        JLabel tCosto = new JLabel("Costo promedio ponderado");
        tCosto.setFont(GalaxTheme.FUENTE_CAPTION);
        tCosto.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tCosto.setBorder(new EmptyBorder(0, 0, 0, 4));
        lblPreviewCosto = new JLabel("—");
        lblPreviewCosto.setFont(GalaxTheme.FUENTE_BODY);
        lblPreviewCosto.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblPreviewCosto.setBorder(new EmptyBorder(0, 0, 0, 3));
        der.add(tCosto);
        der.add(lblPreviewCosto);

        caja.add(izq);
        caja.add(der);
        return caja;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        JButton cancelar = GalaxTheme.botonGhost("Cancelar");
        cancelar.addActionListener(e -> dispose());
        JButton registrar = GalaxTheme.botonPrimario("Registrar ingreso");
        registrar.addActionListener(e -> registrarIngreso());
        pie.add(cancelar);
        pie.add(registrar);
        return pie;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    /** Callback del autocompletar: fija el producto elegido y reconstruye el formulario. */
    private void seleccionar(Producto p) {
        productoActual = p;
        reconstruirInfo();
        reconstruirLote();
        actualizarPreview();
        ajustar();   // el alto puede cambiar (aparecen/desaparecen los campos de lote)
    }

    /** Recalcula "stock antes → después" y "costo promedio antes → después" en vivo. */
    private void actualizarPreview() {
        if (productoActual == null) {
            lblPreviewStock.setText("—");
            lblPreviewCosto.setText("—");
            return;
        }
        int cantidad;
        BigDecimal costo;
        try {
            cantidad = Integer.parseInt(campoQty.getText().trim());
            costo = new BigDecimal(campoCosto.getText().trim());
        } catch (Exception ex) {
            lblPreviewStock.setText(productoActual.getStock() + "  →  —");
            lblPreviewCosto.setText(Fmt.soles(productoActual.getCostoPromedio()) + "  →  —");
            return;
        }
        int stockAnterior = productoActual.getStock();
        int stockNuevo = stockAnterior + Math.max(0, cantidad);
        BigDecimal costoActual = productoActual.getCostoPromedio();
        BigDecimal costoNuevo = costoActual;
        if (costo.signum() > 0 && cantidad > 0 && stockNuevo > 0) {
            BigDecimal totalAnterior = costoActual.multiply(BigDecimal.valueOf(stockAnterior));
            BigDecimal totalNuevo = costo.multiply(BigDecimal.valueOf(cantidad));
            costoNuevo = totalAnterior.add(totalNuevo)
                .divide(BigDecimal.valueOf(stockNuevo), 4, RoundingMode.HALF_UP);
        }
        lblPreviewStock.setText(stockAnterior + "  →  " + stockNuevo);
        lblPreviewCosto.setText(Fmt.soles(costoActual) + "  →  " + Fmt.soles(costoNuevo));
    }

    private void registrarIngreso() {
        if (productoActual == null) {
            JOptionPane.showMessageDialog(this, "Busque y seleccione un producto primero.",
                "Ingreso de mercadería", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int cantidad;
        BigDecimal costo;
        try {
            cantidad = Integer.parseInt(campoQty.getText().trim());
            costo = new BigDecimal(campoCosto.getText().trim());
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Cantidad o costo con formato inválido.",
                "Ingreso de mercadería", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String numLote = null;
        LocalDate fechaVenc = null;
        if (productoActual.isEsPerecible()) {
            numLote = campoNumLote.getText().trim();
            try {
                fechaVenc = LocalDate.parse(campoFechaVenc.getText().trim(), FMT_FECHA);
            } catch (DateTimeParseException ex) {
                JOptionPane.showMessageDialog(this, "Fecha de vencimiento inválida (use dd/MM/yyyy).",
                    "Ingreso de mercadería", JOptionPane.WARNING_MESSAGE);
                return;
            }
        }

        ResultadoInventario r = InventarioController.registrarIngreso(
            token, productoActual.getId(), cantidad, costo, numLote, fechaVenc);

        if (r.fueExitoso()) {
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "Ingreso de mercadería", JOptionPane.WARNING_MESSAGE);
        }
    }

    private String nombreCategoria(int idCat) {
        return categorias.stream()
            .filter(c -> c.getId() == idCat)
            .map(Categoria::getNombre)
            .findFirst().orElse("Categoría " + idCat);
    }

    // ── Helpers de UI ─────────────────────────────────────────────────────────

    private void enVivo(JTextField f) {
        f.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { actualizarPreview(); }
            @Override public void removeUpdate(DocumentEvent e) { actualizarPreview(); }
            @Override public void changedUpdate(DocumentEvent e) { actualizarPreview(); }
        });
    }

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
}

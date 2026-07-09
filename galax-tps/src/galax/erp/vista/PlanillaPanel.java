package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.Planilla;
import galax.erp.seguridad.GestorSesion;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * PlanillaPanel — pestaña "Planilla" del módulo RR. HH. (Should RF-RH-03),
 * espejo de galax_planilla.html: toolbar con período + pill de estado, banner
 * KPI burdeos con el costo total del período y pie "Total neto a pagar" bajo
 * la tabla. Generación proporcional a la asistencia (Administrador), marcar
 * como pagada y exportar la planilla del período en PDF.
 */
public class PlanillaPanel extends JPanel {

    private static final Color BURDEOS       = GalaxTheme.ACCION_PRIMARIA;
    private static final Color BANNER_BG     = new Color(0xF8, 0xE6, 0xE6);
    private static final Color BANNER_BORDE  = new Color(0xE8, 0xC4, 0xC4);
    private static final Color NEUTRO_BG     = new Color(0xF8, 0xF9, 0xFA);
    private static final Color NEUTRO_BORDE  = new Color(0xE9, 0xEC, 0xEF);

    private final String token;
    private final boolean esAdmin;

    private JComboBox<String> comboPeriodo;
    private DefaultTableModel modelo;
    private JButton btnGenerar, btnMarcarPagada, btnExportar;
    private Planilla planillaActual;
    // Alineados 1:1 con las filas de la tabla (para ajustar descuentos/adicionales por empleado).
    private final List<Integer> idsEmpleado = new ArrayList<>();
    private final List<java.math.BigDecimal> descFila = new ArrayList<>();
    private final List<java.math.BigDecimal> adicFila = new ArrayList<>();

    // Banner KPI (colores mutables que lee el paintComponent)
    private Color bannerBg = NEUTRO_BG, bannerBorde = NEUTRO_BORDE;
    private JLabel lblBannerTexto, lblBannerMonto;
    private JPanel banner, pillWrap;
    private JLabel lblPieTotal;

    public PlanillaPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.getUsuario(token).tieneCapacidadAdmin();

        setLayout(new BorderLayout(0, 10));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirNorte(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        cargar();
    }

    private JComponent construirNorte() {
        JPanel norte = new JPanel(new BorderLayout(0, 10));
        norte.setOpaque(false);

        // ── Toolbar: título · [Período + pill de estado | Exportar · Generar · Pagar]
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Planilla de remuneraciones");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);

        JLabel lblPeriodo = new JLabel("Período:");
        lblPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        lblPeriodo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        der.add(lblPeriodo);
        comboPeriodo = new JComboBox<>(RrhhController.periodosRecientes(12).toArray(new String[0]));
        comboPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodo.addActionListener(e -> cargar());
        der.add(comboPeriodo);

        pillWrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
        pillWrap.setOpaque(false);
        der.add(pillWrap);

        btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.setIcon(Iconos.gris("exportar", 13));
        btnExportar.setIconTextGap(6);
        btnExportar.addActionListener(e -> exportar());
        der.add(btnExportar);
        if (esAdmin) {
            btnGenerar = GalaxTheme.botonPrimario("Generar planilla");
            btnGenerar.setIcon(Iconos.blanco("generar", 13));
            btnGenerar.setIconTextGap(6);
            btnGenerar.addActionListener(e -> generar());
            btnMarcarPagada = GalaxTheme.botonSecundario("Marcar como pagada");
            btnMarcarPagada.setIcon(Iconos.gris("check", 13));
            btnMarcarPagada.setIconTextGap(6);
            btnMarcarPagada.setEnabled(false);
            btnMarcarPagada.addActionListener(e -> marcarPagada());
            der.add(btnGenerar);
            der.add(btnMarcarPagada);
        }
        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        norte.add(barra, BorderLayout.NORTH);

        // ── Banner KPI: costo total de la planilla del período (mockup)
        banner = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bannerBg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g2.setColor(bannerBorde);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 8, 8);
                g2.dispose();
            }
        };
        banner.setOpaque(false);
        banner.setBorder(new EmptyBorder(10, 14, 10, 14));
        lblBannerTexto = new JLabel("—");
        lblBannerTexto.setFont(GalaxTheme.FUENTE_BODY);
        lblBannerTexto.setForeground(BURDEOS);
        lblBannerMonto = new JLabel("—");
        lblBannerMonto.setFont(new Font("Segoe UI", Font.BOLD, 20));
        lblBannerMonto.setForeground(BURDEOS);
        banner.add(lblBannerTexto, BorderLayout.WEST);
        banner.add(lblBannerMonto, BorderLayout.EAST);
        norte.add(banner, BorderLayout.CENTER);
        return norte;
    }

    private JComponent construirTabla() {
        String[] cols = {"Empleado", "Cargo", "Sueldo base", "Días asistidos",
                         "Descuentos", "Adicionales", "Neto"};
        modelo = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(200);
        if (esAdmin) {
            tabla.setToolTipText("Doble clic en un empleado para ajustar sus descuentos/adicionales (planilla Calculada).");
            tabla.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2) editarAjuste(tabla.rowAtPoint(e.getPoint()));
                }
            });
        }
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(null);

        // Pie "Total neto a pagar" (tfoot del mockup)
        JPanel pie = new JPanel(new BorderLayout());
        pie.setBackground(NEUTRO_BG);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(9, 12, 9, 12)));
        JLabel lblPie = new JLabel("Total neto a pagar");
        lblPie.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblPie.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblPieTotal = new JLabel("—");
        lblPieTotal.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblPieTotal.setForeground(BURDEOS);
        pie.add(lblPie, BorderLayout.WEST);
        pie.add(lblPieTotal, BorderLayout.EAST);

        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setOpaque(false);
        contenedor.add(sp, BorderLayout.CENTER);
        contenedor.add(pie, BorderLayout.SOUTH);
        contenedor.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return contenedor;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga la planilla del período activo; lo invoca RrhhModuloView al seleccionar la pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        if (periodo == null) return;

        planillaActual = RrhhController.obtenerPlanillaPorPeriodo(token, periodo);
        modelo.setRowCount(0);
        idsEmpleado.clear(); descFila.clear(); adicFila.clear();
        pillWrap.removeAll();
        if (planillaActual != null) {
            List<Object[]> detalle = RrhhController.obtenerDetallePlanilla(token, planillaActual.getId());
            for (Object[] d : detalle) {
                modelo.addRow(new Object[]{
                    d[0], d[1], Fmt.soles((java.math.BigDecimal) d[2]), d[3],
                    Fmt.soles((java.math.BigDecimal) d[4]), Fmt.soles((java.math.BigDecimal) d[5]),
                    Fmt.soles((java.math.BigDecimal) d[6])
                });
                idsEmpleado.add((Integer) d[7]);
                descFila.add((java.math.BigDecimal) d[4]);
                adicFila.add((java.math.BigDecimal) d[5]);
            }
            bannerBg = BANNER_BG;
            bannerBorde = BANNER_BORDE;
            lblBannerTexto.setForeground(BURDEOS);
            lblBannerTexto.setText("Costo total de planilla · " + periodo
                + " (" + detalle.size() + " empleado" + (detalle.size() == 1 ? "" : "s") + ")");
            lblBannerMonto.setText(Fmt.soles(planillaActual.getTotalNeto()));
            lblPieTotal.setText(Fmt.soles(planillaActual.getTotalNeto()));

            boolean pagada = Planilla.PAGADA.equals(planillaActual.getEstado());
            pillWrap.add(pagada
                ? Componentes.pill("Pagada", GalaxTheme.EXITO, new Color(0xE7, 0xF3, 0xEC))
                : Componentes.pill("Calculada", new Color(0x1B, 0x6C, 0xA8), new Color(0xE8, 0xF1, 0xF8)));
            if (btnMarcarPagada != null)
                btnMarcarPagada.setEnabled(Planilla.CALCULADA.equals(planillaActual.getEstado()) && esAdmin);
        } else {
            bannerBg = NEUTRO_BG;
            bannerBorde = NEUTRO_BORDE;
            lblBannerTexto.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lblBannerTexto.setText("Sin planilla generada para " + periodo);
            lblBannerMonto.setText("");
            lblPieTotal.setText("—");
            pillWrap.add(Componentes.pill("Sin planilla",
                GalaxTheme.TEXTO_SECUNDARIO, new Color(0xF1, 0xF2, 0xF4)));
            if (btnMarcarPagada != null) btnMarcarPagada.setEnabled(false);
        }
        pillWrap.revalidate();
        pillWrap.repaint();
        banner.repaint();
    }

    private void generar() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        if (periodo == null) return;
        int op = JOptionPane.showConfirmDialog(this,
            "¿Generar planilla para el período " + periodo + "?\n"
            + "Se calculará el neto proporcional a los días de asistencia registrados.",
            "Confirmar", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;

        ResultadoRRHH res = RrhhController.generarPlanilla(token, periodo);
        if (res.fueExitoso()) cargar();
        else JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    /** Ajusta descuentos/adicionales del empleado de la fila (solo planilla Calculada). */
    private void editarAjuste(int fila) {
        if (!esAdmin || planillaActual == null || fila < 0 || fila >= idsEmpleado.size()) return;
        if (!Planilla.CALCULADA.equals(planillaActual.getEstado())) {
            JOptionPane.showMessageDialog(this,
                "Solo se pueden ajustar planillas en estado Calculada (no pagadas).",
                "Ajuste no permitido", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        String empleado = String.valueOf(modelo.getValueAt(fila, 0));
        JTextField txtDesc = new JTextField(descFila.get(fila).toPlainString());
        JTextField txtAdic = new JTextField(adicFila.get(fila).toPlainString());
        JPanel form = new JPanel(new GridLayout(0, 1, 0, 4));
        form.add(new JLabel("Empleado: " + empleado));
        form.add(new JLabel("Descuentos (S/):"));  form.add(txtDesc);
        form.add(new JLabel("Adicionales (S/):")); form.add(txtAdic);
        int op = JOptionPane.showConfirmDialog(this, form, "Ajustar planilla",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;
        try {
            java.math.BigDecimal desc = new java.math.BigDecimal(txtDesc.getText().trim());
            java.math.BigDecimal adic = new java.math.BigDecimal(txtAdic.getText().trim());
            ResultadoRRHH r = RrhhController.ajustarDetallePlanilla(
                token, planillaActual.getId(), idsEmpleado.get(fila), desc, adic);
            if (r.fueExitoso()) cargar();
            else JOptionPane.showMessageDialog(this, r.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Ingrese montos numéricos válidos (ej. 50.00).",
                "Error", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void marcarPagada() {
        if (planillaActual == null) return;
        int op = JOptionPane.showConfirmDialog(this,
            "¿Marcar la planilla " + planillaActual.getPeriodo() + " como PAGADA?\nEsta acción no se puede revertir.",
            "Confirmar pago", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;

        ResultadoRRHH res = RrhhController.marcarPlanillaPagada(token, planillaActual.getId());
        if (res.fueExitoso()) cargar();
        else JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // ── Exportar (documento operativo: planilla mensual en PDF) ──────────────

    private void exportar() {
        if (planillaActual == null) {
            JOptionPane.showMessageDialog(this, "No hay planilla generada para este período.",
                "Sin datos", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Doc doc = new Doc("Planilla de remuneraciones")
            .meta("Período", planillaActual.getPeriodo())
            .meta("Estado", planillaActual.getEstado())
            .par("Total neto", Fmt.soles(planillaActual.getTotalNeto()));
        List<String[]> filas = new ArrayList<>();
        for (int i = 0; i < modelo.getRowCount(); i++)
            filas.add(new String[]{
                String.valueOf(modelo.getValueAt(i, 0)), String.valueOf(modelo.getValueAt(i, 1)),
                String.valueOf(modelo.getValueAt(i, 2)), String.valueOf(modelo.getValueAt(i, 3)),
                String.valueOf(modelo.getValueAt(i, 4)), String.valueOf(modelo.getValueAt(i, 5)),
                String.valueOf(modelo.getValueAt(i, 6))
            });
        doc.tabla(new String[]{"Empleado", "Cargo", "Sueldo base", "Días", "Descuentos", "Adicionales", "Neto"}, filas);
        ExportadorErp.exportarDesde(this, "planilla_" + planillaActual.getPeriodo(), doc);
    }
}

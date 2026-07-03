package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.Planilla;
import galax.erp.seguridad.GestorSesion;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * PlanillaPanel — pestaña "Planilla" del módulo RR. HH. (Should RF-RH-03),
 * extraída del antiguo JFrame RrhhView (tab 3) al patrón in-shell. Generación
 * proporcional a la asistencia (Administrador), marcar como pagada y exportar
 * la planilla del período en PDF (documento operativo, RF-RH-03 + documentación).
 */
public class PlanillaPanel extends JPanel {

    private final String token;
    private final boolean esAdmin;

    private JComboBox<String> comboPeriodo;
    private DefaultTableModel modelo;
    private JLabel lblTotalNeto, lblEstado;
    private JButton btnGenerar, btnMarcarPagada, btnExportar;
    private Planilla planillaActual;

    public PlanillaPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.getUsuario(token).esAdministrador();

        setLayout(new BorderLayout(0, 10));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirNorte(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        cargar();
    }

    private JComponent construirNorte() {
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Planilla de remuneraciones");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        comboPeriodo = new JComboBox<>(RrhhController.periodosRecientes(12).toArray(new String[0]));
        comboPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodo.addActionListener(e -> cargar());
        der.add(comboPeriodo);
        btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        der.add(btnExportar);
        if (esAdmin) {
            btnGenerar = GalaxTheme.botonPrimario("Generar planilla");
            btnGenerar.addActionListener(e -> generar());
            btnMarcarPagada = GalaxTheme.botonSecundario("Marcar como pagada");
            btnMarcarPagada.setEnabled(false);
            btnMarcarPagada.addActionListener(e -> marcarPagada());
            der.add(btnGenerar);
            der.add(btnMarcarPagada);
        }
        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        norte.add(barra, BorderLayout.NORTH);

        JPanel resumen = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 4));
        resumen.setOpaque(false);
        lblTotalNeto = new JLabel("Total neto: —");
        lblTotalNeto.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblTotalNeto.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblEstado = new JLabel("Estado: —");
        lblEstado.setFont(GalaxTheme.FUENTE_BODY);
        lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        resumen.add(lblTotalNeto);
        resumen.add(lblEstado);
        norte.add(resumen, BorderLayout.CENTER);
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
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga la planilla del período activo; lo invoca RrhhModuloView al seleccionar la pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        if (periodo == null) return;

        planillaActual = RrhhController.obtenerPlanillaPorPeriodo(token, periodo);
        modelo.setRowCount(0);
        if (planillaActual != null) {
            lblTotalNeto.setText("Total neto: " + Fmt.soles(planillaActual.getTotalNeto()));
            lblEstado.setText("Estado: " + planillaActual.getEstado());
            if (btnMarcarPagada != null)
                btnMarcarPagada.setEnabled(Planilla.CALCULADA.equals(planillaActual.getEstado()) && esAdmin);
            for (Object[] d : RrhhController.obtenerDetallePlanilla(token, planillaActual.getId())) {
                modelo.addRow(new Object[]{
                    d[0], d[1], Fmt.soles((java.math.BigDecimal) d[2]), d[3],
                    Fmt.soles((java.math.BigDecimal) d[4]), Fmt.soles((java.math.BigDecimal) d[5]),
                    Fmt.soles((java.math.BigDecimal) d[6])
                });
            }
        } else {
            lblTotalNeto.setText("Total neto: —");
            lblEstado.setText("Estado: Sin planilla");
            if (btnMarcarPagada != null) btnMarcarPagada.setEnabled(false);
        }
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

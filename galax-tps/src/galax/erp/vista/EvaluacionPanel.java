package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.Empleado;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.List;

/**
 * EvaluacionPanel — pestaña "Evaluación" del módulo RR. HH. (Could RF-RH-04).
 * El Administrador registra evaluaciones (7 criterios 1-5); el doble clic sobre
 * una fila abre el detalle (EvaluacionDetalleDialog, espejo del mockup) donde
 * el Gerente aprueba o devuelve las pendientes viendo los criterios.
 */
public class EvaluacionPanel extends JPanel {

    private final String token;
    private final boolean esAdmin;
    private final boolean esGerente;

    private JComboBox<String> comboPeriodo;
    private DefaultTableModel modelo;
    private JTable tabla;

    public EvaluacionPanel(String token) {
        this.token     = token;
        this.esAdmin   = GestorSesion.getUsuario(token).tieneCapacidadAdmin();
        this.esGerente = GestorSesion.getUsuario(token).esGerente();

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        JLabel pista = new JLabel("Doble clic sobre una evaluación para ver su detalle"
            + (esGerente ? " y aprobarla o devolverla." : "."));
        pista.setFont(GalaxTheme.FUENTE_CAPTION);
        pista.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(pista, BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Evaluación de desempeño");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        comboPeriodo = new JComboBox<>(RrhhController.periodosEvaluacion().toArray(new String[0]));
        comboPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodo.addActionListener(e -> cargar());
        der.add(comboPeriodo);
        if (esAdmin) {
            JButton btnNueva = GalaxTheme.botonPrimario("Nueva evaluación");
            btnNueva.setIcon(Iconos.blanco("plus", 13));
            btnNueva.setIconTextGap(6);
            btnNueva.addActionListener(e -> abrirDialogo());
            der.add(btnNueva);
        }
        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        String[] cols = {"ID", "Empleado", "Cargo", "Período", "Puntaje (1-5)", "Estado", "Fecha registro"};
        modelo = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(40);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(200);
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() != 2) return;
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila < 0) return;
                abrirDetalle(fila);
            }
        });
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga las evaluaciones del período/rol activo; lo invoca RrhhModuloView al mostrar la pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        if (periodo == null) return;
        // Gerente sin doble rol ve la bandeja de pendientes; Admin ve todo el período.
        List<Object[]> filas = (esGerente && !esAdmin)
            ? RrhhController.listarEvaluacionesPendientes(token)
            : RrhhController.listarEvaluaciones(token, periodo);

        modelo.setRowCount(0);
        for (Object[] f : filas) {
            modelo.addRow(new Object[]{
                f[0], f[1], f[2], f[3],
                f[4] != null ? ((BigDecimal) f[4]).setScale(2).toPlainString() : "—",
                f[5], f[6] != null ? f[6].toString() : "—"
            });
        }
    }

    /** Abre el detalle de la evaluación (mockup): el Gerente resuelve desde ahí. */
    private void abrirDetalle(int fila) {
        int idEval = (Integer) tabla.getValueAt(fila, 0);
        String empleado = String.valueOf(tabla.getValueAt(fila, 1));
        String cargo = String.valueOf(tabla.getValueAt(fila, 2));
        Window owner = SwingUtilities.getWindowAncestor(this);
        new EvaluacionDetalleDialog(owner, token, idEval, empleado, cargo, esGerente, this::cargar);
    }

    // ── Diálogo — Nueva evaluación ────────────────────────────────────────────

    private void abrirDialogo() {
        List<Empleado> empleados = RrhhController.listarEmpleadosActivos(token);
        if (empleados.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay empleados activos.", "Aviso",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, "Nueva evaluación de desempeño", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(560, 520);
        dlg.setLocationRelativeTo(owner);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(16, 24, 8, 24));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);

        String[] nombresEmp = empleados.stream()
            .map(e -> e.getId() + " - " + e.getNombres() + " " + e.getApellidos())
            .toArray(String[]::new);
        JComboBox<String> cboEmp = new JComboBox<>(nombresEmp);
        cboEmp.setFont(GalaxTheme.FUENTE_BODY);

        List<String> periodosEval = RrhhController.periodosEvaluacion();
        JComboBox<String> cboPeriodo = new JComboBox<>(periodosEval.toArray(new String[0]));
        cboPeriodo.setFont(GalaxTheme.FUENTE_BODY);

        JSpinner[] spinners = new JSpinner[RrhhController.CRITERIOS.length];
        for (int i = 0; i < spinners.length; i++) spinners[i] = new JSpinner(new SpinnerNumberModel(3, 1, 5, 1));

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.35;
        form.add(etiqueta("Empleado *"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(cboEmp, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.35;
        form.add(etiqueta("Período *"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(cboPeriodo, gbc);

        JSeparator sep = new JSeparator();
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2; gbc.insets = new Insets(8, 4, 4, 4);
        form.add(sep, gbc);
        gbc.gridwidth = 1; gbc.insets = new Insets(4, 4, 4, 4);

        // Etiquetas centralizadas en el controlador (mismas del mockup y del detalle)
        for (int i = 0; i < RrhhController.CRITERIOS.length; i++) {
            gbc.gridx = 0; gbc.gridy = 3 + i; gbc.weightx = 0.6;
            form.add(etiqueta(RrhhController.etiquetaCriterio(RrhhController.CRITERIOS[i])), gbc);
            gbc.gridx = 1; gbc.weightx = 0.4;
            form.add(spinners[i], gbc);
        }

        gbc.gridx = 0; gbc.gridy = 3 + spinners.length; gbc.weightx = 0.35;
        form.add(etiqueta("Comentarios"), gbc);
        JTextField txtComentarios = campo("");
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(txtComentarios, gbc);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar evaluación");
        btnGuardar.addActionListener(e -> {
            try {
                int idEmp = empleados.get(cboEmp.getSelectedIndex()).getId();
                String periodo = (String) cboPeriodo.getSelectedItem();
                int[] puntajes = new int[spinners.length];
                for (int i = 0; i < spinners.length; i++) puntajes[i] = (Integer) spinners[i].getValue();
                String comentarios = txtComentarios.getText().trim();

                ResultadoRRHH res = RrhhController.registrarEvaluacion(
                    token, idEmp, periodo, puntajes, comentarios.isEmpty() ? null : comentarios);
                if (res.fueExitoso()) { dlg.dispose(); cargar(); }
                else JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
        botones.add(btnCancelar);
        botones.add(btnGuardar);

        dlg.add(new JScrollPane(form), BorderLayout.CENTER);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.ACCION_SECUNDARIA);
        return l;
    }

    private JTextField campo(String texto) {
        JTextField tf = new JTextField(texto);
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }
}

package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.Empleado;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AsistenciaPanel — pestaña "Asistencia" del módulo RR. HH. (Should RF-RH-02),
 * extraída del antiguo JFrame RrhhView (tab 2) al patrón in-shell. Selector de
 * período + KPIs (% asistencia, presentes/tardanzas/ausentes) + registro modal
 * (solo Administrador).
 */
public class AsistenciaPanel extends JPanel {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] ESTADOS = {"PRESENTE", "TARDANZA", "AUSENTE"};

    private final String token;
    private final boolean esAdmin;

    private JComboBox<String> comboPeriodo;
    private DefaultTableModel modelo;
    private JLabel lblPct, lblPresentes, lblTardanzas, lblAusentes;

    public AsistenciaPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.getUsuario(token).tieneCapacidadAdmin();

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirNorte(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        cargar();
    }

    private JComponent construirNorte() {
        JPanel norte = new JPanel(new BorderLayout(0, 10));
        norte.setOpaque(false);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Control de asistencia");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        comboPeriodo = new JComboBox<>(RrhhController.periodosRecientes(12).toArray(new String[0]));
        comboPeriodo.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodo.addActionListener(e -> cargar());
        der.add(comboPeriodo);
        if (esAdmin) {
            JButton btnRegistrar = GalaxTheme.botonPrimario("Registrar asistencia");
            btnRegistrar.addActionListener(e -> abrirDialogo());
            der.add(btnRegistrar);
        }
        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        norte.add(barra, BorderLayout.NORTH);

        JPanel kpis = new JPanel(new GridLayout(1, 4, 10, 0));
        kpis.setOpaque(false);
        lblPct       = new JLabel("—%");
        lblPresentes = new JLabel("—");
        lblTardanzas = new JLabel("—");
        lblAusentes  = new JLabel("—");
        kpis.add(Componentes.kpiPlano("Asistencia", "—", GalaxTheme.EXITO));
        kpis.add(Componentes.kpiPlano("Presentes", "—"));
        kpis.add(Componentes.kpiPlano("Tardanzas", "—"));
        kpis.add(Componentes.kpiPlano("Ausentes", "—"));
        norte.add(kpis, BorderLayout.CENTER);
        // kpiPlano no expone el JLabel de valor: usamos etiquetas propias sincronizadas abajo.
        this.kpisFila = kpis;
        return norte;
    }

    private JPanel kpisFila;

    private JComponent construirTabla() {
        String[] cols = {"Empleado", "Fecha", "Estado", "Hora entrada", "Hora salida", "Horas trab."};
        modelo = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {200, 90, 100, 100, 100, 90};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga la tabla del período activo; lo invoca RrhhModuloView al seleccionar la pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        String periodo = (String) comboPeriodo.getSelectedItem();
        if (periodo == null) return;

        List<Object[]> filas = RrhhController.listarAsistenciaConNombre(token, periodo);
        modelo.setRowCount(0);
        int presentes = 0, tardanzas = 0, ausentes = 0;
        for (Object[] f : filas) {
            String estado = (String) f[3];
            if ("PRESENTE".equals(estado)) presentes++;
            else if ("TARDANZA".equals(estado)) tardanzas++;
            else ausentes++;
            LocalTime ent = toLocalTime(f[4]);
            LocalTime sal = toLocalTime(f[5]);
            String horas = "—";
            if (ent != null && sal != null && sal.isAfter(ent)) {
                long mins = Duration.between(ent, sal).toMinutes();
                horas = (mins / 60) + "h " + String.format("%02dm", mins % 60);
            }
            modelo.addRow(new Object[]{
                f[1], f[2] != null ? ((LocalDate) f[2]).format(FMT_FECHA) : "—", estado,
                f[4] != null ? f[4].toString() : "—", f[5] != null ? f[5].toString() : "—", horas
            });
        }
        int pct = RrhhController.pctAsistenciaMes(token, periodo);
        actualizarKpis(pct, presentes, tardanzas, ausentes);
    }

    private void actualizarKpis(int pct, int presentes, int tardanzas, int ausentes) {
        kpisFila.removeAll();
        kpisFila.add(Componentes.kpiPlano("Asistencia", pct + "%", GalaxTheme.EXITO));
        kpisFila.add(Componentes.kpiPlano("Presentes", String.valueOf(presentes)));
        kpisFila.add(Componentes.kpiPlano("Tardanzas", String.valueOf(tardanzas)));
        kpisFila.add(Componentes.kpiPlano("Ausentes", String.valueOf(ausentes)));
        kpisFila.revalidate();
        kpisFila.repaint();
    }

    // ── Diálogo — Registrar asistencia ───────────────────────────────────────

    private void abrirDialogo() {
        List<Empleado> empleados = RrhhController.listarEmpleadosActivos(token);
        if (empleados.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay empleados activos.", "Aviso",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, "Registrar asistencia", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(420, 320);
        dlg.setLocationRelativeTo(owner);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 4, 5, 4);

        String[] nombresEmp = empleados.stream()
            .map(e -> e.getId() + " - " + e.getNombres() + " " + e.getApellidos())
            .toArray(String[]::new);
        JComboBox<String> cboEmp = new JComboBox<>(nombresEmp);
        cboEmp.setFont(GalaxTheme.FUENTE_BODY);

        JTextField txtFecha = campo(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        JComboBox<String> cboEstado = new JComboBox<>(ESTADOS);
        cboEstado.setFont(GalaxTheme.FUENTE_BODY);
        JTextField txtEntrada = campo("08:00");
        JTextField txtSalida  = campo("17:00");

        Object[][] campos = {
            {"Empleado *", cboEmp}, {"Fecha (YYYY-MM-DD) *", txtFecha},
            {"Estado *", cboEstado}, {"Hora entrada", txtEntrada}, {"Hora salida", txtSalida}
        };
        for (int i = 0; i < campos.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.4;
            JLabel lbl = new JLabel((String) campos[i][0]);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            lbl.setForeground(GalaxTheme.ACCION_SECUNDARIA);
            form.add(lbl, gbc);
            gbc.gridx = 1; gbc.weightx = 0.6;
            form.add((Component) campos[i][1], gbc);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> {
            try {
                int idEmp = empleados.get(cboEmp.getSelectedIndex()).getId();
                LocalDate fecha = LocalDate.parse(txtFecha.getText().trim());
                String estado = (String) cboEstado.getSelectedItem();
                LocalTime entrada = txtEntrada.getText().trim().isEmpty() ? null : LocalTime.parse(txtEntrada.getText().trim());
                LocalTime salida  = txtSalida.getText().trim().isEmpty()  ? null : LocalTime.parse(txtSalida.getText().trim());

                ResultadoRRHH res = RrhhController.registrarAsistencia(token, idEmp, fecha, estado, entrada, salida);
                if (res.fueExitoso()) { dlg.dispose(); cargar(); }
                else JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Dato inválido: " + ex.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        botones.add(btnCancelar);
        botones.add(btnGuardar);

        dlg.add(form, BorderLayout.CENTER);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private JTextField campo(String texto) {
        JTextField tf = new JTextField(texto);
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }

    /** Convierte a LocalTime tanto java.time.LocalTime como java.sql.Time (según el driver). */
    private static LocalTime toLocalTime(Object o) {
        if (o instanceof LocalTime) return (LocalTime) o;
        if (o instanceof java.sql.Time) return ((java.sql.Time) o).toLocalTime();
        return null;
    }
}

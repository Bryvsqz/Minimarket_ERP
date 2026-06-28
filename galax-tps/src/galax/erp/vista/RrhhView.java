package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.*;
import galax.erp.dominio.*;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * RrhhView — módulo Recursos Humanos (M5).
 * Espejo Swing de galax_empleados_lista, galax_asistencia_control,
 * galax_planilla y galax_evaluacion_desempeno.
 *
 * Cuatro pestañas en un único JFrame:
 *   1. Empleados   (RF-RH-01)
 *   2. Asistencia  (RF-RH-02)
 *   3. Planilla    (RF-RH-03)
 *   4. Evaluación  (RF-RH-04)
 *
 * "Nuevo / Editar / Baja" solo disponibles para Administrador.
 * "Aprobar / Devolver" evaluación solo para Gerente.
 */
public class RrhhView extends JFrame {

    private final String  token;
    private final boolean esAdmin;
    private final boolean esGerente;

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String[] ESTADOS_ASISTENCIA = {"PRESENTE", "TARDANZA", "AUSENTE"};

    // ── Pestañas ──────────────────────────────────────────────────────────────
    private static final String TAB_EMPLEADOS  = "empleados";
    private static final String TAB_ASISTENCIA = "asistencia";
    private static final String TAB_PLANILLA   = "planilla";
    private static final String TAB_EVALUACION = "evaluacion";

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel     panelCards  = new JPanel(cardLayout);
    private JToggleButton[]  tabButtons;

    // ── Componentes tab Empleados ─────────────────────────────────────────────
    private DefaultTableModel modeloEmpleados;
    private JTable            tablaEmpleados;
    private List<Empleado>    listaEmpleados;

    // ── Componentes tab Asistencia ────────────────────────────────────────────
    private DefaultTableModel modeloAsistencia;
    private JComboBox<String> comboPeriodoAsist;
    private JLabel            lblPctAsist, lblTotalPresentes, lblTotalTardanzas, lblTotalAusentes;

    // ── Componentes tab Planilla ──────────────────────────────────────────────
    private DefaultTableModel modeloPlanilla;
    private JComboBox<String> comboPeriodoPlanilla;
    private JLabel            lblTotalNetoPlanilla, lblEstadoPlanilla;
    private JButton           btnGenerarPlanilla, btnMarcarPagada;
    private Planilla          planillaActual;

    // ── Componentes tab Evaluación ────────────────────────────────────────────
    private DefaultTableModel modeloEvaluacion;
    private JComboBox<String> comboPeriodoEval;
    private JButton           btnAprobar, btnDevolver;

    public RrhhView(String token) {
        this(token, TAB_EMPLEADOS);
    }

    public RrhhView(String token, String tabInicial) {
        this.token     = token;
        this.esAdmin   = GestorSesion.getUsuario(token).esAdministrador();
        this.esGerente = GestorSesion.getUsuario(token).esGerente();

        setTitle("GALAX ERP — Recursos Humanos");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 700);
        setMinimumSize(new Dimension(920, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(),     BorderLayout.CENTER);

        seleccionarTab(tabInicial);
        cargarTodo();
    }

    // =========================================================================
    //   ENCABEZADO
    // =========================================================================

    private JPanel construirEncabezado() {
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        contenedor.add(acento, BorderLayout.NORTH);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(new EmptyBorder(10, 20, 10, 20));

        JLabel logo = new JLabel("GALAX");
        logo.setFont(GalaxTheme.FUENTE_TITULO);
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);

        JLabel modulo = new JLabel("  Recursos Humanos");
        modulo.setFont(GalaxTheme.FUENTE_BODY);
        modulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        izq.setOpaque(false);
        izq.add(logo);
        izq.add(modulo);
        barra.add(izq, BorderLayout.WEST);
        barra.add(construirTabBar(), BorderLayout.CENTER);
        contenedor.add(barra, BorderLayout.CENTER);
        return contenedor;
    }

    private JPanel construirTabBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        bar.setOpaque(false);

        String[] labels = {"Empleados", "Asistencia", "Planilla", "Evaluación"};
        String[] claves = {TAB_EMPLEADOS, TAB_ASISTENCIA, TAB_PLANILLA, TAB_EVALUACION};
        tabButtons = new JToggleButton[labels.length];
        ButtonGroup grupo = new ButtonGroup();

        for (int i = 0; i < labels.length; i++) {
            JToggleButton btn = crearTabButton(labels[i]);
            final String clave = claves[i];
            btn.addActionListener(e -> { seleccionarTab(clave); cargarTodo(); });
            grupo.add(btn);
            tabButtons[i] = btn;
            bar.add(btn);
        }
        return bar;
    }

    private JToggleButton crearTabButton(String texto) {
        JToggleButton btn = new JToggleButton(texto);
        btn.setFont(GalaxTheme.FUENTE_BODY);
        btn.setFocusPainted(false);
        btn.setPreferredSize(new Dimension(110, 32));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private void seleccionarTab(String clave) {
        cardLayout.show(panelCards, clave);
        String[] claves = {TAB_EMPLEADOS, TAB_ASISTENCIA, TAB_PLANILLA, TAB_EVALUACION};
        for (int i = 0; i < claves.length; i++)
            if (tabButtons != null) tabButtons[i].setSelected(claves[i].equals(clave));
    }

    // =========================================================================
    //   CUERPO
    // =========================================================================

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(16, 20, 16, 20));

        panelCards.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panelCards.add(construirTabEmpleados(),  TAB_EMPLEADOS);
        panelCards.add(construirTabAsistencia(), TAB_ASISTENCIA);
        panelCards.add(construirTabPlanilla(),   TAB_PLANILLA);
        panelCards.add(construirTabEvaluacion(), TAB_EVALUACION);

        cuerpo.add(panelCards, BorderLayout.CENTER);
        return cuerpo;
    }

    // =========================================================================
    //   TAB 1 — EMPLEADOS (RF-RH-01)
    // =========================================================================

    private JPanel construirTabEmpleados() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // Barra de acciones
        JPanel barraAcciones = new JPanel(new BorderLayout());
        barraAcciones.setBackground(GalaxTheme.FONDO_PANEL);
        barraAcciones.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titulo = tituloBarra("Maestro de empleados");
        barraAcciones.add(titulo, BorderLayout.WEST);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.setOpaque(false);

        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo");
            btnNuevo.addActionListener(e -> abrirDialogoEmpleado(null));
            JButton btnEditar = GalaxTheme.botonSecundario("Editar");
            btnEditar.addActionListener(e -> editarEmpleadoSeleccionado());
            JButton btnBaja = GalaxTheme.botonSecundario("Dar de baja");
            btnBaja.addActionListener(e -> darDeBajaEmpleadoSeleccionado());
            acciones.add(btnNuevo);
            acciones.add(btnEditar);
            acciones.add(btnBaja);
        }

        JButton btnRefrescar = GalaxTheme.botonGhost("Refrescar");
        btnRefrescar.addActionListener(e -> cargarEmpleados());
        acciones.add(btnRefrescar);
        barraAcciones.add(acciones, BorderLayout.EAST);
        panel.add(barraAcciones, BorderLayout.NORTH);

        // Tabla
        String[] cols = {"ID", "DNI", "Nombres y Apellidos", "Cargo", "Contrato",
                         "Ing. laboral", "Remuneración", "Estado"};
        modeloEmpleados = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaEmpleados = new JTable(modeloEmpleados);
        aplicarEstiloTabla(tablaEmpleados);
        tablaEmpleados.getColumnModel().getColumn(0).setPreferredWidth(40);
        tablaEmpleados.getColumnModel().getColumn(1).setPreferredWidth(80);
        tablaEmpleados.getColumnModel().getColumn(2).setPreferredWidth(220);
        tablaEmpleados.getColumnModel().getColumn(6).setPreferredWidth(100);

        JScrollPane scroll = new JScrollPane(tablaEmpleados);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private void cargarEmpleados() {
        listaEmpleados = RrhhController.listarEmpleados(token);
        modeloEmpleados.setRowCount(0);
        for (Empleado e : listaEmpleados) {
            modeloEmpleados.addRow(new Object[]{
                e.getId(), e.getDni(),
                e.getNombres() + " " + e.getApellidos(),
                e.getCargo(), e.getTipoContrato(),
                e.getFechaIngreso() != null ? e.getFechaIngreso().format(FMT_FECHA) : "—",
                "S/ " + e.getRemuneracionBase(),
                e.getEstado()
            });
        }
    }

    private void abrirDialogoEmpleado(Empleado existente) {
        JDialog dlg = new JDialog(this,
            existente == null ? "Nuevo empleado" : "Editar empleado", true);
        dlg.setSize(520, 440);
        dlg.setLocationRelativeTo(this);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);

        JTextField txtDni         = new JTextField(existente != null ? existente.getDni() : "", 10);
        JTextField txtNombres     = new JTextField(existente != null ? existente.getNombres() : "", 20);
        JTextField txtApellidos   = new JTextField(existente != null ? existente.getApellidos() : "", 20);
        JTextField txtCargo       = new JTextField(existente != null ? existente.getCargo() : "", 20);
        String[] contratos = {"PLAZO_FIJO", "INDEFINIDO", "PRACTICAS", "PART_TIME"};
        JComboBox<String> cboContrato = new JComboBox<>(contratos);
        if (existente != null) cboContrato.setSelectedItem(existente.getTipoContrato());
        JTextField txtIngreso     = new JTextField(
            existente != null && existente.getFechaIngreso() != null
                ? existente.getFechaIngreso().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")), 12);
        JTextField txtRemuneracion = new JTextField(
            existente != null ? existente.getRemuneracionBase().toPlainString() : "1025.00", 12);

        Object[][] campos = {
            {"DNI *", txtDni}, {"Nombres *", txtNombres}, {"Apellidos *", txtApellidos},
            {"Cargo *", txtCargo}, {"Tipo contrato *", cboContrato},
            {"Fecha ingreso (YYYY-MM-DD) *", txtIngreso}, {"Remuneración base (S/) *", txtRemuneracion}
        };

        for (int i = 0; i < campos.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.3;
            JLabel lbl = new JLabel((String) campos[i][0]);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            form.add(lbl, gbc);
            gbc.gridx = 1; gbc.weightx = 0.7;
            form.add((Component) campos[i][1], gbc);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PANEL);
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> {
            try {
                String dni    = txtDni.getText().trim();
                String nombres = txtNombres.getText().trim();
                String apells  = txtApellidos.getText().trim();
                String cargo   = txtCargo.getText().trim();
                String contrato = (String) cboContrato.getSelectedItem();
                LocalDate fi   = LocalDate.parse(txtIngreso.getText().trim());
                BigDecimal rem = new BigDecimal(txtRemuneracion.getText().trim());

                ResultadoRRHH res;
                if (existente == null) {
                    res = RrhhController.crearEmpleado(token, dni, nombres, apells,
                        cargo, contrato, fi, rem, null);
                } else {
                    existente.setDni(dni); existente.setNombres(nombres);
                    existente.setApellidos(apells); existente.setCargo(cargo);
                    existente.setTipoContrato(contrato); existente.setFechaIngreso(fi);
                    existente.setRemuneracionBase(rem);
                    res = RrhhController.actualizarEmpleado(token, existente);
                }

                if (res.fueExitoso()) {
                    dlg.dispose();
                    cargarEmpleados();
                } else {
                    JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
                }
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

    private void editarEmpleadoSeleccionado() {
        int fila = tablaEmpleados.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione un empleado.", "Aviso",
            JOptionPane.INFORMATION_MESSAGE); return; }
        abrirDialogoEmpleado(listaEmpleados.get(fila));
    }

    private void darDeBajaEmpleadoSeleccionado() {
        int fila = tablaEmpleados.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione un empleado.", "Aviso",
            JOptionPane.INFORMATION_MESSAGE); return; }
        Empleado emp = listaEmpleados.get(fila);
        int op = JOptionPane.showConfirmDialog(this,
            "¿Dar de baja a " + emp.getNombres() + " " + emp.getApellidos() + "?",
            "Confirmar baja", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = RrhhController.darDeBajaEmpleado(token, emp.getId());
        if (res.fueExitoso()) cargarEmpleados();
        else JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // =========================================================================
    //   TAB 2 — ASISTENCIA (RF-RH-02)
    // =========================================================================

    private JPanel construirTabAsistencia() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // Barra superior
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titulo = tituloBarra("Control de asistencia");
        barra.add(titulo, BorderLayout.WEST);

        JPanel controles = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controles.setOpaque(false);

        comboPeriodoAsist = new JComboBox<>(RrhhController.periodosRecientes(12).toArray(new String[0]));
        comboPeriodoAsist.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodoAsist.addActionListener(e -> cargarAsistencia());
        controles.add(new JLabel("Período:"));
        controles.add(comboPeriodoAsist);

        if (esAdmin) {
            JButton btnRegistrar = GalaxTheme.botonPrimario("Registrar asistencia");
            btnRegistrar.addActionListener(e -> abrirDialogoAsistencia());
            controles.add(btnRegistrar);
        }
        barra.add(controles, BorderLayout.EAST);
        panel.add(barra, BorderLayout.NORTH);

        // KPIs
        JPanel kpis = new JPanel(new GridLayout(1, 4, 12, 0));
        kpis.setOpaque(false);
        kpis.setBorder(new EmptyBorder(0, 0, 8, 0));
        lblPctAsist       = crearKpiLabel("Asistencia", "—%");
        lblTotalPresentes = crearKpiLabel("Presentes", "—");
        lblTotalTardanzas = crearKpiLabel("Tardanzas", "—");
        lblTotalAusentes  = crearKpiLabel("Ausentes", "—");
        kpis.add(lblPctAsist.getParent());
        kpis.add(lblTotalPresentes.getParent());
        kpis.add(lblTotalTardanzas.getParent());
        kpis.add(lblTotalAusentes.getParent());
        panel.add(kpis, BorderLayout.NORTH);

        // Panel compuesto: barra + KPIs
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);
        norte.add(barra, BorderLayout.NORTH);
        norte.add(kpis,  BorderLayout.CENTER);
        panel.add(norte, BorderLayout.NORTH);

        // Tabla
        String[] cols = {"ID", "Empleado", "Fecha", "Estado", "Hora entrada", "Hora salida"};
        modeloAsistencia = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloAsistencia);
        aplicarEstiloTabla(tabla);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private void cargarAsistencia() {
        String periodo = (String) comboPeriodoAsist.getSelectedItem();
        if (periodo == null) return;

        List<Object[]> filas = RrhhController.listarAsistenciaConNombre(token, periodo);
        modeloAsistencia.setRowCount(0);
        int presentes = 0, tardanzas = 0, ausentes = 0;
        for (Object[] f : filas) {
            String estado = (String) f[3];
            if ("PRESENTE".equals(estado)) presentes++;
            else if ("TARDANZA".equals(estado)) tardanzas++;
            else ausentes++;
            modeloAsistencia.addRow(new Object[]{
                f[0], f[1],
                f[2] != null ? ((LocalDate) f[2]).format(FMT_FECHA) : "—",
                estado,
                f[4] != null ? f[4].toString() : "—",
                f[5] != null ? f[5].toString() : "—"
            });
        }
        int pct = RrhhController.pctAsistenciaMes(token, periodo);
        lblPctAsist.setText(pct + "%");
        lblTotalPresentes.setText(String.valueOf(presentes));
        lblTotalTardanzas.setText(String.valueOf(tardanzas));
        lblTotalAusentes.setText(String.valueOf(ausentes));
    }

    private void abrirDialogoAsistencia() {
        List<Empleado> empleados = RrhhController.listarEmpleadosActivos(token);
        if (empleados.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay empleados activos.", "Aviso",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JDialog dlg = new JDialog(this, "Registrar asistencia", true);
        dlg.setSize(420, 320);
        dlg.setLocationRelativeTo(this);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(5, 4, 5, 4);

        // Combo de empleados
        String[] nombresEmp = empleados.stream()
            .map(e -> e.getId() + " - " + e.getNombres() + " " + e.getApellidos())
            .toArray(String[]::new);
        JComboBox<String> cboEmp = new JComboBox<>(nombresEmp);

        JTextField txtFecha = new JTextField(LocalDate.now().format(
            DateTimeFormatter.ofPattern("yyyy-MM-dd")), 12);
        JComboBox<String> cboEstado = new JComboBox<>(ESTADOS_ASISTENCIA);
        JTextField txtEntrada = new JTextField("08:00", 6);
        JTextField txtSalida  = new JTextField("17:00", 6);

        Object[][] campos = {
            {"Empleado *", cboEmp}, {"Fecha (YYYY-MM-DD) *", txtFecha},
            {"Estado *", cboEstado}, {"Hora entrada", txtEntrada}, {"Hora salida", txtSalida}
        };
        for (int i = 0; i < campos.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.4;
            JLabel lbl = new JLabel((String) campos[i][0]);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            form.add(lbl, gbc);
            gbc.gridx = 1; gbc.weightx = 0.6;
            form.add((Component) campos[i][1], gbc);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PANEL);
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> {
            try {
                int idx = cboEmp.getSelectedIndex();
                int idEmp = empleados.get(idx).getId();
                LocalDate fecha = LocalDate.parse(txtFecha.getText().trim());
                String estado = (String) cboEstado.getSelectedItem();
                LocalTime entrada = txtEntrada.getText().trim().isEmpty()
                    ? null : LocalTime.parse(txtEntrada.getText().trim());
                LocalTime salida = txtSalida.getText().trim().isEmpty()
                    ? null : LocalTime.parse(txtSalida.getText().trim());

                ResultadoRRHH res = RrhhController.registrarAsistencia(
                    token, idEmp, fecha, estado, entrada, salida);
                if (res.fueExitoso()) {
                    dlg.dispose();
                    cargarAsistencia();
                } else {
                    JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error",
                        JOptionPane.ERROR_MESSAGE);
                }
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

    // =========================================================================
    //   TAB 3 — PLANILLA (RF-RH-03)
    // =========================================================================

    private JPanel construirTabPlanilla() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // Barra superior
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titulo = tituloBarra("Planilla de remuneraciones");
        barra.add(titulo, BorderLayout.WEST);

        JPanel controles = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controles.setOpaque(false);

        comboPeriodoPlanilla = new JComboBox<>(RrhhController.periodosRecientes(12).toArray(new String[0]));
        comboPeriodoPlanilla.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodoPlanilla.addActionListener(e -> cargarPlanilla());
        controles.add(new JLabel("Período:"));
        controles.add(comboPeriodoPlanilla);

        if (esAdmin) {
            btnGenerarPlanilla = GalaxTheme.botonPrimario("Generar planilla");
            btnGenerarPlanilla.addActionListener(e -> generarPlanillaAccion());
            btnMarcarPagada = GalaxTheme.botonSecundario("Marcar como pagada");
            btnMarcarPagada.setEnabled(false);
            btnMarcarPagada.addActionListener(e -> marcarPagadaAccion());
            controles.add(btnGenerarPlanilla);
            controles.add(btnMarcarPagada);
        }
        barra.add(controles, BorderLayout.EAST);
        panel.add(barra, BorderLayout.NORTH);

        // Resumen de planilla
        JPanel resumen = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 4));
        resumen.setBackground(GalaxTheme.FONDO_PANEL);
        resumen.setBorder(new EmptyBorder(6, 14, 6, 14));
        lblTotalNetoPlanilla = new JLabel("Total neto: —");
        lblTotalNetoPlanilla.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblTotalNetoPlanilla.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblEstadoPlanilla = new JLabel("Estado: —");
        lblEstadoPlanilla.setFont(GalaxTheme.FUENTE_BODY);
        lblEstadoPlanilla.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        resumen.add(lblTotalNetoPlanilla);
        resumen.add(lblEstadoPlanilla);

        // Panel norte compuesto
        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(barra, BorderLayout.NORTH);
        norte.add(resumen, BorderLayout.CENTER);
        panel.add(norte, BorderLayout.NORTH);

        // Tabla de detalles
        String[] cols = {"Empleado", "Cargo", "Sueldo base", "Días asistidos",
                         "Descuentos", "Adicionales", "Neto"};
        modeloPlanilla = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloPlanilla);
        aplicarEstiloTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(200);
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        panel.add(scroll, BorderLayout.CENTER);

        return panel;
    }

    private void cargarPlanilla() {
        String periodo = (String) comboPeriodoPlanilla.getSelectedItem();
        if (periodo == null) return;

        planillaActual = RrhhController.obtenerPlanillaPorPeriodo(token, periodo);
        modeloPlanilla.setRowCount(0);

        if (planillaActual != null) {
            lblTotalNetoPlanilla.setText("Total neto: S/ " + planillaActual.getTotalNeto().toPlainString());
            lblEstadoPlanilla.setText("Estado: " + planillaActual.getEstado());
            if (btnMarcarPagada != null)
                btnMarcarPagada.setEnabled(Planilla.CALCULADA.equals(planillaActual.getEstado()) && esAdmin);

            List<Object[]> detalles = RrhhController.obtenerDetallePlanilla(token, planillaActual.getId());
            for (Object[] d : detalles) {
                modeloPlanilla.addRow(new Object[]{
                    d[0], d[1],
                    "S/ " + d[2], d[3],
                    "S/ " + d[4], "S/ " + d[5], "S/ " + d[6]
                });
            }
        } else {
            lblTotalNetoPlanilla.setText("Total neto: —");
            lblEstadoPlanilla.setText("Estado: Sin planilla");
            if (btnMarcarPagada != null) btnMarcarPagada.setEnabled(false);
        }
    }

    private void generarPlanillaAccion() {
        String periodo = (String) comboPeriodoPlanilla.getSelectedItem();
        if (periodo == null) return;
        int op = JOptionPane.showConfirmDialog(this,
            "¿Generar planilla para el período " + periodo + "?\n" +
            "Se calculará el neto proporcional a los días de asistencia registrados.",
            "Confirmar", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;

        ResultadoRRHH res = RrhhController.generarPlanilla(token, periodo);
        if (res.fueExitoso()) {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Éxito",
                JOptionPane.INFORMATION_MESSAGE);
            cargarPlanilla();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void marcarPagadaAccion() {
        if (planillaActual == null) return;
        int op = JOptionPane.showConfirmDialog(this,
            "¿Marcar la planilla " + planillaActual.getPeriodo() + " como PAGADA?\n" +
            "Esta acción no se puede revertir.",
            "Confirmar pago", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;

        ResultadoRRHH res = RrhhController.marcarPlanillaPagada(token, planillaActual.getId());
        if (res.fueExitoso()) {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Éxito",
                JOptionPane.INFORMATION_MESSAGE);
            cargarPlanilla();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // =========================================================================
    //   TAB 4 — EVALUACIÓN DE DESEMPEÑO (RF-RH-04)
    // =========================================================================

    private JPanel construirTabEvaluacion() {
        JPanel panel = new JPanel(new BorderLayout(0, 12));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // Barra superior
        JPanel barra = new JPanel(new BorderLayout());
        barra.setBackground(GalaxTheme.FONDO_PANEL);
        barra.setBorder(new EmptyBorder(10, 14, 10, 14));

        JLabel titulo = tituloBarra("Evaluación de desempeño");
        barra.add(titulo, BorderLayout.WEST);

        JPanel controles = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        controles.setOpaque(false);

        comboPeriodoEval = new JComboBox<>(RrhhController.periodosEvaluacion().toArray(new String[0]));
        comboPeriodoEval.setFont(GalaxTheme.FUENTE_BODY);
        comboPeriodoEval.addActionListener(e -> cargarEvaluaciones());
        controles.add(new JLabel("Período:"));
        controles.add(comboPeriodoEval);

        if (esAdmin) {
            JButton btnNueva = GalaxTheme.botonPrimario("+ Nueva evaluación");
            btnNueva.addActionListener(e -> abrirDialogoEvaluacion());
            controles.add(btnNueva);
        }
        if (esGerente) {
            btnAprobar = GalaxTheme.botonPrimario("Aprobar");
            btnAprobar.setEnabled(false);
            btnAprobar.addActionListener(e -> aprobarEvaluacionSeleccionada());
            btnDevolver = GalaxTheme.botonSecundario("Devolver");
            btnDevolver.setEnabled(false);
            btnDevolver.addActionListener(e -> devolverEvaluacionSeleccionada());
            controles.add(btnAprobar);
            controles.add(btnDevolver);
        }
        barra.add(controles, BorderLayout.EAST);
        panel.add(barra, BorderLayout.NORTH);

        // Tabla
        String[] cols = {"ID", "Empleado", "Cargo", "Período", "Puntaje (1-5)", "Estado", "Fecha registro"};
        modeloEvaluacion = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloEvaluacion);
        aplicarEstiloTabla(tabla);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(40);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(200);
        // Actualizar botones al seleccionar fila
        tabla.getSelectionModel().addListSelectionListener(ev -> {
            if (!ev.getValueIsAdjusting() && esGerente) {
                int fila = tabla.getSelectedRow();
                boolean pendiente = fila >= 0
                    && "PENDIENTE".equals(tabla.getValueAt(fila, 5));
                btnAprobar.setEnabled(pendiente);
                btnDevolver.setEnabled(pendiente);
            }
        });

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        panel.add(scroll, BorderLayout.CENTER);

        // Guardar referencia a la tabla para aprobar/devolver
        panel.putClientProperty("tablaEval", tabla);
        return panel;
    }

    private void cargarEvaluaciones() {
        String periodo = (String) comboPeriodoEval.getSelectedItem();
        if (periodo == null) return;
        List<Object[]> filas;
        // Gerente ve solo las pendientes si no hay filtro de período; Admin ve todo
        if (esGerente && !esAdmin)
            filas = RrhhController.listarEvaluacionesPendientes(token);
        else
            filas = RrhhController.listarEvaluaciones(token, periodo);

        modeloEvaluacion.setRowCount(0);
        for (Object[] f : filas) {
            modeloEvaluacion.addRow(new Object[]{
                f[0], f[1], f[2], f[3],
                f[4] != null ? ((BigDecimal) f[4]).setScale(2).toPlainString() : "—",
                f[5],
                f[6] != null ? f[6].toString() : "—"
            });
        }
    }

    private void abrirDialogoEvaluacion() {
        List<Empleado> empleados = RrhhController.listarEmpleadosActivos(token);
        if (empleados.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No hay empleados activos.", "Aviso",
                JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JDialog dlg = new JDialog(this, "Nueva evaluación de desempeño", true);
        dlg.setSize(560, 520);
        dlg.setLocationRelativeTo(this);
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

        List<String> periodosEval = RrhhController.periodosEvaluacion();
        JComboBox<String> cboPeriodo = new JComboBox<>(periodosEval.toArray(new String[0]));

        // Criterios con spinner 1-5
        JSpinner[] spinners = new JSpinner[RrhhController.CRITERIOS.length];
        for (int i = 0; i < spinners.length; i++)
            spinners[i] = new JSpinner(new SpinnerNumberModel(3, 1, 5, 1));

        gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.35;
        form.add(new JLabel("Empleado *"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(cboEmp, gbc);

        gbc.gridx = 0; gbc.gridy = 1; gbc.weightx = 0.35;
        form.add(new JLabel("Período *"), gbc);
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(cboPeriodo, gbc);

        JSeparator sep = new JSeparator();
        gbc.gridx = 0; gbc.gridy = 2; gbc.gridwidth = 2; gbc.insets = new Insets(8, 4, 4, 4);
        form.add(sep, gbc);
        gbc.gridwidth = 1; gbc.insets = new Insets(4, 4, 4, 4);

        String[] etiquetasCriterios = {
            "Puntualidad", "Atención al cliente", "Trabajo en equipo",
            "Productividad", "Iniciativa", "Presentación", "Exactitud de caja"
        };
        for (int i = 0; i < RrhhController.CRITERIOS.length; i++) {
            gbc.gridx = 0; gbc.gridy = 3 + i; gbc.weightx = 0.6;
            JLabel lbl = new JLabel(etiquetasCriterios[i]);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            form.add(lbl, gbc);
            gbc.gridx = 1; gbc.weightx = 0.4;
            form.add(spinners[i], gbc);
        }

        gbc.gridx = 0; gbc.gridy = 3 + spinners.length; gbc.weightx = 0.35;
        form.add(new JLabel("Comentarios"), gbc);
        JTextField txtComentarios = new JTextField();
        gbc.gridx = 1; gbc.weightx = 0.65;
        form.add(txtComentarios, gbc);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PANEL);
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar evaluación");
        btnGuardar.addActionListener(e -> {
            try {
                int idEmp = empleados.get(cboEmp.getSelectedIndex()).getId();
                String periodo = (String) cboPeriodo.getSelectedItem();
                int[] puntajes = new int[spinners.length];
                for (int i = 0; i < spinners.length; i++)
                    puntajes[i] = (Integer) spinners[i].getValue();
                String comentarios = txtComentarios.getText().trim();

                ResultadoRRHH res = RrhhController.registrarEvaluacion(
                    token, idEmp, periodo, puntajes,
                    comentarios.isEmpty() ? null : comentarios);
                if (res.fueExitoso()) {
                    dlg.dispose();
                    cargarEvaluaciones();
                } else {
                    JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error",
                        JOptionPane.ERROR_MESSAGE);
                }
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(dlg, "Error: " + ex.getMessage(), "Error",
                    JOptionPane.ERROR_MESSAGE);
            }
        });
        botones.add(btnCancelar);
        botones.add(btnGuardar);

        dlg.add(new JScrollPane(form), BorderLayout.CENTER);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    private int getIdEvaluacionSeleccionada() {
        // Busca la tabla desde el panel de evaluación
        for (Component c : panelCards.getComponents()) {
            if (c instanceof JPanel) {
                Object t = ((JPanel) c).getClientProperty("tablaEval");
                if (t instanceof JTable) {
                    JTable tabla = (JTable) t;
                    int fila = tabla.getSelectedRow();
                    if (fila < 0) return -1;
                    return (Integer) tabla.getValueAt(fila, 0);
                }
            }
        }
        return -1;
    }

    private void aprobarEvaluacionSeleccionada() {
        int idEval = getIdEvaluacionSeleccionada();
        if (idEval < 0) { JOptionPane.showMessageDialog(this, "Seleccione una evaluación.",
            "Aviso", JOptionPane.INFORMATION_MESSAGE); return; }
        int op = JOptionPane.showConfirmDialog(this,
            "¿Aprobar la evaluación #" + idEval + "?",
            "Confirmar", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = RrhhController.aprobarEvaluacion(token, idEval);
        if (res.fueExitoso()) cargarEvaluaciones();
        else JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    private void devolverEvaluacionSeleccionada() {
        int idEval = getIdEvaluacionSeleccionada();
        if (idEval < 0) { JOptionPane.showMessageDialog(this, "Seleccione una evaluación.",
            "Aviso", JOptionPane.INFORMATION_MESSAGE); return; }
        int op = JOptionPane.showConfirmDialog(this,
            "¿Devolver la evaluación #" + idEval + " para corrección?",
            "Confirmar", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = RrhhController.devolverEvaluacion(token, idEval);
        if (res.fueExitoso()) cargarEvaluaciones();
        else JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
    }

    // =========================================================================
    //   Carga inicial de todos los paneles
    // =========================================================================

    private void cargarTodo() {
        cargarEmpleados();
        if (comboPeriodoAsist != null)    cargarAsistencia();
        if (comboPeriodoPlanilla != null) cargarPlanilla();
        if (comboPeriodoEval != null)     cargarEvaluaciones();
    }

    // =========================================================================
    //   Utilidades de UI
    // =========================================================================

    private void aplicarEstiloTabla(JTable tabla) {
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(28);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_PANEL);
        tabla.getTableHeader().setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tabla.setGridColor(GalaxTheme.BORDE);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tabla.setSelectionBackground(new Color(248, 220, 220));
        tabla.setShowHorizontalLines(true);
        tabla.setShowVerticalLines(false);
    }

    private static JLabel tituloBarra(String texto) {
        JLabel lbl = new JLabel(texto);
        lbl.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return lbl;
    }

    /**
     * Crea una tarjeta KPI simple: título arriba, valor grande abajo.
     * Devuelve el JLabel del valor para poder actualizarlo.
     */
    private JLabel crearKpiLabel(String titulo, String valorInicial) {
        JPanel card = new JPanel(new BorderLayout(0, 4));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE),
            new EmptyBorder(10, 14, 10, 14)));

        JLabel lblTit = new JLabel(titulo);
        lblTit.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JLabel lblVal = new JLabel(valorInicial);
        lblVal.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblVal.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        card.add(lblTit, BorderLayout.NORTH);
        card.add(lblVal, BorderLayout.CENTER);
        return lblVal;
    }
}

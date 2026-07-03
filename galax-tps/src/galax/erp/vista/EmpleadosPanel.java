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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * EmpleadosPanel — pestaña "Empleados" del módulo RR. HH. (Must RF-RH-01), extraída
 * del antiguo JFrame RrhhView (tab 1) al patrón in-shell. Administrador: alta,
 * edición (doble clic) y baja lógica; Gerente: solo consulta.
 */
public class EmpleadosPanel extends JPanel {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel labelMensaje;
    private List<Empleado> lista;

    public EmpleadosPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.getUsuario(token).esAdministrador();

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(labelMensaje, BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Maestro de empleados");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        if (esAdmin) {
            JButton btnBaja = GalaxTheme.botonSecundario("Dar de baja");
            btnBaja.addActionListener(e -> darDeBajaSeleccionado());
            JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo empleado");
            btnNuevo.addActionListener(e -> abrirDialogo(null));
            der.add(btnBaja);
            der.add(btnNuevo);
        }

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        String[] cols = {"DNI", "Nombres y apellidos", "Cargo", "Contrato",
                         "Ing. laboral", "Remuneración", "Estado"};
        modelo = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {80, 220, 140, 100, 95, 100, 80};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        if (esAdmin) {
            tabla.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) editarSeleccionado();
                }
            });
        }

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga el maestro; lo invoca RrhhModuloView al seleccionar esta pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        lista = RrhhController.listarEmpleados(token);
        modelo.setRowCount(0);
        for (Empleado e : lista) {
            modelo.addRow(new Object[]{
                e.getDni(), e.getNombres() + " " + e.getApellidos(),
                e.getCargo(), e.getTipoContrato(),
                e.getFechaIngreso() != null ? e.getFechaIngreso().format(FMT_FECHA) : "—",
                Fmt.soles(e.getRemuneracionBase()),
                e.getEstado()
            });
        }
        labelMensaje.setText(lista.size() + " empleado(s)"
            + (esAdmin ? "  ·  doble clic para editar" : "  ·  solo consulta"));
    }

    private void editarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= lista.size()) { labelMensaje.setText("Seleccione un empleado primero."); return; }
        abrirDialogo(lista.get(fila));
    }

    private void darDeBajaSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= lista.size()) { labelMensaje.setText("Seleccione un empleado primero."); return; }
        Empleado emp = lista.get(fila);
        int op = JOptionPane.showConfirmDialog(this,
            "¿Dar de baja a " + emp.getNombres() + " " + emp.getApellidos() + "?",
            "Confirmar baja", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = RrhhController.darDeBajaEmpleado(token, emp.getId());
        if (res.fueExitoso()) cargar();
        labelMensaje.setText(res.getMensaje());
    }

    // ── Diálogo — Nuevo / Editar empleado ────────────────────────────────────

    private void abrirDialogo(Empleado existente) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, existente == null ? "Nuevo empleado" : "Editar empleado",
            Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(520, 440);
        dlg.setLocationRelativeTo(owner);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(20, 24, 10, 24));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);

        JTextField txtDni       = campo(existente != null ? existente.getDni() : "");
        JTextField txtNombres   = campo(existente != null ? existente.getNombres() : "");
        JTextField txtApellidos = campo(existente != null ? existente.getApellidos() : "");
        JTextField txtCargo     = campo(existente != null ? existente.getCargo() : "");
        String[] contratos = {"PLAZO_FIJO", "INDEFINIDO", "PRACTICAS", "PART_TIME"};
        JComboBox<String> cboContrato = new JComboBox<>(contratos);
        cboContrato.setFont(GalaxTheme.FUENTE_BODY);
        if (existente != null) cboContrato.setSelectedItem(existente.getTipoContrato());
        JTextField txtIngreso = campo(existente != null && existente.getFechaIngreso() != null
            ? existente.getFechaIngreso().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        JTextField txtRemuneracion = campo(existente != null
            ? existente.getRemuneracionBase().toPlainString() : "1025.00");

        Object[][] campos = {
            {"DNI *", txtDni}, {"Nombres *", txtNombres}, {"Apellidos *", txtApellidos},
            {"Cargo *", txtCargo}, {"Tipo contrato *", cboContrato},
            {"Fecha ingreso (YYYY-MM-DD) *", txtIngreso}, {"Remuneración base (S/) *", txtRemuneracion}
        };
        for (int i = 0; i < campos.length; i++) {
            gbc.gridx = 0; gbc.gridy = i; gbc.weightx = 0.3;
            JLabel lbl = new JLabel((String) campos[i][0]);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            lbl.setForeground(GalaxTheme.ACCION_SECUNDARIA);
            form.add(lbl, gbc);
            gbc.gridx = 1; gbc.weightx = 0.7;
            form.add((Component) campos[i][1], gbc);
        }

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> {
            try {
                String dni      = txtDni.getText().trim();
                String nombres  = txtNombres.getText().trim();
                String apells   = txtApellidos.getText().trim();
                String cargo    = txtCargo.getText().trim();
                String contrato = (String) cboContrato.getSelectedItem();
                LocalDate fi    = LocalDate.parse(txtIngreso.getText().trim());
                BigDecimal rem  = new BigDecimal(txtRemuneracion.getText().trim());

                ResultadoRRHH res;
                if (existente == null) {
                    res = RrhhController.crearEmpleado(token, dni, nombres, apells, cargo, contrato, fi, rem, null);
                } else {
                    existente.setDni(dni); existente.setNombres(nombres);
                    existente.setApellidos(apells); existente.setCargo(cargo);
                    existente.setTipoContrato(contrato); existente.setFechaIngreso(fi);
                    existente.setRemuneracionBase(rem);
                    res = RrhhController.actualizarEmpleado(token, existente);
                }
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
}

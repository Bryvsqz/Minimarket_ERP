package galax.erp.vista;

import galax.erp.controlador.ConsultaIdentidadController;
import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.Empleado;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * EmpleadosPanel — pestaña "Empleados" del módulo RR. HH. (Must RF-RH-01), espejo
 * de galax_empleados_lista.html: buscador por nombre/DNI + filtro por estado
 * (default Activos) + alta. Administrador: doble clic edita; doble clic sobre la
 * columna Estado alterna ACTIVO/INACTIVO (baja lógica y reactivación).
 * Gerente: solo consulta.
 */
public class EmpleadosPanel extends JPanel {

    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int COL_ESTADO = 6;

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel labelMensaje;
    private JTextField txtBuscar;
    private JComboBox<String> cboEstado;
    private List<Empleado> lista = List.of();        // maestro completo
    private List<Empleado> listaVisible = List.of(); // 1:1 con las filas de la tabla
    private JComboBox<CuentaItem> cboCuentaAcceso;    // selector de cuenta (solo admin editando)

    /** Ítem del combo de vinculación de cuenta (id nulo = "Sin cuenta"). */
    private static class CuentaItem {
        final Integer id; final String label;
        CuentaItem(Integer id, String label) { this.id = id; this.label = label; }
        @Override public String toString() { return label; }
    }

    public EmpleadosPanel(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.getUsuario(token).tieneCapacidadAdmin();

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

        txtBuscar = new JTextField();
        txtBuscar.setFont(GalaxTheme.FUENTE_BODY);
        txtBuscar.putClientProperty("JTextField.placeholderText", "Buscar por nombre o DNI");
        txtBuscar.putClientProperty("JTextField.leadingIcon", Iconos.gris("search", 13));
        txtBuscar.setPreferredSize(new Dimension(220, 30));
        txtBuscar.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { aplicarFiltro(); }
            @Override public void removeUpdate(DocumentEvent e)  { aplicarFiltro(); }
            @Override public void changedUpdate(DocumentEvent e) { aplicarFiltro(); }
        });
        der.add(txtBuscar);

        cboEstado = new JComboBox<>(new String[]{"Activos", "Inactivos", "Todos"});
        cboEstado.setFont(GalaxTheme.FUENTE_BODY);
        cboEstado.addActionListener(e -> aplicarFiltro());
        der.add(cboEstado);

        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("Nuevo empleado");
            btnNuevo.setIcon(Iconos.blanco("plus", 13));
            btnNuevo.setIconTextGap(6);
            btnNuevo.addActionListener(e -> abrirDialogo(null));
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
                    if (e.getClickCount() != 2) return;
                    int fila = tabla.rowAtPoint(e.getPoint());
                    if (fila < 0 || fila >= listaVisible.size()) return;
                    int col = tabla.convertColumnIndexToModel(tabla.columnAtPoint(e.getPoint()));
                    if (col == COL_ESTADO) alternarEstado(listaVisible.get(fila));
                    else                   abrirDialogo(listaVisible.get(fila));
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
        aplicarFiltro();
    }

    /** Reconstruye las filas con el filtro de estado + búsqueda por nombre/DNI. */
    private void aplicarFiltro() {
        String q = txtBuscar.getText().trim().toLowerCase();
        String f = (String) cboEstado.getSelectedItem();
        List<Empleado> visibles = new ArrayList<>();
        for (Empleado e : lista) {
            boolean estadoOk = "Todos".equals(f)
                || ("Activos".equals(f)   && Empleado.ESTADO_ACTIVO.equals(e.getEstado()))
                || ("Inactivos".equals(f) && Empleado.ESTADO_INACTIVO.equals(e.getEstado()));
            if (!estadoOk) continue;
            String nombre = (e.getNombres() + " " + e.getApellidos()).toLowerCase();
            if (!q.isEmpty() && !nombre.contains(q) && !e.getDni().contains(q)) continue;
            visibles.add(e);
        }
        listaVisible = visibles;

        modelo.setRowCount(0);
        for (Empleado e : listaVisible) {
            modelo.addRow(new Object[]{
                e.getDni(), e.getNombres() + " " + e.getApellidos(),
                e.getCargo(), e.getTipoContrato(),
                e.getFechaIngreso() != null ? e.getFechaIngreso().format(FMT_FECHA) : "—",
                Fmt.soles(e.getRemuneracionBase()),
                e.getEstado()
            });
        }
        labelMensaje.setText(listaVisible.size() + " empleado(s)"
            + (esAdmin ? "  ·  doble clic para editar; sobre Estado, para activar/desactivar"
                       : "  ·  solo consulta"));
    }

    private void alternarEstado(Empleado emp) {
        boolean activo = Empleado.ESTADO_ACTIVO.equals(emp.getEstado());
        String nuevo = activo ? Empleado.ESTADO_INACTIVO : Empleado.ESTADO_ACTIVO;
        int op = JOptionPane.showConfirmDialog(this,
            "¿" + (activo ? "Dar de baja a" : "Reactivar a") + " "
                + emp.getNombres() + " " + emp.getApellidos() + "?",
            "Cambiar estado", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = RrhhController.cambiarEstadoEmpleado(token, emp.getId(), nuevo);
        if (res.fueExitoso()) cargar();
        labelMensaje.setText(res.getMensaje());
    }

    // ── Diálogo — Nuevo / Editar empleado (galax_empleado_dialogo_edicion.html) ──

    private void abrirDialogo(Empleado existente) {
        Window owner = SwingUtilities.getWindowAncestor(this);
        JDialog dlg = new JDialog(owner, existente == null ? "Nuevo empleado" : "Editar empleado",
            Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(540, 620);
        dlg.setLocationRelativeTo(owner);
        dlg.setLayout(new BorderLayout());
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JTextField txtDni       = campo(existente != null ? existente.getDni() : "");
        JTextField txtNombres   = campo(existente != null ? existente.getNombres() : "");
        JTextField txtApellidos = campo(existente != null ? existente.getApellidos() : "");

        JComboBox<String> cboCargo = new JComboBox<>(
            new String[]{"Cajero", "Administrador", "Gerente", "Almacenero", "Reponedor"});
        cboCargo.setEditable(true);
        cboCargo.setFont(GalaxTheme.FUENTE_BODY);
        if (existente != null) cboCargo.setSelectedItem(existente.getCargo());
        else                   cboCargo.setSelectedItem("Cajero");

        String[] contratos = {"PLAZO_FIJO", "INDEFINIDO", "PRACTICAS", "PART_TIME"};
        JComboBox<String> cboContrato = new JComboBox<>(contratos);
        cboContrato.setFont(GalaxTheme.FUENTE_BODY);
        if (existente != null) cboContrato.setSelectedItem(existente.getTipoContrato());

        JTextField txtIngreso = campo(existente != null && existente.getFechaIngreso() != null
            ? existente.getFechaIngreso().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            : LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        JTextField txtRemuneracion = campo(existente != null
            ? existente.getRemuneracionBase().toPlainString() : "1025.00");

        // Estado como segmented Activo/Inactivo (solo tiene sentido al editar;
        // un empleado nuevo siempre inicia ACTIVO, regla del POJO).
        JToggleButton tgActivo   = new JToggleButton("Activo");
        JToggleButton tgInactivo = new JToggleButton("Inactivo");
        ButtonGroup grpEstado = new ButtonGroup();
        grpEstado.add(tgActivo);
        grpEstado.add(tgInactivo);
        boolean esActivo = existente == null || Empleado.ESTADO_ACTIVO.equals(existente.getEstado());
        tgActivo.setSelected(esActivo);
        tgInactivo.setSelected(!esActivo);
        for (JToggleButton t : new JToggleButton[]{tgActivo, tgInactivo}) {
            t.setFocusPainted(false);
            t.setFont(GalaxTheme.FUENTE_CAPTION);
            t.setBorder(new EmptyBorder(6, 0, 6, 0));
            t.setCursor(new Cursor(Cursor.HAND_CURSOR));
            t.setEnabled(existente != null);
            t.addActionListener(e -> {
                estiloToggle(tgActivo, tgActivo.isSelected());
                estiloToggle(tgInactivo, tgInactivo.isSelected());
            });
        }
        estiloToggle(tgActivo, esActivo);
        estiloToggle(tgInactivo, !esActivo);
        JPanel segEstado = new JPanel(new GridLayout(1, 2, 0, 0));
        segEstado.setOpaque(false);
        segEstado.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        segEstado.add(tgActivo);
        segEstado.add(tgInactivo);

        // ── Cuerpo con secciones (espejo del mockup) ──
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(18, 24, 10, 24));

        cuerpo.add(seccion("Datos personales"));
        cuerpo.add(filaDoble(campoConLabel("DNI *", dniConBuscar(dlg, txtDni, txtNombres, txtApellidos)),
                             campoConLabel("Estado", segEstado)));
        cuerpo.add(filaDoble(campoConLabel("Nombres *", txtNombres),
                             campoConLabel("Apellidos *", txtApellidos)));

        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));
        cuerpo.add(seccion("Datos laborales"));
        cuerpo.add(filaDoble(campoConLabel("Cargo *", cboCargo),
                             campoConLabel("Tipo de contrato *", cboContrato)));
        cuerpo.add(filaDoble(campoConLabel("Fecha de ingreso (YYYY-MM-DD) *", txtIngreso),
                             campoConLabel("Remuneración base (S/) *", txtRemuneracion)));

        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));
        cuerpo.add(seccion("Cuenta de acceso"));
        cuerpo.add(panelCuentaAcceso(existente));
        cuerpo.add(Box.createVerticalGlue());

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dlg.dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> {
            try {
                String dni      = txtDni.getText().trim();
                String nombres  = txtNombres.getText().trim();
                String apells   = txtApellidos.getText().trim();
                String cargo    = String.valueOf(cboCargo.getEditor().getItem()).trim();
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
                    existente.setEstado(tgActivo.isSelected()
                        ? Empleado.ESTADO_ACTIVO : Empleado.ESTADO_INACTIVO);
                    if (cboCuentaAcceso != null) {   // vinculación de cuenta (RF-RH-01 c2)
                        CuentaItem sel = (CuentaItem) cboCuentaAcceso.getSelectedItem();
                        existente.setIdUsuario(sel == null ? null : sel.id);
                    }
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

        dlg.add(cuerpo, BorderLayout.CENTER);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }

    /** Sección "Cuenta de acceso". El Administrador edita el vínculo 1:0..1 con un
     *  usuario (RF-RH-01 c2) al editar un empleado; en el alta se muestra solo la nota
     *  (aún no existe el id del empleado para asignar la FK). */
    private JComponent panelCuentaAcceso(Empleado existente) {
        cboCuentaAcceso = null;   // por defecto no hay selector (alta o no-admin)
        if (esAdmin && existente != null) {
            JPanel sel = new JPanel(new BorderLayout(0, 4));
            sel.setBackground(new Color(0xF8, 0xF9, 0xFA));
            sel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(0xE9, 0xEC, 0xEF), 1, true),
                new EmptyBorder(10, 12, 10, 12)));
            sel.setAlignmentX(Component.LEFT_ALIGNMENT);
            sel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
            JLabel l = new JLabel("Vincular a la cuenta de usuario (dato laboral y de acceso quedan separados):");
            l.setFont(GalaxTheme.FUENTE_CAPTION);
            l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            cboCuentaAcceso = new JComboBox<>();
            cboCuentaAcceso.setFont(GalaxTheme.FUENTE_BODY);
            cboCuentaAcceso.addItem(new CuentaItem(null, "(Sin cuenta)"));
            Integer actual = existente.getIdUsuario();
            for (Usuario u : RrhhController.listarUsuariosVinculables(token, actual))
                cboCuentaAcceso.addItem(new CuentaItem(u.getId(), u.getUsuario() + " · " + u.getRol()));
            if (actual != null)
                for (int i = 0; i < cboCuentaAcceso.getItemCount(); i++)
                    if (actual.equals(cboCuentaAcceso.getItemAt(i).id)) { cboCuentaAcceso.setSelectedIndex(i); break; }
            sel.add(l, BorderLayout.NORTH);
            sel.add(cboCuentaAcceso, BorderLayout.CENTER);
            return sel;
        }
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0xF8, 0xF9, 0xFA));
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(0xE9, 0xEC, 0xEF), 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));

        Usuario u = (existente != null && existente.getIdUsuario() != null)
            ? RrhhController.obtenerUsuarioDeEmpleado(token, existente.getIdUsuario())
            : null;

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel principal = new JLabel(u != null ? u.getUsuario() : "Sin cuenta vinculada");
        principal.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        principal.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel detalle = new JLabel(u != null ? "Cuenta vinculada"
            : (existente == null ? "Se podrá vincular desde Gestión de usuarios una vez creado."
                                 : "La vinculación se gestiona desde Gestión de usuarios."));
        detalle.setFont(GalaxTheme.FUENTE_CAPTION);
        detalle.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        izq.add(principal);
        izq.add(detalle);
        p.add(izq, BorderLayout.WEST);

        if (u != null) {
            JLabel chip = GalaxTheme.chip("Rol: " + u.getRol());
            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 4));
            der.setOpaque(false);
            der.add(chip);
            p.add(der, BorderLayout.EAST);
        }
        return p;
    }

    private void estiloToggle(JToggleButton b, boolean sel) {
        b.setBackground(sel ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.FONDO_PANEL);
        b.setForeground(sel ? GalaxTheme.TEXTO_INVERSO : GalaxTheme.ACCION_SECUNDARIA);
        b.setOpaque(true);
        b.setContentAreaFilled(true);
    }

    private JComponent seccion(String titulo) {
        JLabel l = GalaxTheme.seccionLabel(titulo);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 0, 6, 0));
        return l;
    }

    private JPanel campoConLabel(String etiqueta, JComponent campo) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lbl);
        p.add(Box.createRigidArea(new Dimension(0, 4)));
        p.add(campo);
        return p;
    }

    /** Campo DNI + botón "Buscar" que autocompleta nombres/apellidos desde RENIEC (opcional). */
    private JComponent dniConBuscar(JDialog dlg, JTextField txtDni, JTextField txtNombres, JTextField txtApellidos) {
        JButton btn = GalaxTheme.botonSecundario("Buscar");
        btn.setIcon(Iconos.gris("search", 14));
        btn.setIconTextGap(5);
        btn.setToolTipText("Traer nombres y apellidos desde RENIEC");
        btn.addActionListener(e -> {
            String dni = txtDni.getText().trim();
            if (!dni.matches("\\d{8}")) {
                JOptionPane.showMessageDialog(dlg, "Ingresa un DNI de 8 dígitos.", "DNI",
                    JOptionPane.WARNING_MESSAGE);
                return;
            }
            btn.setEnabled(false);
            new SwingWorker<ConsultaIdentidadController.Resultado, Void>() {
                @Override protected ConsultaIdentidadController.Resultado doInBackground() {
                    return ConsultaIdentidadController.consultarDni(token, dni);
                }
                @Override protected void done() {
                    btn.setEnabled(true);
                    try {
                        ConsultaIdentidadController.Resultado r = get();
                        if (r.ok) {
                            if (!r.nombres.isBlank())   txtNombres.setText(r.nombres);
                            if (!r.apellidos.isBlank()) txtApellidos.setText(r.apellidos);
                            if (r.nombres.isBlank() && !r.nombreCompleto.isBlank())
                                txtNombres.setText(r.nombreCompleto);
                        } else {
                            JOptionPane.showMessageDialog(dlg, r.mensaje, "RENIEC", JOptionPane.INFORMATION_MESSAGE);
                        }
                    } catch (Exception ex) {
                        JOptionPane.showMessageDialog(dlg, "No se pudo consultar RENIEC.", "RENIEC",
                            JOptionPane.WARNING_MESSAGE);
                    }
                }
            }.execute();
        });
        JPanel wrap = new JPanel(new BorderLayout(6, 0));
        wrap.setOpaque(false);
        wrap.add(txtDni, BorderLayout.CENTER);
        wrap.add(btn, BorderLayout.EAST);
        return wrap;
    }

    private JComponent filaDoble(JComponent a, JComponent b) {
        JPanel fila = new JPanel(new GridLayout(1, 2, 10, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        fila.setBorder(new EmptyBorder(0, 0, 8, 0));
        fila.add(a);
        fila.add(b);
        return fila;
    }

    private JTextField campo(String texto) {
        JTextField tf = new JTextField(texto);
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }
}

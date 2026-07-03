package galax.erp.vista;

import galax.erp.controlador.UsuarioController;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * UsuariosPanel — pestaña "Usuarios" del módulo RR. HH. (solo Administrador),
 * extraída del antiguo JFrame UsuariosView al patrón in-shell. Gestión de
 * cuentas de acceso contra la BD: tres roles, borrado lógico (Activar/Desactivar),
 * edición de nombre/rol con confirmación por contraseña.
 */
public class UsuariosPanel extends JPanel {

    private final String token;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel labelMensaje;

    public UsuariosPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargar();
    }

    /** Atajos: Ctrl+N nuevo, F2 activar/desactivar, F3 restablecer, F5 refrescar. */
    private void registrarAtajos() {
        InputMap im = getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        ActionMap am = getActionMap();
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_N,
            java.awt.event.InputEvent.CTRL_DOWN_MASK), "nuevo");
        am.put("nuevo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirNuevo(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "est");
        am.put("est", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cambiarEstado(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F3, 0), "pass");
        am.put("pass", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { restablecerPassword(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F5, 0), "ref");
        am.put("ref", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargar(); }
        });
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Usuarios del sistema");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo usuario");
        btnNuevo.addActionListener(e -> abrirNuevo());
        JButton btnEstado = GalaxTheme.botonSecundario("Activar / Desactivar");
        btnEstado.addActionListener(e -> cambiarEstado());
        JButton btnPassword = GalaxTheme.botonSecundario("Restablecer contraseña");
        btnPassword.addActionListener(e -> restablecerPassword());
        der.add(btnNuevo);
        der.add(btnEstado);
        der.add(btnPassword);

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"ID", "Usuario", "Rol", "Estado", "Fecha creación", "Creado por (ID)"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);

        // Doble clic en "Usuario" (1) o "Rol" (2) → editar con contraseña de confirmación.
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() != 2) return;
                int fila = tabla.rowAtPoint(e.getPoint());
                int col  = tabla.columnAtPoint(e.getPoint());
                if (fila < 0) return;
                tabla.setRowSelectionInterval(fila, fila);
                int id = (int) modelo.getValueAt(fila, 0);
                if (col == 1) editarNombreDialog(id);
                else if (col == 2) editarRolDialog(id);
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    /** Recarga el listado; lo invoca RrhhModuloView al seleccionar esta pestaña. */
    public void refrescar() { cargar(); }

    private void cargar() {
        modelo.setRowCount(0);
        List<Usuario> usuarios = UsuarioController.listar(token);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (Usuario u : usuarios) {
            modelo.addRow(new Object[]{
                u.getId(), u.getUsuario(), u.getRol(), u.getEstado(),
                u.getFechaCreacion() != null ? u.getFechaCreacion().format(fmt) : "-",
                u.getIdAdminCreador() == null ? "SEED" : String.valueOf(u.getIdAdminCreador())
            });
        }
        labelMensaje.setText(usuarios.size() + " usuario(s)  ·  doble clic en Usuario/Rol para editar");
    }

    // ── Acciones ─────────────────────────────────────────────────────────────

    private void abrirNuevo() {
        JTextField fUsuario = new JTextField();
        JPasswordField fPassword = new JPasswordField();
        JComboBox<String> cmbRol = new JComboBox<>(new String[]{
            Usuario.ROL_CAJERO, Usuario.ROL_ADMINISTRADOR, Usuario.ROL_GERENTE
        });
        GalaxTheme.estilizarCampo(fUsuario);
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {"Nombre de usuario:", fUsuario, "Contraseña:", fPassword, "Rol:", cmbRol};
        int op = JOptionPane.showConfirmDialog(this, msg, "Nuevo usuario",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r = UsuarioController.crear(token,
            fUsuario.getText().trim(), new String(fPassword.getPassword()), (String) cmbRol.getSelectedItem());
        procesar(r, "No se pudo crear el usuario");
    }

    private void cambiarEstado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { labelMensaje.setText("Seleccione un usuario antes de cambiar su estado."); return; }
        int id = (int) modelo.getValueAt(fila, 0);
        String estado = (String) modelo.getValueAt(fila, 3);
        String nuevoEstado = Usuario.ESTADO_ACTIVO.equals(estado) ? Usuario.ESTADO_INACTIVO : Usuario.ESTADO_ACTIVO;

        int conf = JOptionPane.showConfirmDialog(this, "¿Confirma cambiar el estado a " + nuevoEstado + "?",
            "Cambio de estado", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;
        procesar(UsuarioController.cambiarEstado(token, id, nuevoEstado), "No se pudo cambiar el estado");
    }

    private void restablecerPassword() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { labelMensaje.setText("Seleccione un usuario antes de restablecer su contraseña."); return; }
        int id = (int) modelo.getValueAt(fila, 0);
        String usuario = (String) modelo.getValueAt(fila, 1);

        Usuario sesion = GestorSesion.getUsuario(token);
        if (sesion != null && sesion.getId() == id) {
            JOptionPane.showMessageDialog(this, "No puede restablecer su propia contraseña desde este módulo.",
                "Operación bloqueada", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JPasswordField fPass = new JPasswordField();
        GalaxTheme.estilizarCampo(fPass);
        Object[] msg = {"Nueva contraseña para " + usuario + ":", fPass};
        int op = JOptionPane.showConfirmDialog(this, msg, "Restablecer contraseña",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r =
            UsuarioController.restablecerPassword(token, id, new String(fPass.getPassword()));
        if (r.fueExitoso()) {
            labelMensaje.setText(r.getMensaje());
            JOptionPane.showMessageDialog(this, "Contraseña restablecida para " + usuario + ".\nComuníquesela al usuario.",
                "Cambio realizado", JOptionPane.INFORMATION_MESSAGE);
        } else {
            labelMensaje.setText(r.getMensaje());
            JOptionPane.showMessageDialog(this, r.getMensaje(), "No se pudo cambiar la contraseña",
                JOptionPane.WARNING_MESSAGE);
        }
    }

    private void editarNombreDialog(int id) {
        int fila = tabla.getSelectedRow();
        String nombreActual = fila >= 0 ? (String) modelo.getValueAt(fila, 1) : "";

        JTextField fNuevoNombre = new JTextField(nombreActual);
        JPasswordField fPassword = new JPasswordField();
        GalaxTheme.estilizarCampo(fNuevoNombre);
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {
            "Nuevo nombre de usuario (3-20 alfanuméricos):", fNuevoNombre,
            "Contraseña del usuario para confirmar:", fPassword
        };
        int op = JOptionPane.showConfirmDialog(this, msg, "Editar nombre de usuario",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        procesar(UsuarioController.editarNombre(token, id, fNuevoNombre.getText().trim(),
            new String(fPassword.getPassword())), "No se pudo editar");
    }

    private void editarRolDialog(int id) {
        int fila = tabla.getSelectedRow();
        String rolActual = fila >= 0 ? (String) modelo.getValueAt(fila, 2) : Usuario.ROL_CAJERO;

        List<String> roles = new java.util.ArrayList<>(
            java.util.Arrays.asList(Usuario.ROL_CAJERO, Usuario.ROL_ADMINISTRADOR, Usuario.ROL_GERENTE));
        roles.remove(rolActual);
        roles.add(0, rolActual);

        JComboBox<String> cmbRol = new JComboBox<>(roles.toArray(new String[0]));
        JPasswordField fPassword = new JPasswordField();
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {
            "Seleccione el nuevo rol:", cmbRol,
            "Contraseña del usuario para confirmar:", fPassword
        };
        int op = JOptionPane.showConfirmDialog(this, msg, "Editar rol de usuario",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        procesar(UsuarioController.editarRol(token, id, (String) cmbRol.getSelectedItem(),
            new String(fPassword.getPassword())), "No se pudo editar");
    }

    private void procesar(UsuarioController.ResultadoUsuario r, String tituloError) {
        if (r.fueExitoso()) {
            cargar();
            labelMensaje.setText(r.getMensaje());
        } else {
            labelMensaje.setText(r.getMensaje());
            JOptionPane.showMessageDialog(this, r.getMensaje(), tituloError, JOptionPane.WARNING_MESSAGE);
        }
    }
}

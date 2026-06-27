package galax.erp.vista;

import galax.erp.controlador.UsuarioController;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * UsuariosView (ERP) — gestión de cuentas de acceso contra la base de datos.
 *
 * Porta la pantalla del TPS reconectada al {@link UsuarioController} del ERP.
 * Diferencias con el TPS:
 *   - Tres roles seleccionables: CAJERO, ADMINISTRADOR y GERENTE.
 *   - El "borrado" es lógico (Activar/Desactivar): no hay eliminación física, acorde
 *     con la convención del esquema del ERP. Por eso no existe el botón "Eliminar".
 *
 * Doble clic en la columna Usuario/Rol abre la edición con confirmación por contraseña.
 */
public class UsuariosView extends JFrame {

    private final String token;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel labelMensaje;

    public UsuariosView(String token) {
        this.token = token;

        setTitle("Galax ERP - Gestión de Usuarios");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(980, 640);
        setMinimumSize(new Dimension(900, 560));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
        cargarUsuarios();
    }

    /** Atajos: Ctrl+N nuevo, F2 activar/desactivar, F3 restablecer, F5 refrescar, Esc cerrar. */
    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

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
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarUsuarios(); }
        });
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Usuarios del sistema", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));

        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo usuario  ·  Ctrl+N");
        btnNuevo.addActionListener(e -> abrirNuevo());
        JButton btnEstado = GalaxTheme.botonSecundario("Activar / Desactivar  ·  F2");
        btnEstado.addActionListener(e -> cambiarEstado());
        JButton btnPassword = GalaxTheme.botonSecundario("Restablecer contraseña  ·  F3");
        btnPassword.addActionListener(e -> restablecerPassword());
        JButton btnRefrescar = GalaxTheme.botonGhost("Refrescar  ·  F5");
        btnRefrescar.addActionListener(e -> cargarUsuarios());

        barra.add(btnNuevo);
        barra.add(btnEstado);
        barra.add(btnPassword);
        barra.add(btnRefrescar);

        modelo = new DefaultTableModel(
            new Object[]{"ID", "Usuario", "Rol", "Estado", "Fecha creación", "Creado por (ID)"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        tabla = new JTable(modelo);
        estilizarTabla();

        // Doble clic en "Usuario" (1) o "Rol" (2) → editar con contraseña.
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

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel cardTabla = new JPanel(new BorderLayout());
        cardTabla.setBackground(GalaxTheme.FONDO_PANEL);
        cardTabla.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        cardTabla.add(scroll, BorderLayout.CENTER);

        cuerpo.add(barra, BorderLayout.NORTH);
        cuerpo.add(cardTabla, BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirBarraInferior() {
        labelMensaje = GalaxTheme.crearStatusBar(
            "Seleccione un usuario y presione la acción que quiera realizar. "
            + "Doble clic en Usuario/Rol para editar.");
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(labelMensaje, BorderLayout.CENTER);
        return wrap;
    }

    private void estilizarTabla() {
        tabla.setRowHeight(30);
        tabla.setShowGrid(false);
        tabla.setFillsViewportHeight(true);
        tabla.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);
        JTableHeader h = tabla.getTableHeader();
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, 34));
        // JTable captura F2 internamente (editar celda); lo redirigimos a la acción.
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(
            KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "est");
        tabla.getActionMap().put("est", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cambiarEstado(); }
        });
    }

    private void cargarUsuarios() {
        modelo.setRowCount(0);
        List<Usuario> usuarios = UsuarioController.listar(token);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (Usuario u : usuarios) {
            modelo.addRow(new Object[]{
                u.getId(),
                u.getUsuario(),
                u.getRol(),
                u.getEstado(),
                u.getFechaCreacion() != null ? u.getFechaCreacion().format(fmt) : "-",
                u.getIdAdminCreador() == null ? "SEED" : String.valueOf(u.getIdAdminCreador())
            });
        }
        mensaje(usuarios.size() + " usuarios registrados.", GalaxTheme.TEXTO_SECUNDARIO);
    }

    // --------------------------------------------------------------------
    //   Acciones
    // --------------------------------------------------------------------

    private void abrirNuevo() {
        JTextField fUsuario = new JTextField();
        JPasswordField fPassword = new JPasswordField();
        JComboBox<String> cmbRol = new JComboBox<>(new String[]{
            Usuario.ROL_CAJERO, Usuario.ROL_ADMINISTRADOR, Usuario.ROL_GERENTE
        });
        GalaxTheme.estilizarCampo(fUsuario);
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {
            "Nombre de usuario:", fUsuario,
            "Contraseña:", fPassword,
            "Rol:", cmbRol
        };
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Nuevo usuario", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r = UsuarioController.crear(token,
            fUsuario.getText().trim(),
            new String(fPassword.getPassword()),
            (String) cmbRol.getSelectedItem());
        procesar(r, "No se pudo crear el usuario");
    }

    private void cambiarEstado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mensaje("Seleccione un usuario antes de cambiar su estado.", GalaxTheme.ACCION_CRITICA); return; }
        int id = (int) modelo.getValueAt(fila, 0);
        String estado = (String) modelo.getValueAt(fila, 3);
        String nuevoEstado = Usuario.ESTADO_ACTIVO.equals(estado)
            ? Usuario.ESTADO_INACTIVO : Usuario.ESTADO_ACTIVO;

        int conf = JOptionPane.showConfirmDialog(this,
            "¿Confirma cambiar el estado a " + nuevoEstado + "?",
            "Cambio de estado", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;

        procesar(UsuarioController.cambiarEstado(token, id, nuevoEstado), "No se pudo cambiar el estado");
    }

    private void restablecerPassword() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mensaje("Seleccione un usuario antes de restablecer su contraseña.", GalaxTheme.ACCION_CRITICA); return; }
        int id = (int) modelo.getValueAt(fila, 0);
        String usuario = (String) modelo.getValueAt(fila, 1);

        Usuario sesion = GestorSesion.getUsuario(token);
        if (sesion != null && sesion.getId() == id) {
            JOptionPane.showMessageDialog(this,
                "No puede restablecer su propia contraseña desde este módulo.",
                "Operación bloqueada", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JPasswordField fPass = new JPasswordField();
        GalaxTheme.estilizarCampo(fPass);
        Object[] msg = { "Nueva contraseña para " + usuario + ":", fPass };
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Restablecer contraseña (F3)", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r =
            UsuarioController.restablecerPassword(token, id, new String(fPass.getPassword()));
        if (r.fueExitoso()) {
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
            JOptionPane.showMessageDialog(this,
                "Contraseña restablecida para " + usuario + ".\nComuníquesela al usuario.",
                "Cambio realizado", JOptionPane.INFORMATION_MESSAGE);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo cambiar la contraseña", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** Doble clic en columna Usuario: editar nombre con contraseña de confirmación. */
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
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Editar nombre de usuario", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        procesar(UsuarioController.editarNombre(token, id,
            fNuevoNombre.getText().trim(), new String(fPassword.getPassword())),
            "No se pudo editar");
    }

    /** Doble clic en columna Rol: cambiar rol (3 roles) con contraseña de confirmación. */
    private void editarRolDialog(int id) {
        int fila = tabla.getSelectedRow();
        String rolActual = fila >= 0 ? (String) modelo.getValueAt(fila, 2) : Usuario.ROL_CAJERO;

        // El rol actual primero; luego los otros dos, para que el cambio sea explícito.
        java.util.List<String> roles = new java.util.ArrayList<>(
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
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Editar rol de usuario", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        procesar(UsuarioController.editarRol(token, id,
            (String) cmbRol.getSelectedItem(), new String(fPassword.getPassword())),
            "No se pudo editar");
    }

    /** Procesa el resultado: refresca y muestra mensaje; en error muestra diálogo. */
    private void procesar(UsuarioController.ResultadoUsuario r, String tituloError) {
        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(), tituloError, JOptionPane.WARNING_MESSAGE);
        }
    }

    private void mensaje(String t, Color c) {
        String hex = String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
        labelMensaje.setText("<html><span style='color:" + hex + "; font-size:14px;'>●</span> "
            + (t == null ? "" : t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"))
            + "</html>");
        labelMensaje.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
    }
}

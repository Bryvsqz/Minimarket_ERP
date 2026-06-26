package galax.view.admin;

import galax.controller.UsuarioController;
import galax.model.entities.Usuario;
import galax.util.GalaxTheme;
import galax.util.TokenManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * UsuariosView - Pantalla del administrador para gestión de usuarios
 * del sistema (cajeros y administradores) - HU-GALAX-15.
 *
 * Funcionalidades:
 *   - Listar todos los usuarios
 *   - Crear nuevo usuario (botón "+ Nuevo (Ctrl+N)")
 *   - Activar / desactivar usuarios (botón "Cambiar estado")
 *   - Restablecer contraseña (botón "Restablecer contraseña (F3)")
 *
 * Las cuentas en estado INACTIVO aparecen en gris para diferenciarlas.
 */
public class UsuariosView extends JFrame {

    private final String token;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel labelMensaje;

    public UsuariosView(String token) {
        this.token = token;

        setTitle("TPS Galax - Gestión de Usuarios");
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

    /**
     * Atajos: Ctrl+N nuevo usuario, F2 cambiar estado, F3 restablecer contraseña,
     *         F5 refrescar, Esc cerrar.
     */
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
        im.put(KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0), "elim");
        am.put("elim", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { eliminarUsuario(); }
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

        // Barra de botones
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo usuario  ·  Ctrl+N");
        btnNuevo.addActionListener(e -> abrirNuevo());

        JButton btnEstado = GalaxTheme.botonSecundario("Activar / Desactivar  ·  F2");
        btnEstado.addActionListener(e -> cambiarEstado());

        JButton btnPassword = GalaxTheme.botonSecundario("Restablecer contraseña  ·  F3");
        btnPassword.addActionListener(e -> restablecerPassword());

        // HU-15 ampliación: botón eliminar usuario. Usa el estilo crítico
        // (rojo oscuro) para señalar que es una acción destructiva.
        JButton btnEliminar = GalaxTheme.botonCritico("Eliminar  ·  Supr");
        btnEliminar.addActionListener(e -> eliminarUsuario());

        JButton btnRefrescar = GalaxTheme.botonGhost("Refrescar  ·  F5");
        btnRefrescar.addActionListener(e -> cargarUsuarios());

        barra.add(btnNuevo);
        barra.add(btnEstado);
        barra.add(btnPassword);
        barra.add(btnEliminar);
        barra.add(btnRefrescar);

        // Tabla
        modelo = new DefaultTableModel(
            new Object[]{"ID", "Usuario", "Rol", "Estado", "Fecha creación", "Creado por (ID)"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        tabla = new JTable(modelo);
        estilizarTabla();

        // Doble clic en columna "Usuario" (1) o "Rol" (2) → editar con contraseña
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() != 2) return;
                int fila = tabla.rowAtPoint(e.getPoint());
                int col  = tabla.columnAtPoint(e.getPoint());
                if (fila < 0) return;
                tabla.setRowSelectionInterval(fila, fila);
                int id = (int) modelo.getValueAt(fila, 0);
                if (col == 1) editarNombreUsuarioDialog(id);
                else if (col == 2) editarRolUsuarioDialog(id);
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
            "Seleccione un usuario y presione la acción que quiera realizar.");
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
        // F2 override: JTable intercepts F2 internally (start editing) before
        // WHEN_IN_FOCUSED_WINDOW fires, so we bind it directly on the table.
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(
            KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_F2, 0), "est");
        tabla.getActionMap().put("est", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cambiarEstado(); }
        });
    }

    /**
     * Recarga la tabla con todos los usuarios del sistema.
     */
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
                u.getAdminCreadorId() == 0 ? "SEED" : String.valueOf(u.getAdminCreadorId())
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
            Usuario.ROL_CAJERO, Usuario.ROL_ADMINISTRADOR
        });
        GalaxTheme.estilizarCampo(fUsuario);
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {
            "Nombre de usuario:", fUsuario,
            "Contraseña:", fPassword,
            "Rol:",                                       cmbRol
        };
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Nuevo usuario", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r = UsuarioController.crear(token,
            fUsuario.getText().trim(),
            new String(fPassword.getPassword()),
            (String) cmbRol.getSelectedItem());

        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo crear el usuario", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void cambiarEstado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un usuario antes de cambiar su estado.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int id = (int) modelo.getValueAt(fila, 0);
        String estado = (String) modelo.getValueAt(fila, 3);
        String nuevoEstado = Usuario.ESTADO_ACTIVO.equals(estado)
            ? Usuario.ESTADO_INACTIVO : Usuario.ESTADO_ACTIVO;

        int conf = JOptionPane.showConfirmDialog(this,
            "¿Confirma cambiar el estado a " + nuevoEstado + "?",
            "Cambio de estado", JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;

        UsuarioController.ResultadoUsuario r =
            UsuarioController.cambiarEstado(token, id, nuevoEstado);
        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo cambiar el estado", JOptionPane.WARNING_MESSAGE);
        }
    }

    private void restablecerPassword() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un usuario antes de restablecer su contraseña.",
                    GalaxTheme.ACCION_CRITICA);
            return;
        }
        int id = (int) modelo.getValueAt(fila, 0);
        String usuario = (String) modelo.getValueAt(fila, 1);

        // Protección: no permitir auto-cambio aquí (debe usarse 'Mi perfil')
        if (TokenManager.getUsuario(token).getId() == id) {
            JOptionPane.showMessageDialog(this,
                "No puede restablecer su propia contraseña desde este módulo.",
                "Operación bloqueada", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JPasswordField fPass = new JPasswordField();
        GalaxTheme.estilizarCampo(fPass);
        Object[] msg = {
            "Nueva contraseña para " + usuario + ":", fPass
        };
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

    /**
     * Elimina permanentemente un usuario (HU-15 ampliación).
     * Pide confirmación con un diálogo claro de "esto no se puede deshacer".
     */
    private void eliminarUsuario() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) {
            mensaje("Seleccione un usuario antes de eliminarlo.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int id = (int) modelo.getValueAt(fila, 0);
        String usuario = (String) modelo.getValueAt(fila, 1);

        int conf = JOptionPane.showConfirmDialog(this,
            "Eliminará permanentemente al usuario '" + usuario + "'.\n"
            + "Esta acción NO se puede deshacer.\n\n¿Está seguro?",
            "Confirmar eliminación", JOptionPane.YES_NO_OPTION,
            JOptionPane.WARNING_MESSAGE);
        if (conf != JOptionPane.YES_OPTION) return;

        UsuarioController.ResultadoUsuario r = UsuarioController.eliminar(token, id);
        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo eliminar", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** Doble clic en columna Usuario: editar nombre con contraseña de confirmación. */
    private void editarNombreUsuarioDialog(int id) {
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

        UsuarioController.ResultadoUsuario r = UsuarioController.editarNombreUsuario(
            token, id,
            fNuevoNombre.getText().trim(),
            new String(fPassword.getPassword()));

        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo editar", JOptionPane.WARNING_MESSAGE);
        }
    }

    /** Doble clic en columna Rol: cambiar rol con contraseña de confirmación. */
    private void editarRolUsuarioDialog(int id) {
        int fila = tabla.getSelectedRow();
        String rolActual = fila >= 0 ? (String) modelo.getValueAt(fila, 2) : Usuario.ROL_CAJERO;

        String otroRol = Usuario.ROL_ADMINISTRADOR.equals(rolActual)
            ? Usuario.ROL_CAJERO : Usuario.ROL_ADMINISTRADOR;

        JComboBox<String> cmbRol = new JComboBox<>(new String[]{
            rolActual, otroRol
        });
        JPasswordField fPassword = new JPasswordField();
        GalaxTheme.estilizarCampo(fPassword);

        Object[] msg = {
            "Seleccione el nuevo rol:", cmbRol,
            "Contraseña del usuario para confirmar:", fPassword
        };
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Editar rol de usuario", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        UsuarioController.ResultadoUsuario r = UsuarioController.editarRolUsuario(
            token, id,
            (String) cmbRol.getSelectedItem(),
            new String(fPassword.getPassword()));

        if (r.fueExitoso()) {
            cargarUsuarios();
            mensaje(r.getMensaje(), GalaxTheme.EXITO);
        } else {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo editar", JOptionPane.WARNING_MESSAGE);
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

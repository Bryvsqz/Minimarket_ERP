package galax.erp.vista;

import galax.erp.controlador.AuthController;
import galax.erp.dominio.Usuario;
import galax.util.GalaxTheme;
import galax.view.cajero.POSView;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * LoginView (ERP) — pantalla de inicio de sesión del sistema unificado.
 *
 * Es la evolución de la LoginView del TPS: el diseño se conserva (card centrada,
 * marca GALAX, anillo de foco burgundy) pero ahora autentica contra la BD vía el
 * {@link AuthController} del ERP y rutea según los 3 roles:
 *   - ADMINISTRADOR / GERENTE → abren la {@link MainShell} (shell unificada RBAC).
 *   - CAJERO                  → PUENTE al POSView del TPS (sobre archivos) hasta que
 *                               M1 reconecte el módulo de Ventas. Ver {@link #abrirPosCajeroPuente}.
 */
public class LoginView extends JFrame {

    private final JTextField campoUsuario;
    private final JPasswordField campoPassword;
    private final JLabel labelMensaje;
    private final JButton botonIngresar;

    public LoginView() {
        setTitle("Galax ERP - Inicio de sesión");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(480, 600);
        setLocationRelativeTo(null);
        setResizable(false);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        add(acento, BorderLayout.NORTH);

        JPanel centrador = new JPanel(new GridBagLayout());
        centrador.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        centrador.setBorder(new EmptyBorder(20, 30, 30, 30));
        centrador.add(construirCard());
        add(centrador, BorderLayout.CENTER);

        JLabel pie = new JLabel(
            "<html><center><span style='color:rgb(150,158,167); font-size:11px;'>"
            + "Sesión contra base de datos · admin / admin1234 · cajero01 / cajero01"
            + "</span></center></html>");
        pie.setHorizontalAlignment(SwingConstants.CENTER);
        pie.setBorder(new EmptyBorder(0, 20, 20, 20));
        add(pie, BorderLayout.SOUTH);

        campoUsuario  = (JTextField) getClientByName("campoUsuario");
        campoPassword = (JPasswordField) getClientByName("campoPassword");
        labelMensaje  = (JLabel) getClientByName("labelMensaje");
        botonIngresar = (JButton) getClientByName("botonIngresar");

        getRootPane().setDefaultButton(botonIngresar);

        InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getRootPane().getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "limpiar");
        am.put("limpiar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                campoUsuario.setText("");
                campoPassword.setText("");
                labelMensaje.setText(" ");
                campoUsuario.requestFocusInWindow();
            }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_Q, java.awt.event.InputEvent.CTRL_DOWN_MASK), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { System.exit(0); }
        });

        SwingUtilities.invokeLater(campoUsuario::requestFocusInWindow);
    }

    private JPanel construirCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(36, 44, 32, 44)
        ));
        card.setMaximumSize(new Dimension(400, Integer.MAX_VALUE));
        card.setPreferredSize(new Dimension(400, 460));

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setOpaque(false);
        header.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel logo = new JLabel("GALAX");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 42));
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);
        logo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subtitulo = new JLabel("ERP · Minimarket Galax");
        subtitulo.setFont(GalaxTheme.FUENTE_BODY);
        subtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        subtitulo.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel sistema = new JLabel("Sistema empresarial unificado");
        sistema.setFont(GalaxTheme.FUENTE_CAPTION);
        sistema.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        sistema.setAlignmentX(Component.CENTER_ALIGNMENT);
        sistema.setBorder(new EmptyBorder(2, 0, 0, 0));

        header.add(logo);
        header.add(Box.createRigidArea(new Dimension(0, 6)));
        header.add(subtitulo);
        header.add(sistema);

        JPanel form = new JPanel();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setOpaque(false);
        form.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel lblUsuario = new JLabel("Usuario");
        lblUsuario.setFont(GalaxTheme.FUENTE_CAPTION);
        lblUsuario.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblUsuario.setAlignmentX(Component.LEFT_ALIGNMENT);

        JTextField usuario = new JTextField();
        GalaxTheme.estilizarCampo(usuario);
        usuario.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        usuario.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        usuario.setAlignmentX(Component.LEFT_ALIGNMENT);
        usuario.putClientProperty("JTextField.placeholderText", "Nombre de usuario");
        putClientByName("campoUsuario", usuario);

        JLabel lblPassword = new JLabel("Contraseña");
        lblPassword.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPassword.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblPassword.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPasswordField password = new JPasswordField();
        GalaxTheme.estilizarCampo(password);
        password.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        password.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        password.setAlignmentX(Component.LEFT_ALIGNMENT);
        password.putClientProperty("JTextField.placeholderText", "••••••••");
        putClientByName("campoPassword", password);

        JButton ingresar = GalaxTheme.botonPrimario("Ingresar");
        ingresar.setAlignmentX(Component.LEFT_ALIGNMENT);
        ingresar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
        ingresar.setFont(new Font("Segoe UI", Font.BOLD, 14));
        ingresar.addActionListener(e -> intentarLogin());
        putClientByName("botonIngresar", ingresar);

        JLabel mensaje = new JLabel(" ");
        mensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        mensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        mensaje.setAlignmentX(Component.LEFT_ALIGNMENT);
        mensaje.setBorder(new EmptyBorder(4, 0, 0, 0));
        putClientByName("labelMensaje", mensaje);

        form.add(lblUsuario);
        form.add(Box.createRigidArea(new Dimension(0, 6)));
        form.add(usuario);
        form.add(Box.createRigidArea(new Dimension(0, 16)));
        form.add(lblPassword);
        form.add(Box.createRigidArea(new Dimension(0, 6)));
        form.add(password);
        form.add(Box.createRigidArea(new Dimension(0, 22)));
        form.add(ingresar);
        form.add(Box.createRigidArea(new Dimension(0, 10)));
        form.add(mensaje);

        card.add(header);
        card.add(Box.createRigidArea(new Dimension(0, 32)));
        card.add(form);
        return card;
    }

    // Mini "registry" para que construirCard() cree los componentes y el
    // constructor pueda guardarlos como final (mismo patrón que el TPS).
    private final java.util.Map<String, Object> registry = new java.util.HashMap<>();
    private void putClientByName(String k, Object v) { registry.put(k, v); }
    private Object getClientByName(String k) { return registry.get(k); }

    private void intentarLogin() {
        botonIngresar.setEnabled(false);
        labelMensaje.setText(" ");

        String usuario = campoUsuario.getText();
        String password = new String(campoPassword.getPassword());

        AuthController.ResultadoLogin r = AuthController.iniciarSesion(usuario, password);

        switch (r.getEstado()) {
            case EXITO:
                Usuario u = r.getUsuario();
                mostrarMensaje(r.getMensaje(), GalaxTheme.EXITO);
                Timer t = new Timer(400, ev -> abrirVistaSegunRol(u, r.getToken()));
                t.setRepeats(false);
                t.start();
                break;
            case CREDENCIALES_INVALIDAS:
            case USUARIO_INACTIVO:
            case ERROR_SISTEMA:
            default:
                mostrarMensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
                campoPassword.setText("");
                campoPassword.requestFocusInWindow();
                botonIngresar.setEnabled(true);
                break;
        }
    }

    private void mostrarMensaje(String texto, Color color) {
        String hex = String.format("#%02x%02x%02x",
            color.getRed(), color.getGreen(), color.getBlue());
        labelMensaje.setText("<html><span style='color:" + hex + "; font-size:14px;'>●</span> "
            + (texto == null ? "" : texto.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"))
            + "</html>");
    }

    /**
     * Rutea al usuario según su rol. Admin y Gerente comparten la shell unificada
     * (el contenido y los permisos difieren dentro de ella). El cajero, cuyo módulo
     * (POS) aún vive sobre archivos, se abre por puente hasta M1.
     */
    private void abrirVistaSegunRol(Usuario u, String token) {
        try {
            if (u.esCajero()) {
                abrirPosCajeroPuente(u);
            } else {
                // ADMINISTRADOR o GERENTE
                new MainShell(token, u).setVisible(true);
            }
            dispose();
        } catch (Throwable t) {
            t.printStackTrace();
            JOptionPane.showMessageDialog(this,
                "No se pudo abrir la ventana principal:\n\n"
                + t.getClass().getSimpleName() + ": " + t.getMessage()
                + "\n\nReporte este error al administrador del sistema.",
                "Error al iniciar la sesión", JOptionPane.ERROR_MESSAGE);
            botonIngresar.setEnabled(true);
        }
    }

    /**
     * PUENTE del cajero (transición Camino A): el POSView del TPS sigue operando
     * sobre archivos y depende de su propio TokenManager (tipado al Usuario del TPS).
     * Construimos un usuario del TPS a partir del registro autenticado en la BD,
     * generamos un token del TPS y abrimos el POSView sin modificarlo. Cuando M1
     * reconecte Ventas, este puente desaparece.
     */
    private void abrirPosCajeroPuente(Usuario u) {
        galax.model.entities.Usuario uTps = new galax.model.entities.Usuario(
            u.getId(),
            u.getUsuario(),
            u.getPasswordHash(),
            galax.model.entities.Usuario.ROL_CAJERO,
            u.getEstado(),
            u.getFechaCreacion(),
            u.getIdAdminCreador() == null ? 0 : u.getIdAdminCreador()
        );
        String tokenTps = galax.util.TokenManager.generarToken(uTps);
        new POSView(tokenTps).setVisible(true);
    }
}

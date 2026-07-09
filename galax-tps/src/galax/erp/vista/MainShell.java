package galax.erp.vista;

import galax.erp.controlador.AuthController;
import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;
import galax.util.Iconos;
import org.kordamp.ikonli.swing.FontIcon;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * MainShell — shell unificada del ERP con navegación RBAC (espejo de
 * galax_navegacion_unificada_rbac.html).
 *
 * Un solo marco para ADMINISTRADOR y GERENTE: el mismo menú lateral (Dashboard +
 * 5 módulos) y el mismo área central con CardLayout. Lo que difiere por rol es el
 * CONTENIDO del dashboard general (operativo vs. torre de control) y los permisos
 * dentro de cada módulo (p. ej. "Gestión de usuarios" solo para el administrador).
 *
 * En M0 los dashboards de módulo son placeholders navegables; sus pantallas
 * operativas reales se construyen en M1-M5.
 */
public class MainShell extends JFrame {

    private final String token;
    private final Usuario usuario;

    private final JPanel contenido = new JPanel(new CardLayout());
    private final List<NavButton> navButtons = new ArrayList<>();

    // Instancias de los módulos: permiten la navegación programática módulo+pestaña
    // (dashboard general y saltos entre módulos, p. ej. Reposición → Órdenes de compra).
    private VentasModuloView ventasView;
    private InventarioModuloView inventarioView;
    private ComprasModuloView comprasView;
    private FinanzasModuloView finanzasView;
    private RrhhModuloView rrhhView;
    private DashboardGeneralPanel dashboardView;

    public MainShell(String token, Usuario usuario) {
        this.token = token;
        this.usuario = usuario;

        setTitle("Galax ERP - " + capitalizar(usuario.getRol()));
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1200, 740);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirHeader(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.add(construirSidebar(), BorderLayout.WEST);

        contenido.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        registrarPaneles();
        cuerpo.add(contenido, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        JLabel status = GalaxTheme.crearStatusBar(
            "Sesión de " + usuario.getUsuario() + " (" + usuario.getRol() + ") · "
            + "la sesión expira tras 10 min sin actividad");
        add(status, BorderLayout.SOUTH);

        seleccionar("dashboard");
    }

    // ==================================================================
    //   Header
    // ==================================================================

    private JPanel construirHeader() {
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(GalaxTheme.FONDO_PANEL);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);
        JLabel logo = new JLabel("GALAX ERP");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 22));
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel sub = new JLabel("Sistema empresarial unificado");
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(logo);
        left.add(sub);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setOpaque(false);
        JLabel lblUsuario = new JLabel(usuario.getUsuario() + "  ·  " + usuario.getRol());
        lblUsuario.setFont(GalaxTheme.FUENTE_BODY);
        lblUsuario.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel lblHora = new JLabel(new SimpleDateFormat("dd/MM/yyyy  HH:mm").format(new Date()));
        lblHora.setFont(GalaxTheme.FUENTE_BODY);
        lblHora.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JButton btnSalir = GalaxTheme.botonGhost("Cerrar sesión");
        btnSalir.addActionListener(e -> cerrarSesion());
        right.add(lblUsuario);
        right.add(lblHora);
        right.add(Box.createHorizontalStrut(8));
        right.add(btnSalir);

        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        contenedor.add(acento, BorderLayout.NORTH);
        contenedor.add(header, BorderLayout.CENTER);
        return contenedor;
    }

    // ==================================================================
    //   Sidebar (navegación RBAC)
    // ==================================================================

    private JPanel construirSidebar() {
        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(GalaxTheme.FONDO_PANEL);
        menu.setPreferredSize(new Dimension(232, 0));
        menu.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, GalaxTheme.BORDE),
            new EmptyBorder(20, 14, 20, 14)));

        JLabel titulo = new JLabel("NAVEGACIÓN");
        titulo.setFont(GalaxTheme.FUENTE_CAPTION);
        titulo.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        menu.add(titulo);
        menu.add(Box.createRigidArea(new Dimension(0, 10)));

        agregarNav(menu, "Dashboard",     "dashboard",   "layout");
        agregarNav(menu, "Ventas / CRM",  "ventas",      "cart");
        agregarNav(menu, "Inventario",    "inventario",  "box");
        agregarNav(menu, "Compras",       "compras",     "truck");
        agregarNav(menu, "Finanzas",      "finanzas",    "dollar");
        agregarNav(menu, "RR. HH.",       "rrhh",        "users");

        return menu;
    }

    private void agregarNav(JPanel menu, String texto, String clave, String icono) {
        NavButton b = new NavButton(texto, clave, Iconos.fontIcon(icono, 16, GalaxTheme.TEXTO_PRINCIPAL));
        b.addActionListener(e -> seleccionar(clave));
        navButtons.add(b);
        menu.add(b);
        menu.add(Box.createRigidArea(new Dimension(0, 4)));
    }

    private void seleccionar(String clave) {
        // El dashboard general se reconstruye al entrar: así refleja en tiempo real los
        // cambios hechos en los módulos (estado de un empleado, ventas del día, etc.).
        if ("dashboard".equals(clave)) reconstruirDashboard();
        ((CardLayout) contenido.getLayout()).show(contenido, clave);
        for (NavButton b : navButtons) {
            b.setActivo(b.getClave().equals(clave));
        }
    }

    /** Rehace el panel del dashboard general con datos frescos de la BD. */
    private void reconstruirDashboard() {
        if (dashboardView != null) contenido.remove(dashboardView);
        dashboardView = new DashboardGeneralPanel(token, usuario, this::navegar);
        contenido.add(dashboardView, "dashboard");
        contenido.revalidate();
        contenido.repaint();
    }

    /** Navega a un módulo dejando activa una pestaña concreta. */
    private void navegar(String clave, int pestana) {
        seleccionar(clave);
        if ("ventas".equals(clave)     && ventasView     != null) ventasView.irAPestana(pestana);
        if ("inventario".equals(clave) && inventarioView != null) inventarioView.irAPestana(pestana);
        if ("compras".equals(clave)    && comprasView    != null) comprasView.irAPestana(pestana);
        if ("finanzas".equals(clave)   && finanzasView   != null) finanzasView.irAPestana(pestana);
        if ("rrhh".equals(clave)       && rrhhView       != null) rrhhView.irAPestana(pestana);
    }

    // ==================================================================
    //   Paneles (CardLayout)
    // ==================================================================

    private void registrarPaneles() {
        reconstruirDashboard();   // crea y registra el card "dashboard"

        // Ventas / CRM: vista de módulo con pestañas dentro de la shell (M1).
        ventasView = new VentasModuloView(token, usuario, () -> seleccionar("dashboard"));
        contenido.add(ventasView, "ventas");

        // Inventario / Almacén: vista de módulo con pestañas dentro de la shell (M2).
        // El botón "Generar OC" de Reposición aterriza directo en "Órdenes de compra".
        inventarioView = new InventarioModuloView(token, usuario,
            () -> seleccionar("dashboard"), () -> navegar("compras", 2));
        contenido.add(inventarioView, "inventario");

        // Compras / Aprovisionamiento: vista de módulo con pestañas dentro de la shell (M3).
        // La bandeja de aprobación del Gerente vive dentro de "Órdenes de compra".
        comprasView = new ComprasModuloView(token, usuario, () -> seleccionar("dashboard"));
        contenido.add(comprasView, "compras");

        // Finanzas / Contabilidad: vista de módulo con pestañas dentro de la shell (M4).
        // Incluye los reportes derivados (Libros y Fiscal) como pestañas propias.
        finanzasView = new FinanzasModuloView(token, usuario, () -> seleccionar("dashboard"));
        contenido.add(finanzasView, "finanzas");

        // Recursos Humanos: vista de módulo con pestañas dentro de la shell (M5).
        // Incluye Usuarios (solo Administrador) como pestaña propia.
        rrhhView = new RrhhModuloView(token, usuario, () -> seleccionar("dashboard"));
        contenido.add(rrhhView, "rrhh");
    }

    // ==================================================================
    //   Sesión
    // ==================================================================

    private void cerrarSesion() {
        int op = JOptionPane.showConfirmDialog(this,
            "¿Está seguro de cerrar sesión?", "Cerrar sesión", JOptionPane.YES_NO_OPTION);
        if (op == JOptionPane.YES_OPTION) {
            AuthController.cerrarSesion(token);
            new LoginView().setVisible(true);
            dispose();
        }
    }

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    // ==================================================================
    //   Botón de navegación con estado activo (barra burgundy a la izquierda)
    // ==================================================================

    private static class NavButton extends JButton {
        private final String clave;
        private final FontIcon icono;
        private boolean activo;

        NavButton(String texto, String clave, FontIcon icono) {
            super(texto);
            this.clave = clave;
            this.icono = icono;
            setHorizontalAlignment(SwingConstants.LEFT);
            setAlignmentX(Component.LEFT_ALIGNMENT);
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            setPreferredSize(new Dimension(204, 42));
            setFocusPainted(false);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder());
            setCursor(new Cursor(Cursor.HAND_CURSOR));
        }

        String getClave() { return clave; }

        void setActivo(boolean activo) { this.activo = activo; repaint(); }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            boolean hover = getModel().isRollover();
            Color fondo = GalaxTheme.FONDO_PANEL;
            if (activo)      fondo = new Color(248, 230, 230);
            else if (hover)  fondo = new Color(252, 240, 240);
            g2.setColor(fondo);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);

            if (activo) {
                g2.setColor(GalaxTheme.ACCION_PRIMARIA);
                g2.fillRoundRect(0, 6, 3, getHeight() - 12, 3, 3);
            }

            Color colorTexto = activo || hover ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL;
            int textoX = 16;
            if (icono != null) {
                icono.setIconColor(colorTexto);
                int iconY = (getHeight() - icono.getIconHeight()) / 2;
                icono.paintIcon(this, g2, 16, iconY);
                textoX = 16 + icono.getIconWidth() + 10;
            }

            g2.setFont(GalaxTheme.FUENTE_BODY_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(colorTexto);
            g2.drawString(getText(), textoX, ty);
            g2.dispose();
        }

        @Override protected void paintBorder(Graphics g) { /* sin borde */ }
        @Override public boolean isContentAreaFilled() { return false; }
    }
}

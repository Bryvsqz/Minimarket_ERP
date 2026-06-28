package galax.erp.vista;

import galax.erp.controlador.AuthController;
import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;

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

        agregarNav(menu, "Dashboard",     "dashboard");
        agregarNav(menu, "Ventas / CRM",  "ventas");
        agregarNav(menu, "Inventario",    "inventario");
        agregarNav(menu, "Compras",       "compras");
        agregarNav(menu, "Finanzas",      "finanzas");
        agregarNav(menu, "RR. HH.",       "rrhh");

        return menu;
    }

    private void agregarNav(JPanel menu, String texto, String clave) {
        NavButton b = new NavButton(texto, clave);
        b.addActionListener(e -> seleccionar(clave));
        navButtons.add(b);
        menu.add(b);
        menu.add(Box.createRigidArea(new Dimension(0, 4)));
    }

    private void seleccionar(String clave) {
        ((CardLayout) contenido.getLayout()).show(contenido, clave);
        for (NavButton b : navButtons) {
            b.setActivo(b.getClave().equals(clave));
        }
    }

    // ==================================================================
    //   Paneles (CardLayout)
    // ==================================================================

    private void registrarPaneles() {
        contenido.add(new DashboardGeneralPanel(usuario), "dashboard");

        contenido.add(new DashboardModuloPanel("Ventas / CRM",
            "Cobro, clientes, promociones y metas",
            Componentes.filaKpis(
                Componentes.kpiCard("Ventas del período", "—", "Total cobrado", Tono.NEUTRO),
                Componentes.kpiCard("Ticket promedio", "—", "Por comprobante", Tono.NEUTRO),
                Componentes.kpiCard("N° de ventas", "—", "Comprobantes", Tono.NEUTRO),
                Componentes.kpiCard("Clientes nuevos", "—", "Altas del período", Tono.EXITO)),
            "Ventas del período",
            new String[]{"Clientes", "Devoluciones", "Cierre de caja"}, accionesVentas()), "ventas");

        contenido.add(new DashboardModuloPanel("Inventario / Almacén",
            "Catálogo, lotes (FEFO), valorización y bajas",
            Componentes.filaKpis(
                Componentes.kpiCard("Valor del inventario", "—", "Costo valorizado", Tono.NEUTRO),
                Componentes.kpiCard("Productos activos", "—", "En catálogo", Tono.NEUTRO),
                Componentes.kpiCard("Bajo stock", "—", "Bajo el mínimo", Tono.ADVERTENCIA),
                Componentes.kpiCard("Por vencer ≤ 30d", "—", "Lotes próximos", Tono.ADVERTENCIA)),
            "Entradas vs. Salidas",
            new String[]{"Catálogo", "Lotes y vencimientos", "Bajas"}, accionesInventario()), "inventario");

        contenido.add(new DashboardModuloPanel("Compras / Aprovisionamiento",
            "Proveedores, órdenes de compra, recepción y cuentas por pagar",
            Componentes.filaKpis(
                Componentes.kpiCard("Compras del mes", "—", "Total comprado", Tono.NEUTRO),
                Componentes.kpiCard("OC por aprobar", "—", "Sobre el umbral", Tono.ADVERTENCIA),
                Componentes.kpiCard("Proveedores activos", "—", "En el maestro", Tono.NEUTRO),
                Componentes.kpiCard("Cuentas por pagar", "—", "Saldo pendiente", Tono.NEUTRO)),
            "Compras del período",
            new String[]{"Proveedores", "Órdenes de compra", "Recepción"}, accionesCompras()), "compras");

        contenido.add(new DashboardModuloPanel("Finanzas / Contabilidad",
            "Estado de resultados, gastos, flujo de caja y presupuesto",
            Componentes.filaKpis(
                Componentes.kpiCard("Ingresos del mes", "—", "Ventas netas", Tono.NEUTRO),
                Componentes.kpiCard("Margen bruto", "—", "Ingresos - costo", Tono.EXITO),
                Componentes.kpiCard("Gastos operativos", "—", "Del período", Tono.ADVERTENCIA),
                Componentes.kpiCard("Resultado del mes", "—", "Utilidad / pérdida", Tono.NEUTRO)),
            "Ingresos vs. Egresos",
            new String[]{"Estado de resultados", "Gastos", "Presupuesto"}, accionesFinanzas()), "finanzas");

        contenido.add(new DashboardModuloPanel("Recursos Humanos",
            "Empleados, asistencia, planilla y evaluación de desempeño",
            Componentes.filaKpis(
                Componentes.kpiCard("Empleados activos", "—", "En planilla", Tono.NEUTRO),
                Componentes.kpiCard("Costo de planilla", "—", "Del mes", Tono.NEUTRO),
                Componentes.kpiCard("Asistencia", "—", "% del mes", Tono.EXITO),
                Componentes.kpiCard("Evaluaciones pend.", "—", "Por revisar", Tono.ADVERTENCIA)),
            "Costo de planilla",
            new String[]{"Empleados", "Asistencia", "Planilla"}, accionesRRHH()), "rrhh");
    }

    /** Acciones rápidas del módulo Ventas (M1 operativo). */
    private JComponent accionesVentas() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        wrap.setOpaque(false);

        JButton btnClientes = GalaxTheme.botonSecundario("Clientes CRM");
        btnClientes.addActionListener(e -> new ClientesView(token).setVisible(true));
        wrap.add(btnClientes);

        if (usuario.esAdministrador() || usuario.esGerente()) {
            JButton btnDev = GalaxTheme.botonSecundario("Devoluciones");
            btnDev.addActionListener(e -> new DevolucionesView(token).setVisible(true));
            wrap.add(btnDev);

            JButton btnCierre = GalaxTheme.botonPrimario("Cierre de caja");
            btnCierre.addActionListener(e -> new CierreCajaView(token).setVisible(true));
            wrap.add(btnCierre);
        }
        return wrap;
    }

    /** Acciones rápidas del módulo Inventario (M2 operativo). */
    private JComponent accionesInventario() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        wrap.setOpaque(false);

        JButton btnCatalogo = GalaxTheme.botonSecundario("Catálogo");
        btnCatalogo.addActionListener(e -> new InventarioCatalogoView(token).setVisible(true));
        wrap.add(btnCatalogo);

        JButton btnLotes = GalaxTheme.botonSecundario("Lotes FEFO");
        btnLotes.addActionListener(e -> new LotesFEFOView(token).setVisible(true));
        wrap.add(btnLotes);

        if (usuario.esAdministrador() || usuario.esGerente()) {
            JButton btnIngreso = GalaxTheme.botonSecundario("Ingreso");
            btnIngreso.addActionListener(e -> new IngresoMercaderiaView(token).setVisible(true));
            wrap.add(btnIngreso);

            JButton btnBajas = GalaxTheme.botonPrimario("Bajas");
            btnBajas.addActionListener(e -> new BajasInventarioView(token).setVisible(true));
            wrap.add(btnBajas);
        }
        return wrap;
    }

    /** Acciones rápidas del módulo Compras (M3 operativo). */
    private JComponent accionesCompras() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        wrap.setOpaque(false);

        if (usuario.esAdministrador()) {
            JButton btnProv = GalaxTheme.botonSecundario("Proveedores");
            btnProv.addActionListener(e -> new ProveedoresView(token).setVisible(true));
            wrap.add(btnProv);
        }

        if (usuario.esAdministrador() || usuario.esGerente()) {
            JButton btnOC = GalaxTheme.botonSecundario("Órdenes de compra");
            btnOC.addActionListener(e -> new OrdenesCompraView(token).setVisible(true));
            wrap.add(btnOC);

            JButton btnCxP = GalaxTheme.botonSecundario("Cuentas por pagar");
            btnCxP.addActionListener(e -> new CuentasPorPagarView(token).setVisible(true));
            wrap.add(btnCxP);
        }

        if (usuario.esGerente()) {
            JButton btnAprob = GalaxTheme.botonPrimario("Aprobar órdenes");
            btnAprob.addActionListener(e -> new AprobacionOrdenesView(token).setVisible(true));
            wrap.add(btnAprob);
        }

        return wrap;
    }

    /** Acciones rápidas del módulo Finanzas (M4 operativo). */
    private JComponent accionesFinanzas() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        wrap.setOpaque(false);

        JButton btnFinanzas = GalaxTheme.botonPrimario("Abrir Finanzas");
        btnFinanzas.addActionListener(e -> new FinanzasView(token).setVisible(true));
        wrap.add(btnFinanzas);
        return wrap;
    }

    /** Acciones rápidas del módulo RR. HH. (M5 operativo). */
    private JComponent accionesRRHH() {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        wrap.setOpaque(false);

        if (usuario.esAdministrador()) {
            JButton btnUsuarios = GalaxTheme.botonGhost("Usuarios");
            btnUsuarios.addActionListener(e -> new UsuariosView(token).setVisible(true));
            wrap.add(btnUsuarios);

            JButton btnEmpleados = GalaxTheme.botonSecundario("Empleados");
            btnEmpleados.addActionListener(e -> new RrhhView(token, "empleados").setVisible(true));
            wrap.add(btnEmpleados);

            JButton btnPlanilla = GalaxTheme.botonPrimario("Planilla");
            btnPlanilla.addActionListener(e -> new RrhhView(token, "planilla").setVisible(true));
            wrap.add(btnPlanilla);
        }

        if (usuario.esGerente()) {
            JButton btnEval = GalaxTheme.botonPrimario("Aprobar evaluaciones");
            btnEval.addActionListener(e -> new RrhhView(token, "evaluacion").setVisible(true));
            wrap.add(btnEval);
        }

        return wrap;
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
        private boolean activo;

        NavButton(String texto, String clave) {
            super(texto);
            this.clave = clave;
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

            g2.setFont(GalaxTheme.FUENTE_BODY_BOLD);
            FontMetrics fm = g2.getFontMetrics();
            int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
            g2.setColor(activo || hover ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
            g2.drawString(getText(), 16, ty);
            g2.dispose();
        }

        @Override protected void paintBorder(Graphics g) { /* sin borde */ }
        @Override public boolean isContentAreaFilled() { return false; }
    }
}

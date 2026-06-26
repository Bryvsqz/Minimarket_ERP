package galax.view.admin;

import galax.controller.AuthController;
import galax.controller.CajaController;
import galax.controller.InventarioController;
import galax.model.dao.DevolucionDAO;
import galax.model.entities.Devolucion;
import galax.model.entities.Producto;
import galax.model.entities.Turno;
import galax.util.BackupManager;
import galax.util.GalaxTheme;
import galax.util.TokenManager;
import galax.view.cajero.LoginView;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;

/**
 * AdminView - Panel principal del administrador del minimarket Galax.
 *
 * Estado actual: stub inicial. Se construye con un menú lateral de
 * módulos cuyos botones se irán habilitando en cada fase del plan:
 *
 *   FASE 5: Inventario (HU-10, HU-11, HU-12)
 *   FASE 6: Precios y Usuarios (HU-13, HU-15)
 *   FASE 7: Reportes y Cierre de Caja (HU-14, HU-16, HU-17)
 *   FASE 8: Devoluciones y Reimpresión (HU-19, HU-20)
 *
 * Por ahora cada botón muestra "Módulo en construcción" para mantener
 * la trazabilidad del progreso visible al docente y al equipo.
 */
public class AdminView extends JFrame {

    private final String token;
    private JPanel contenidoCentral;

    public AdminView(String token) {
        this.token = token;

        setTitle("TPS Galax - Panel de Administración");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1180, 720);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        // Encabezado
        add(construirEncabezado(), BorderLayout.NORTH);

        // Menú lateral + área central de módulos
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.add(construirMenuLateral(), BorderLayout.WEST);

        contenidoCentral = construirBienvenida();
        cuerpo.add(contenidoCentral, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        // Status bar inferior (consistente con POSView)
        JLabel statusBar = new JLabel("  Panel de administración listo  ·  Atajos: Alt+1..6  ·  Ctrl+L para salir");
        statusBar.setFont(GalaxTheme.FUENTE_BODY);
        statusBar.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        statusBar.setOpaque(true);
        statusBar.setBackground(GalaxTheme.FONDO_PANEL);
        statusBar.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)
        ));
        add(statusBar, BorderLayout.SOUTH);
        // La expiración por inactividad (10 min) se detecta únicamente cuando
        // el admin intenta usar alguna operación: el controller devuelve
        // "Sesión no válida" y la vista lo maneja. No se usa timer de watchdog
        // para evitar ventanas duplicadas.
    }

    private JPanel construirEncabezado() {
        // Mismo patrón que POSView: barra roja fina arriba + header blanco.
        // Mantiene la marca presente sin saturar la vista.
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel acentoSuperior = new JPanel();
        acentoSuperior.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acentoSuperior.setPreferredSize(new Dimension(0, 4));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(GalaxTheme.FONDO_PANEL);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)
        ));

        // -- Izquierda: logo + subtítulo "Administración" --
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);

        JLabel logo = new JLabel("GALAX");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 22));
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitulo = new JLabel("Panel de Administración");
        subtitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        subtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        subtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(logo);
        left.add(subtitulo);

        // -- Derecha: admin / hora / cerrar sesión --
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setOpaque(false);

        JLabel lblAdmin = new JLabel("Admin: " + TokenManager.getUsuario(token).getUsuario());
        lblAdmin.setFont(GalaxTheme.FUENTE_BODY);
        lblAdmin.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JLabel sep = new JLabel("·");
        sep.setForeground(GalaxTheme.TEXTO_TERCIARIO);

        JLabel lblHora = new JLabel(new SimpleDateFormat("dd/MM/yyyy  HH:mm").format(new Date()));
        lblHora.setFont(GalaxTheme.FUENTE_BODY);
        lblHora.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JButton btnSalir = GalaxTheme.botonGhost("Cerrar sesión");
        btnSalir.addActionListener(e -> cerrarSesion());

        right.add(lblAdmin);
        right.add(sep);
        right.add(lblHora);
        right.add(Box.createHorizontalStrut(8));
        right.add(btnSalir);

        header.add(left,  BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);

        contenedor.add(acentoSuperior, BorderLayout.NORTH);
        contenedor.add(header,         BorderLayout.CENTER);
        return contenedor;
    }

    private JPanel construirMenuLateral() {
        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(GalaxTheme.FONDO_PANEL);
        menu.setPreferredSize(new Dimension(260, 0));
        menu.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 0, 1, GalaxTheme.BORDE),
            new EmptyBorder(24, 18, 24, 18)
        ));

        JLabel titulo = new JLabel("MÓDULOS");
        titulo.setFont(GalaxTheme.FUENTE_CAPTION);
        titulo.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        menu.add(titulo);
        menu.add(Box.createRigidArea(new Dimension(0, 10)));

        Runnable accInv    = () -> new InventarioView(token).setVisible(true);
        Runnable accUsr    = () -> new UsuariosView(token).setVisible(true);
        Runnable accRep    = () -> new ReportesView(token).setVisible(true);
        Runnable accCierre = () -> new CierreCajaView(token).setVisible(true);
        Runnable accDevol  = () -> new DevolucionesView(token).setVisible(true);
        Runnable accReimpr = () -> new ReimpresionView(token).setVisible(true);

        // Botones del menú lateral con etiqueta numérica para Alt+N.
        JButton b1 = crearBotonModuloActivo("Inventario",         "1", "Inventario - Alt+1",   accInv);
        JButton b2 = crearBotonModuloActivo("Usuarios",           "2", "Usuarios - Alt+2",     accUsr);
        JButton b3 = crearBotonModuloActivo("Reportes de ventas", "3", "Reportes - Alt+3",     accRep);
        JButton b4 = crearBotonModuloActivo("Cierre de caja",     "4", "Cierre de caja - Alt+4", accCierre);
        JButton b5 = crearBotonModuloActivo("Devoluciones",       "5", "Devoluciones - Alt+5", accDevol);
        JButton b6 = crearBotonModuloActivo("Reimpresión",        "6", "Reimpresión - Alt+6",  accReimpr);

        menu.add(b1); menu.add(Box.createRigidArea(new Dimension(0, 4)));
        menu.add(b2); menu.add(Box.createRigidArea(new Dimension(0, 4)));
        menu.add(b3); menu.add(Box.createRigidArea(new Dimension(0, 4)));
        menu.add(b4); menu.add(Box.createRigidArea(new Dimension(0, 4)));
        menu.add(b5); menu.add(Box.createRigidArea(new Dimension(0, 4)));
        menu.add(b6);

        // Foco inicial al primer módulo cuando el panel se vuelve visible,
        // para que el admin pueda activar Enter directamente si lo desea.
        SwingUtilities.invokeLater(b1::requestFocusInWindow);

        // Registrar atajos Alt+1..5 (los módulos activos) y Ctrl+L (cerrar sesión)
        // Se hace aquí porque getRootPane() requiere que la ventana ya esté
        // siendo construida - se invoca desde el constructor justo después
        // de configurar el contentPane.
        SwingUtilities.invokeLater(() -> {
            JRootPane rp = getRootPane();
            if (rp == null) return;
            InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
            ActionMap am = rp.getActionMap();
            int alt = java.awt.event.InputEvent.ALT_DOWN_MASK;

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_1, alt), "modInv");
            am.put("modInv", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accInv.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_2, alt), "modUsr");
            am.put("modUsr", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accUsr.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_3, alt), "modRep");
            am.put("modRep", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accRep.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_4, alt), "modCierre");
            am.put("modCierre", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accCierre.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_5, alt), "modDevol");
            am.put("modDevol", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accDevol.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_6, alt), "modReimpr");
            am.put("modReimpr", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { accReimpr.run(); }
            });
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_L,
                java.awt.event.InputEvent.CTRL_DOWN_MASK), "cerrarSesion");
            am.put("cerrarSesion", new AbstractAction() {
                @Override public void actionPerformed(java.awt.event.ActionEvent e) { cerrarSesion(); }
            });
        });

        return menu;
    }

    /**
     * Botón de módulo para el menú lateral. Layout:
     *   [ # ]  Texto del módulo
     * El número va en un "chip" cuadrado a la izquierda (visual mnemonic
     * para Alt+N). Hover/foco resaltan con un tinte rosado MUY tenue y
     * una barra roja vertical aparece a la izquierda cuando el botón
     * tiene foco — eso reemplaza al borde amarillo grueso anterior.
     */
    private JButton crearBotonModuloActivo(String texto, String numero,
                                            String tooltip, Runnable accion) {
        JButton b = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                                    RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                                    RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

                boolean hover = getModel().isRollover() || hasFocus();
                boolean press = getModel().isPressed();

                // Fondo
                Color fondo = GalaxTheme.FONDO_PANEL;
                if (press)      fondo = new Color(245, 224, 224);
                else if (hover) fondo = new Color(252, 240, 240);
                g2.setColor(fondo);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);

                // Barra vertical roja indicadora de foco
                if (hasFocus()) {
                    g2.setColor(GalaxTheme.ACCION_PRIMARIA);
                    g2.fillRoundRect(0, 6, 3, getHeight() - 12, 3, 3);
                }

                // Chip numérico cuadrado (Alt+N)
                int chipSize = 24;
                int chipX = 14;
                int chipY = (getHeight() - chipSize) / 2;
                g2.setColor(hover ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.FONDO_ALTERNO);
                g2.fillRoundRect(chipX, chipY, chipSize, chipSize, 6, 6);
                g2.setFont(GalaxTheme.FUENTE_BODY_BOLD);
                FontMetrics fmChip = g2.getFontMetrics();
                int nx = chipX + (chipSize - fmChip.stringWidth(numero)) / 2;
                int ny = chipY + (chipSize - fmChip.getHeight()) / 2 + fmChip.getAscent();
                g2.setColor(hover ? GalaxTheme.TEXTO_INVERSO : GalaxTheme.TEXTO_SECUNDARIO);
                g2.drawString(numero, nx, ny);

                // Texto del módulo
                g2.setFont(GalaxTheme.FUENTE_BODY_BOLD);
                FontMetrics fm = g2.getFontMetrics();
                int ty = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.setColor(hover ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
                g2.drawString(getText(), chipX + chipSize + 12, ty);

                g2.dispose();
            }
            @Override protected void paintBorder(Graphics g) { /* sin borde */ }
            @Override public boolean isContentAreaFilled() { return false; }
        };
        b.setText(texto);
        b.setToolTipText(tooltip);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        b.setPreferredSize(new Dimension(220, 44));
        b.setFocusPainted(false);
        b.setFocusable(true);
        b.setOpaque(false);
        b.setBorder(BorderFactory.createEmptyBorder());
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> accion.run());
        return b;
    }

    private JPanel construirBienvenida() {
        JPanel raiz = new JPanel(new BorderLayout(0, 24));
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(28, 32, 28, 32));

        // --- Saludo: título grande + caption con fecha/hora ---
        String nombreAdmin;
        try {
            galax.model.entities.Usuario u = TokenManager.getUsuario(token);
            nombreAdmin = (u != null && u.getUsuario() != null) ? u.getUsuario() : "Administrador";
        } catch (Exception ex) { nombreAdmin = "Administrador"; }
        String nombreCap = nombreAdmin.isEmpty() ? "Administrador"
            : Character.toUpperCase(nombreAdmin.charAt(0))
              + (nombreAdmin.length() > 1 ? nombreAdmin.substring(1) : "");

        JPanel saludo = new JPanel();
        saludo.setLayout(new BoxLayout(saludo, BoxLayout.Y_AXIS));
        saludo.setOpaque(false);

        JLabel lblSaludo = new JLabel("Hola, " + nombreCap);
        lblSaludo.setFont(new Font("Segoe UI", Font.BOLD, 26));
        lblSaludo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblSaludo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblFecha = new JLabel("Resumen del día · "
            + new SimpleDateFormat("EEEE d 'de' MMMM, HH:mm").format(new Date()));
        lblFecha.setFont(GalaxTheme.FUENTE_BODY);
        lblFecha.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblFecha.setAlignmentX(Component.LEFT_ALIGNMENT);

        saludo.add(lblSaludo);
        saludo.add(Box.createRigidArea(new Dimension(0, 4)));
        saludo.add(lblFecha);
        raiz.add(saludo, BorderLayout.NORTH);

        // --- Tarjetas de estado (dashboard) ---
        JPanel tarjetas = new JPanel(new GridLayout(2, 3, 18, 18));
        tarjetas.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        // 1) Estado del turno
        Turno turno = null;
        try { turno = CajaController.obtenerAbierto(token); } catch (Exception ignored) {}
        if (turno != null) {
            String apertura = turno.getFechaApertura().format(
                java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            tarjetas.add(tarjeta("Turno", "Activo",
                "Turno #" + turno.getId() + " · abierto " + apertura,
                EstadoCard.EXITO));
        } else {
            tarjetas.add(tarjeta("Turno", "Sin abrir",
                "Se abre al primer cobro del día",
                EstadoCard.ADVERTENCIA));
        }

        // 2) Productos con stock bajo
        int stockBajoCount = 0;
        try {
            List<Producto> alertas = (List<Producto>)
                ((Object[]) InventarioController.obtenerAlertas(token).getDato())[0];
            stockBajoCount = alertas.size();
        } catch (Exception ignored) {}
        tarjetas.add(tarjeta("Stock bajo",
            stockBajoCount == 0 ? "Sin alertas" : String.valueOf(stockBajoCount),
            stockBajoCount == 0 ? "Todos los productos sobre el mínimo"
                                : "producto(s) bajo el mínimo",
            stockBajoCount > 0 ? EstadoCard.CRITICO : EstadoCard.EXITO));

        // 3) Devoluciones de hoy
        int devHoy = 0;
        try {
            LocalDate hoy = LocalDate.now();
            for (Devolucion d : DevolucionDAO.listarPorRangoFechas(hoy, hoy)) devHoy++;
        } catch (Exception ignored) {}
        tarjetas.add(tarjeta("Devoluciones hoy",
            devHoy == 0 ? "Ninguna" : String.valueOf(devHoy),
            devHoy == 0 ? "Sin devoluciones registradas hoy"
                        : "devolución(es) registrada(s) hoy",
            devHoy > 0 ? EstadoCard.ADVERTENCIA : EstadoCard.EXITO));

        // 4) Ventas del turno actual
        int ventasTurno = 0;
        double totalTurno = 0;
        if (turno != null) {
            try {
                CajaController.ResumenTurno r = CajaController.calcularResumen(turno.getId());
                ventasTurno = r.numeroVentas;
                totalTurno  = r.netoGeneral;
            } catch (Exception ignored) {}
        }
        tarjetas.add(tarjeta("Ventas del turno",
            "S/ " + String.format("%.2f", totalTurno),
            ventasTurno + " venta(s) registrada(s)",
            EstadoCard.NEUTRO));

        // 5) Último backup
        String ultimoBackup = BackupManager.ultimoBackup();
        int numBackups = BackupManager.contarBackups();
        if (ultimoBackup == null) {
            tarjetas.add(tarjeta("Backup", "Sin backups",
                "Se crea automáticamente al cerrar caja", EstadoCard.ADVERTENCIA));
        } else {
            tarjetas.add(tarjeta("Backup",
                ultimoBackup.replace("_", " "),
                numBackups + " backup(s) disponible(s)",
                EstadoCard.EXITO));
        }

        // 6) Sesión
        String inicioSesion = TokenManager.getSesion(token).getInicioSesion()
            .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"));
        tarjetas.add(tarjeta("Sesión", "Activa",
            "Iniciada " + inicioSesion + " · expira tras 10 min sin actividad",
            EstadoCard.NEUTRO));

        raiz.add(tarjetas, BorderLayout.CENTER);
        return raiz;
    }

    /** Estados visuales de una tarjeta del dashboard. */
    private enum EstadoCard { EXITO, ADVERTENCIA, CRITICO, NEUTRO }

    /**
     * Tarjeta de dashboard:
     *   - Barra vertical fina a la izquierda con el color del estado
     *     (única indicación visual, intuitiva sin texto adicional)
     *   - Título pequeño en gris (caption)
     *   - Métrica grande en color principal
     *   - Subtítulo descriptivo en gris medio
     */
    private JPanel tarjeta(String titulo, String metrica, String subtitulo, EstadoCard estado) {
        final Color colorEstado;
        switch (estado) {
            case EXITO:       colorEstado = GalaxTheme.EXITO;           break;
            case ADVERTENCIA: colorEstado = GalaxTheme.ADVERTENCIA;     break;
            case CRITICO:     colorEstado = GalaxTheme.ACCION_CRITICA;  break;
            default:          colorEstado = GalaxTheme.TEXTO_TERCIARIO; break;
        }

        JPanel card = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // Fondo blanco redondeado
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                // Borde sutil
                g2.setColor(GalaxTheme.BORDE);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                // Barra vertical de estado a la izquierda (único indicador)
                g2.setColor(colorEstado);
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                g2.dispose();
            }
        };
        card.setLayout(new BorderLayout(0, 0));
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel lblTitulo = new JLabel(titulo.toUpperCase());
        lblTitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblMetrica = new JLabel(metrica);
        lblMetrica.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblMetrica.setForeground(estado == EstadoCard.CRITICO
            ? GalaxTheme.ACCION_CRITICA : GalaxTheme.TEXTO_PRINCIPAL);
        lblMetrica.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblSubtitulo = new JLabel(subtitulo);
        lblSubtitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblSubtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblSubtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel contenido = new JPanel();
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.setOpaque(false);
        contenido.add(lblTitulo);
        contenido.add(Box.createRigidArea(new Dimension(0, 10)));
        contenido.add(lblMetrica);
        contenido.add(Box.createRigidArea(new Dimension(0, 4)));
        contenido.add(lblSubtitulo);

        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    private void cerrarSesion() {
        int op = JOptionPane.showConfirmDialog(this,
            "¿Está seguro de cerrar sesión?", "Cerrar sesión",
            JOptionPane.YES_NO_OPTION);
        if (op == JOptionPane.YES_OPTION) {
            AuthController.cerrarSesion(token);
            new LoginView().setVisible(true);
            dispose();
        }
    }
}

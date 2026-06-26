package galax.view.cajero;

import galax.controller.AuthController;
import galax.controller.VentaController;
import galax.model.dao.ClienteDAO;
import galax.model.entities.Cliente;
import galax.model.entities.ItemVenta;
import galax.model.entities.Producto;
import galax.model.entities.Ticket;
import galax.model.entities.Venta;
import galax.util.GalaxTheme;
import galax.util.TokenManager;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * POSView - Pantalla principal del cajero. Es la "voz" del sistema
 * durante toda su jornada laboral.
 *
 * Cubre las interfaces de HU-02 a HU-09.
 *
 * Diseño:
 *   - Izquierda: ticket de venta en curso (tabla de items + total grande)
 *   - Derecha:   panel de acciones (escaneo, búsqueda, descuento, cobro, anular)
 *   - Atajos:    F4 búsqueda manual, F6 descuento, F3 eliminar productos, ENTER escanear
 *
 * Mensajes de error en rojo Galax, éxitos en verde, montos grandes
 * con tipografía de 32px para alta visibilidad en horas pico.
 */
public class POSView extends JFrame {

    private final String token;
    private Venta ventaActiva;

    // Componentes UI (no final porque se asignan en métodos auxiliares)
    private JTextField campoEscaneoRef;
    private JTable tablaItems;
    private DefaultTableModel modeloTabla;
    private JLabel labelTotal;
    private JLabel labelDescuento;
    private JLabel labelMensaje;
    private JLabel labelCajero;
    private JLabel labelHora;

    // HU-18: pantalla secundaria orientada al cliente. Se abre al construir
    // el POS y se actualiza tras cada operación que modifica el ticket.
    private PantallaClienteView pantallaCliente;

    public POSView(String token) {
        this.token = token;
        this.ventaActiva = nuevaVenta();

        // ---------- Configuración del JFrame ----------
        setTitle("TPS Galax - Punto de Venta");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1180, 720);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        // Cerrar ventana = intentar cerrar sesión (HU-09)
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { intentarCerrarSesion(); }
        });

        // ---------- Encabezado superior ----------
        add(construirEncabezado(), BorderLayout.NORTH);

        // ---------- Cuerpo: ticket a la izquierda, acciones a la derecha ----------
        JPanel cuerpo = new JPanel(new BorderLayout(18, 0));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));

        // Tabla de items. Solo la columna "Cant." es editable; las demás
        // (precio, descuento, subtotal) se calculan o se asignan al escanear
        // y no tiene sentido modificarlas a mano.
        modeloTabla = new DefaultTableModel(
            new Object[]{"#", "Producto", "Cant.", "P. Unit.", "Desc %", "Subtotal"}, 0
        ) {
            @Override public boolean isCellEditable(int r, int c) { return c == 2; }
        };
        tablaItems = new JTable(modeloTabla);
        estilizarTabla();

        // Listener para detectar el cambio de cantidad. Usamos una bandera
        // estática para evitar recursión cuando el handler revierte un valor
        // inválido (que dispararía el evento de nuevo).
        modeloTabla.addTableModelListener(new javax.swing.event.TableModelListener() {
            private boolean ignorar = false;
            @Override
            public void tableChanged(javax.swing.event.TableModelEvent e) {
                if (ignorar) return;
                if (e.getType() != javax.swing.event.TableModelEvent.UPDATE) return;
                if (e.getColumn() != 2) return;
                int fila = e.getFirstRow();
                if (fila < 0 || fila >= ventaActiva.getItems().size()) return;
                Object val = modeloTabla.getValueAt(fila, 2);
                ignorar = true;
                try {
                    cambiarCantidadItem(fila, val == null ? "" : val.toString());
                } finally {
                    ignorar = false;
                }
            }
        });

        JScrollPane scroll = new JScrollPane(tablaItems);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(GalaxTheme.FONDO_PANEL);

        // Panel del ticket en formato "card": fondo blanco con borde sutil,
        // todo el ticket vive en un contenedor visualmente unificado.
        JPanel panelTicket = new JPanel(new BorderLayout(0, 0));
        panelTicket.setBackground(GalaxTheme.FONDO_PANEL);
        panelTicket.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));

        JPanel headerTicket = new JPanel(new BorderLayout());
        headerTicket.setBackground(GalaxTheme.FONDO_PANEL);
        headerTicket.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(14, 18, 14, 18)
        ));
        JLabel lblTicket = new JLabel("Ticket de venta en curso");
        lblTicket.setFont(GalaxTheme.FUENTE_SUBTITULO);
        lblTicket.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel lblTicketHint = new JLabel("Escaneá o usá F4 para agregar productos");
        lblTicketHint.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTicketHint.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        headerTicket.add(lblTicket, BorderLayout.WEST);
        headerTicket.add(lblTicketHint, BorderLayout.EAST);

        panelTicket.add(headerTicket, BorderLayout.NORTH);
        panelTicket.add(scroll, BorderLayout.CENTER);
        panelTicket.add(construirPanelTotal(), BorderLayout.SOUTH);

        cuerpo.add(panelTicket, BorderLayout.CENTER);
        cuerpo.add(construirPanelAcciones(), BorderLayout.EAST);

        add(cuerpo, BorderLayout.CENTER);

        // ---------- Barra de mensajes inferior ----------
        // Status bar tipo IDE: fondo blanco, borde superior fino, texto a
        // la izquierda con un punto de color que indica estado.
        labelMensaje = new JLabel("  Listo");
        labelMensaje.setFont(GalaxTheme.FUENTE_BODY);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setHorizontalAlignment(SwingConstants.LEFT);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)
        ));
        add(labelMensaje, BorderLayout.SOUTH);

        // ---------- Atajos globales de teclado (HU-09: uso ágil sin mouse) ----------
        registrarAtajosGlobales();

        // ---------- Pantalla del cliente (HU-18) ----------
        // Si por algún motivo no puede crearse (escenario 3 de la HU-18),
        // capturamos el error y seguimos funcionando sin la pantalla.
        try {
            pantallaCliente = new PantallaClienteView();
            pantallaCliente.setVisible(true);
        } catch (Exception ex) {
            System.err.println("[POSView] No se pudo abrir la pantalla del cliente: "
                + ex.getMessage() + " - El POS sigue operando normalmente.");
            pantallaCliente = null;
        }

        // ---------- Inicialización ----------
        // campoEscaneoRef ya fue creado por construirPanelAcciones() unas líneas arriba
        SwingUtilities.invokeLater(() -> {
            campoEscaneoRef.requestFocusInWindow();
            iniciarRelojSuperior();
        });
    }

    /**
     * Registra atajos de teclado a nivel de toda la ventana usando el
     * InputMap WHEN_IN_FOCUSED_WINDOW. Esto garantiza que las teclas
     * funcionen incluso si el foco está en la tabla, en un botón o en
     * cualquier otro componente - clave para que el cajero trabaje rápido
     * sin necesidad de hacer click en el campo de escaneo cada vez.
     *
     * Atajos definidos:
     *   F2  >> Cobrar con Yape/Plin
     *   F3  >> Eliminar productos / cancelar venta
     *   F4  >> Búsqueda manual de producto
     *   F5  >> Foco al campo de escaneo (volver al flujo principal)
     *   F6  >> Aplicar descuento al ítem seleccionado
     *   F9  >> Cobrar en efectivo
     *   Esc >> Limpiar campo de escaneo y volver el foco a él
     *   Ctrl+L >> Cerrar sesión
     */
    private void registrarAtajosGlobales() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        // F2: pago digital
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "pagoDigital");
        am.put("pagoDigital", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cobrarDigital(); }
        });

        // F3: anular ítem
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "anular");
        am.put("anular", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirAnular(); }
        });

        // F4: búsqueda manual
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "buscar");
        am.put("buscar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirBusquedaManual(); }
        });

        // F5: foco al campo de escaneo
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "focoEscaneo");
        am.put("focoEscaneo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                campoEscaneoRef.requestFocusInWindow();
                campoEscaneoRef.selectAll();
            }
        });

        // F6: descuento
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "descuento");
        am.put("descuento", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { abrirDescuento(); }
        });

        // F9: cobrar efectivo
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "cobrarEfectivo");
        am.put("cobrarEfectivo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cobrarEfectivo(); }
        });

        // Esc: limpiar campo y volver el foco
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "limpiarFoco");
        am.put("limpiarFoco", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                campoEscaneoRef.setText("");
                campoEscaneoRef.requestFocusInWindow();
            }
        });

        // Ctrl+L: cerrar sesión
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, java.awt.event.InputEvent.CTRL_DOWN_MASK),
               "cerrarSesion");
        am.put("cerrarSesion", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { intentarCerrarSesion(); }
        });
    }

    // --------------------------------------------------------------------
    //   Helpers de construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        // Contenedor: barra roja muy fina arriba + header blanco.
        // El rojo deja de ser un bloque saturado y se vuelve un acento
        // de marca, casi como el "punto rojo" de una marca premium.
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

        // -- Izquierda: logo + subtítulo --
        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);

        JLabel logo = new JLabel("GALAX");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 22));
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel subtitulo = new JLabel("Punto de Venta");
        subtitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        subtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        subtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(logo);
        left.add(subtitulo);

        // -- Derecha: usuario / hora / cerrar sesión --
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setOpaque(false);

        labelCajero = new JLabel("Cajero: " + TokenManager.getUsuario(token).getUsuario());
        labelCajero.setFont(GalaxTheme.FUENTE_BODY);
        labelCajero.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        // Separador vertical fino entre cajero y hora
        JLabel sep = new JLabel("·");
        sep.setForeground(GalaxTheme.TEXTO_TERCIARIO);

        labelHora = new JLabel("");
        labelHora.setFont(GalaxTheme.FUENTE_BODY);
        labelHora.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JButton btnSalir = GalaxTheme.botonGhost("Cerrar sesión");
        btnSalir.addActionListener(e -> intentarCerrarSesion());

        right.add(labelCajero);
        right.add(sep);
        right.add(labelHora);
        right.add(Box.createHorizontalStrut(8));
        right.add(btnSalir);

        header.add(left,  BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);

        contenedor.add(acentoSuperior, BorderLayout.NORTH);
        contenedor.add(header,         BorderLayout.CENTER);
        return contenedor;
    }

    private JPanel construirPanelTotal() {
        // Pie del card del ticket: fondo gris muy claro, separación
        // visual fuerte respecto a las filas. El monto va en rojo de
        // marca para que sea el primer ítem que ve el cajero.
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(GalaxTheme.FONDO_ALTERNO);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(18, 24, 18, 28)
        ));

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel lblCap = new JLabel("TOTAL A COBRAR");
        lblCap.setFont(GalaxTheme.FUENTE_CAPTION);
        lblCap.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblCap.setAlignmentX(Component.LEFT_ALIGNMENT);
        // Línea secundaria bajo el caption: cuando hay descuento, muestra el
        // monto ahorrado (S/) — el dato que pidió el cajero —; si no, una
        // nota neutra. refrescarTabla() actualiza su texto y color.
        labelDescuento = new JLabel("Incluye descuentos aplicados");
        labelDescuento.setFont(GalaxTheme.FUENTE_CAPTION);
        labelDescuento.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        labelDescuento.setAlignmentX(Component.LEFT_ALIGNMENT);
        izq.add(lblCap);
        izq.add(labelDescuento);

        labelTotal = new JLabel("S/ 0.00");
        labelTotal.setFont(GalaxTheme.FUENTE_MONTO);
        labelTotal.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelTotal.setHorizontalAlignment(SwingConstants.RIGHT);

        panel.add(izq,         BorderLayout.WEST);
        panel.add(labelTotal,  BorderLayout.EAST);
        return panel;
    }

    private JPanel construirPanelAcciones() {
        // Card blanca con todos los controles agrupados por sección.
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GalaxTheme.FONDO_PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 18, 18, 18)
        ));
        panel.setPreferredSize(new Dimension(330, 0));

        // ====== Sección escaneo ======
        panel.add(seccionHeader("Escaneo"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        campoEscaneoRef = new JTextField();
        GalaxTheme.estilizarCampo(campoEscaneoRef);
        campoEscaneoRef.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        campoEscaneoRef.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        campoEscaneoRef.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoEscaneoRef.putClientProperty("JTextField.placeholderText",
            "Código de barras…");
        campoEscaneoRef.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER) escanear();
                else if (e.getKeyCode() == KeyEvent.VK_F4) abrirBusquedaManual();
                else if (e.getKeyCode() == KeyEvent.VK_F6) abrirDescuento();
                else if (e.getKeyCode() == KeyEvent.VK_F3) abrirAnular();
            }
        });
        panel.add(campoEscaneoRef);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JLabel hintEscaneo = new JLabel("Enter para confirmar · F5 vuelve aquí");
        hintEscaneo.setFont(GalaxTheme.FUENTE_CAPTION);
        hintEscaneo.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        hintEscaneo.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(hintEscaneo);

        // ====== Sección modificar ticket ======
        panel.add(Box.createRigidArea(new Dimension(0, 22)));
        panel.add(seccionHeader("Modificar ticket"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        JButton btnBuscar = GalaxTheme.botonSecundario("Búsqueda manual  ·  F4");
        btnBuscar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnBuscar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnBuscar.addActionListener(e -> abrirBusquedaManual());

        JButton btnDescuento = GalaxTheme.botonSecundario("Aplicar descuento  ·  F6");
        btnDescuento.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnDescuento.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnDescuento.addActionListener(e -> abrirDescuento());

        JButton btnAnular = GalaxTheme.botonCritico("Eliminar productos  ·  F3");
        btnAnular.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnAnular.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btnAnular.addActionListener(e -> abrirAnular());

        panel.add(btnBuscar);
        panel.add(Box.createRigidArea(new Dimension(0, 7)));
        panel.add(btnDescuento);
        panel.add(Box.createRigidArea(new Dimension(0, 7)));
        panel.add(btnAnular);

        // ====== Sección cobro ======
        panel.add(Box.createRigidArea(new Dimension(0, 22)));
        panel.add(seccionHeader("Cobro"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));

        JButton btnEfectivo = GalaxTheme.botonPrimario("Cobrar efectivo  ·  F9");
        btnEfectivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnEfectivo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));
        btnEfectivo.setFont(new Font("Segoe UI", Font.BOLD, 14));
        btnEfectivo.addActionListener(e -> cobrarEfectivo());

        JButton btnYape = GalaxTheme.botonPrimario("Yape / Plin  ·  F2");
        btnYape.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnYape.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnYape.addActionListener(e -> cobrarDigital());

        panel.add(btnEfectivo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(btnYape);

        // ====== Pie: tira de atajos ======
        panel.add(Box.createVerticalGlue());
        panel.add(construirTiraAtajos());

        return panel;
    }

    /**
     * Crea un header de sección consistente: caption pequeña en mayúsculas
     * con tracking ligero, sobre una línea fina divisoria opcional.
     */
    private JComponent seccionHeader(String texto) {
        JLabel l = new JLabel(texto.toUpperCase());
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        l.setBorder(new EmptyBorder(0, 0, 6, 0));
        return l;
    }

    /**
     * Tira inferior con chips de atajos. Más legible que el bloque HTML
     * anterior y consistente con el resto del L&F.
     */
    private JComponent construirTiraAtajos() {
        JPanel wrap = new JPanel();
        wrap.setLayout(new BoxLayout(wrap, BoxLayout.Y_AXIS));
        wrap.setOpaque(false);
        wrap.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(14, 0, 0, 0)
        ));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel titulo = new JLabel("Atajos rápidos");
        titulo.setFont(GalaxTheme.FUENTE_CAPTION);
        titulo.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(titulo);
        wrap.add(Box.createRigidArea(new Dimension(0, 6)));

        wrap.add(filaAtajos("F5", "Foco escaneo",  "Esc", "Limpiar"));
        wrap.add(Box.createRigidArea(new Dimension(0, 4)));
        wrap.add(filaAtajos("F4", "Buscar",        "F6",  "Descuento"));
        wrap.add(Box.createRigidArea(new Dimension(0, 4)));
        wrap.add(filaAtajos("F3", "Eliminar",      "Ctrl+L", "Salir"));

        return wrap;
    }

    private JComponent filaAtajos(String k1, String l1, String k2, String l2) {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.add(GalaxTheme.chip(k1));
        JLabel a = new JLabel(l1);
        a.setFont(GalaxTheme.FUENTE_CAPTION);
        a.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        fila.add(a);
        fila.add(Box.createHorizontalStrut(8));
        fila.add(GalaxTheme.chip(k2));
        JLabel b = new JLabel(l2);
        b.setFont(GalaxTheme.FUENTE_CAPTION);
        b.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        fila.add(b);
        return fila;
    }

    private void estilizarTabla() {
        tablaItems.setFont(GalaxTheme.FUENTE_BODY);
        tablaItems.setRowHeight(32);
        tablaItems.setShowGrid(false);
        tablaItems.setIntercellSpacing(new Dimension(0, 0));
        tablaItems.setBackground(GalaxTheme.FONDO_PANEL);
        tablaItems.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        // Selección: tinte rojizo MUY tenue, coherente con la marca, no naranja.
        tablaItems.setSelectionBackground(new Color(248, 230, 230));
        tablaItems.setSelectionForeground(GalaxTheme.TEXTO_PRINCIPAL);
        // Selección múltiple (HU-04, HU-08): el cajero puede aplicar descuento
        // o eliminar varios ítems con Ctrl+click o Shift+click.
        tablaItems.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        tablaItems.setFillsViewportHeight(true);

        // FlatLaf: filas alternadas (zebra) y borde de celda nulo
        tablaItems.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);

        JTableHeader header = tablaItems.getTableHeader();
        header.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        header.setBackground(GalaxTheme.FONDO_ALTERNO);
        header.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE));

        // Alinear columnas numéricas a la derecha
        javax.swing.table.DefaultTableCellRenderer derecha = new javax.swing.table.DefaultTableCellRenderer();
        derecha.setHorizontalAlignment(SwingConstants.RIGHT);
        derecha.setBorder(new EmptyBorder(0, 0, 0, 14));
        for (int col : new int[]{2, 3, 4, 5}) {
            if (col < tablaItems.getColumnCount()) {
                tablaItems.getColumnModel().getColumn(col).setCellRenderer(derecha);
            }
        }
        // Ancho relativo: # angosto, Producto ancho, resto medio
        if (tablaItems.getColumnCount() >= 6) {
            tablaItems.getColumnModel().getColumn(0).setPreferredWidth(40);
            tablaItems.getColumnModel().getColumn(1).setPreferredWidth(260);
            tablaItems.getColumnModel().getColumn(2).setPreferredWidth(60);
            tablaItems.getColumnModel().getColumn(3).setPreferredWidth(90);
            tablaItems.getColumnModel().getColumn(4).setPreferredWidth(70);
            tablaItems.getColumnModel().getColumn(5).setPreferredWidth(100);
        }
    }

    private void iniciarRelojSuperior() {
        Timer reloj = new Timer(1000, e -> {
            labelHora.setText(new SimpleDateFormat("dd/MM/yyyy  HH:mm:ss").format(new Date()));
        });
        reloj.setInitialDelay(0);
        reloj.start();
        // La verificación de token se hace al usar cada controller: si la sesión
        // expira por inactividad (10 min sin operaciones), el cajero verá el mensaje
        // "Sesión no válida" en su próxima acción. No se usa timer de watchdog para
        // evitar ventanas duplicadas.
    }

    // --------------------------------------------------------------------
    //   Lógica de eventos
    // --------------------------------------------------------------------

    /**
     * Crea una nueva venta vacía para empezar a registrar productos.
     */
    private Venta nuevaVenta() {
        Venta v = new Venta();
        v.setIdCajero(TokenManager.getUsuario(token).getId());
        // El idTurno se asigna dentro de VentaController.finalizarCobro
        // mediante CajaController.asegurarTurnoActivo (Fase 7).
        return v;
    }

    private void escanear() {
        String codigo = campoEscaneoRef.getText().trim();
        if (codigo.isEmpty()) return;

        VentaController.ResultadoOperacion r = VentaController.escanearProducto(token, ventaActiva, codigo);
        manejarResultadoYActualizar(r);
        campoEscaneoRef.setText("");
        campoEscaneoRef.requestFocusInWindow();
    }

    /**
     * HU-03: búsqueda manual con un único diálogo modal.
     * Layout:
     *   - Campo de búsqueda en la parte superior (filtra en tiempo real)
     *   - Tabla con los productos coincidentes
     *   - Spinner para indicar la cantidad
     *   - Botones Agregar y Cancelar
     * No se reabre tras agregar: el diálogo se cierra y se vuelve al POS.
     */
    @SuppressWarnings("unchecked")
    private void abrirBusquedaManual() {
        // 1) Obtener catálogo completo activo
        java.util.List<Producto> catalogo = galax.model.dao.ProductoDAO.listarActivos();

        // 2) Construir UI del diálogo
        JDialog dlg = new JDialog(this, "Búsqueda manual (F4)", true);
        dlg.setSize(640, 480);
        dlg.setLocationRelativeTo(this);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        dlg.setLayout(new BorderLayout(0, 8));

        // -- Panel superior: campo de búsqueda --
        JPanel pBuscar = new JPanel(new BorderLayout(8, 0));
        pBuscar.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pBuscar.setBorder(new EmptyBorder(14, 14, 4, 14));
        JLabel lbl = new JLabel("Buscar:");
        lbl.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JTextField campoBusca = new JTextField();
        GalaxTheme.estilizarCampo(campoBusca);
        pBuscar.add(lbl, BorderLayout.WEST);
        pBuscar.add(campoBusca, BorderLayout.CENTER);

        // -- Tabla de resultados --
        DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Producto", "Categoría", "Precio", "Stock"}, 0
        ) { @Override public boolean isCellEditable(int row, int col) { return false; } };
        JTable tabla = new JTable(modelo);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(26);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setSelectionBackground(new Color(255, 230, 200));
        tabla.setSelectionForeground(GalaxTheme.TEXTO_PRINCIPAL);

        // ids por fila para recuperar el producto seleccionado
        final List<Integer> idsPorFila = new java.util.ArrayList<>();

        Runnable recargar = () -> {
            modelo.setRowCount(0);
            idsPorFila.clear();
            String f = campoBusca.getText().trim().toLowerCase();
            for (Producto p : catalogo) {
                if (f.isEmpty() || p.getNombre().toLowerCase().contains(f)
                        || p.getCategoria().toLowerCase().contains(f)) {
                    modelo.addRow(new Object[]{
                        p.getNombre(), p.getCategoria(),
                        String.format("S/ %.2f", p.getPrecioVenta()),
                        p.getStock()
                    });
                    idsPorFila.add(p.getId());
                }
            }
            if (modelo.getRowCount() > 0) tabla.setRowSelectionInterval(0, 0);
        };
        recargar.run();

        // Filtrado en tiempo real
        campoBusca.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e)  { recargar.run(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e)  { recargar.run(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { recargar.run(); }
        });

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1));

        // -- Panel inferior: cantidad + botones --
        JPanel pInferior = new JPanel(new BorderLayout(10, 0));
        pInferior.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pInferior.setBorder(new EmptyBorder(8, 14, 14, 14));

        JPanel pCantidad = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pCantidad.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JLabel lblCant = new JLabel("Cantidad:");
        lblCant.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblCant.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JSpinner spCantidad = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
        spCantidad.setFont(GalaxTheme.FUENTE_BODY);
        spCantidad.setPreferredSize(new Dimension(80, 36));
        pCantidad.add(lblCant);
        pCantidad.add(spCantidad);

        JPanel pBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        pBotones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        JButton btnAgregar  = GalaxTheme.botonPrimario("Agregar (Enter)");
        pBotones.add(btnCancelar);
        pBotones.add(btnAgregar);

        pInferior.add(pCantidad, BorderLayout.WEST);
        pInferior.add(pBotones,  BorderLayout.EAST);

        dlg.add(pBuscar,  BorderLayout.NORTH);
        dlg.add(scroll,   BorderLayout.CENTER);
        dlg.add(pInferior,BorderLayout.SOUTH);

        // Acciones
        Runnable agregar = () -> {
            int fila = tabla.getSelectedRow();
            if (fila < 0) {
                JOptionPane.showMessageDialog(dlg,
                    "Seleccione un producto de la lista.",
                    "Sin selección", JOptionPane.WARNING_MESSAGE);
                return;
            }
            int idProd = idsPorFila.get(fila);
            int cant = (Integer) spCantidad.getValue();
            VentaController.ResultadoOperacion r2 =
                VentaController.agregarProductoManual(token, ventaActiva, idProd, cant);
            manejarResultadoYActualizar(r2);
            if (r2.fueExitoso()) dlg.dispose();
        };
        btnAgregar.addActionListener(e -> agregar.run());
        btnCancelar.addActionListener(e -> dlg.dispose());
        // Enter in the results table must add the product, not move to the next row.
        // JTable's built-in WHEN_FOCUSED Enter binding (selectNextRow) takes priority
        // over WHEN_IN_FOCUSED_WINDOW, so we override it directly on the table.
        tabla.getInputMap(JComponent.WHEN_FOCUSED).put(
            KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "addProd");
        tabla.getActionMap().put("addProd", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent ev) { agregar.run(); }
        });

        // Enter en cualquier campo -> agregar; Esc -> cancelar
        dlg.getRootPane().setDefaultButton(btnAgregar);
        dlg.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        dlg.getRootPane().getActionMap().put("cancel", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dlg.dispose(); }
        });

        SwingUtilities.invokeLater(campoBusca::requestFocusInWindow);
        dlg.setVisible(true);
    }

    /**
     * HU-04 (cambio de concepto): aplicar descuento sin autorización admin.
     * Si hay filas seleccionadas, el descuento se aplica solo a ellas.
     * Si no hay selección, se aplica sobre todo el ticket.
     */
    private void abrirDescuento() {
        if (ventaActiva.getItems().isEmpty()) {
            mensaje("No hay productos en el ticket para descontar.", false);
            return;
        }
        int[] filas = tablaItems.getSelectedRows();

        JTextField fPorcentaje = new JTextField("10");
        GalaxTheme.estilizarCampo(fPorcentaje);

        String descripcion = (filas.length == 0)
            ? "Sin selección -> el descuento se aplicará a TODO el ticket."
            : "Se aplicará a " + filas.length + " producto(s) seleccionados.";

        Object[] msg = {
            descripcion,
            "Porcentaje de descuento (0-100):", fPorcentaje
        };
        int op = JOptionPane.showConfirmDialog(this, msg, "Aplicar descuento (F6)",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        try {
            double porc = Double.parseDouble(fPorcentaje.getText().trim());
            VentaController.ResultadoOperacion r = VentaController.aplicarDescuento(
                token, ventaActiva, filas, porc);
            manejarResultadoYActualizar(r);
        } catch (NumberFormatException ex) {
            mensaje("Porcentaje de descuento inválido.", false);
        }
    }

    /**
     * HU-08 (cambio de concepto): eliminar productos del ticket.
     * Sin selección -> cancela toda la venta.
     * Con selección -> elimina solo los seleccionados.
     */
    private void abrirAnular() {
        if (ventaActiva.getItems().isEmpty()) {
            mensaje("El ticket está vacío.", false);
            return;
        }
        int[] filas = tablaItems.getSelectedRows();

        String pregunta = (filas.length == 0)
            ? "¿Cancelar TODA la venta? Se eliminarán todos los productos del ticket."
            : "¿Eliminar los " + filas.length + " producto(s) seleccionado(s)?";

        int op = JOptionPane.showConfirmDialog(this, pregunta,
            "Eliminar productos (F3)",
            JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (op != JOptionPane.YES_OPTION) return;

        VentaController.ResultadoOperacion r =
            VentaController.eliminarProductos(token, ventaActiva, filas);
        manejarResultadoYActualizar(r);
    }

    /**
     * Muestra el diálogo de datos del cliente antes de completar una venta.
     * Si el DNI ya está registrado, auto-completa el nombre.
     * Si es nuevo, solicita nombre completo y lo registra.
     * Retorna el ID del cliente registrado, o -1 si el cajero cancela.
     */
    private int solicitarDatosCliente() {
        JTextField campoDni    = new JTextField(12);
        JTextField campoNombre = new JTextField(30);
        JLabel lblEstado       = new JLabel(" ");
        GalaxTheme.estilizarCampo(campoDni);
        GalaxTheme.estilizarCampo(campoNombre);
        lblEstado.setFont(GalaxTheme.FUENTE_BODY);
        campoNombre.setEnabled(false);

        campoDni.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            private void actualizar() {
                String dni = campoDni.getText().trim();
                if (dni.length() == 8 && dni.matches("\\d{8}")) {
                    Cliente c = ClienteDAO.buscarPorDni(dni);
                    if (c != null) {
                        campoNombre.setText(c.getNombresApellidos());
                        campoNombre.setEnabled(false);
                        lblEstado.setText("Cliente registrado: " + c.getNombresApellidos());
                        lblEstado.setForeground(GalaxTheme.EXITO);
                    } else {
                        campoNombre.setText("");
                        campoNombre.setEnabled(true);
                        lblEstado.setText("Cliente nuevo - ingrese nombres y apellidos.");
                        lblEstado.setForeground(GalaxTheme.ADVERTENCIA);
                        SwingUtilities.invokeLater(campoNombre::requestFocusInWindow);
                    }
                } else {
                    campoNombre.setText("");
                    campoNombre.setEnabled(false);
                    lblEstado.setText(" ");
                    lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                }
            }
            @Override public void insertUpdate(javax.swing.event.DocumentEvent e)  { actualizar(); }
            @Override public void removeUpdate(javax.swing.event.DocumentEvent e)  { actualizar(); }
            @Override public void changedUpdate(javax.swing.event.DocumentEvent e) { actualizar(); }
        });

        Object[] msg = {
            "DNI del cliente (8 dígitos):", campoDni,
            "Nombres y apellidos:", campoNombre,
            lblEstado
        };

        int op = JOptionPane.showConfirmDialog(this, msg,
            "Datos del cliente", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return -1;

        String dni    = campoDni.getText().trim();
        String nombre = campoNombre.getText().trim();

        if (!dni.matches("\\d{8}")) {
            JOptionPane.showMessageDialog(this,
                "El DNI debe tener exactamente 8 dígitos numéricos.",
                "DNI inválido", JOptionPane.WARNING_MESSAGE);
            return -1;
        }

        Cliente existente = ClienteDAO.buscarPorDni(dni);
        if (existente != null) return existente.getId();

        if (nombre.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Ingrese el nombre completo del cliente.",
                "Nombre requerido", JOptionPane.WARNING_MESSAGE);
            return -1;
        }

        Cliente nuevo = new Cliente();
        nuevo.setDni(dni);
        nuevo.setNombresApellidos(nombre);
        if (!ClienteDAO.crear(nuevo)) {
            JOptionPane.showMessageDialog(this,
                "Error al registrar el cliente. Intente nuevamente.",
                "Error", JOptionPane.ERROR_MESSAGE);
            return -1;
        }
        return nuevo.getId();
    }

    private void cobrarEfectivo() {
        if (ventaActiva.getItems().isEmpty()) {
            mensaje("No hay productos en el ticket.", false);
            return;
        }
        int idCliente = solicitarDatosCliente();
        if (idCliente < 0) return;
        ventaActiva.setIdCliente(idCliente);

        String txt = JOptionPane.showInputDialog(this,
            String.format("Total a cobrar: S/ %.2f\nIngrese el monto recibido:", ventaActiva.getTotal()),
            "Cobro en efectivo", JOptionPane.PLAIN_MESSAGE);
        if (txt == null) return;
        try {
            double monto = Double.parseDouble(txt.trim());
            VentaController.ResultadoOperacion r = VentaController.cobrarEfectivo(
                token, ventaActiva, monto);
            if (r.fueExitoso()) {
                Ticket ticket = (Ticket) r.getDato();
                mostrarTicket(ticket, ventaActiva);
                ventaActiva = nuevaVenta();
                refrescarTabla();
                campoEscaneoRef.requestFocusInWindow();
            } else {
                mensaje(r.getMensaje(), false);
            }
        } catch (NumberFormatException ex) {
            mensaje("Monto inválido. Ingrese un número.", false);
        }
    }

    private void cobrarDigital() {
        if (ventaActiva.getItems().isEmpty()) {
            mensaje("No hay productos en el ticket.", false);
            return;
        }
        int idCliente = solicitarDatosCliente();
        if (idCliente < 0) return;
        ventaActiva.setIdCliente(idCliente);

        Object[] opciones = {"Yape", "Plin", "Cancelar"};
        int op = JOptionPane.showOptionDialog(this,
            String.format("Total a cobrar: S/ %.2f\nVerifique la transferencia antes de confirmar.",
                ventaActiva.getTotal()),
            "Pago digital",
            JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
        if (op != 0 && op != 1) return;
        String metodo = (op == 0) ? Venta.PAGO_YAPE : Venta.PAGO_PLIN;
        VentaController.ResultadoOperacion r = VentaController.cobrarDigital(token, ventaActiva, metodo);
        if (r.fueExitoso()) {
            Ticket ticket = (Ticket) r.getDato();
            mostrarTicket(ticket, ventaActiva);
            ventaActiva = nuevaVenta();
            refrescarTabla();
            campoEscaneoRef.requestFocusInWindow();
        } else {
            mensaje(r.getMensaje(), false);
        }
    }

    /**
     * Muestra el ticket emitido en un diálogo modal (simula la impresión).
     */
    private void mostrarTicket(Ticket ticket, Venta venta) {
        StringBuilder sb = new StringBuilder();
        sb.append("============================================\n");
        sb.append("       GALAX - Sede Galeno                  \n");
        sb.append("       Prol. César Vallejo, Trujillo        \n");
        sb.append("============================================\n");
        sb.append("Ticket N°: ").append(ticket.getCorrelativo()).append("\n");
        sb.append("Fecha: ").append(ticket.getFechaHora().format(
            java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))).append("\n");
        sb.append("Cajero: ").append(TokenManager.getUsuario(token).getUsuario()).append("\n");
        galax.model.entities.Cliente clienteTicket = ClienteDAO.buscarPorId(venta.getIdCliente());
        if (clienteTicket != null) {
            sb.append("Cliente: ").append(clienteTicket.getNombresApellidos()).append("\n");
            sb.append("DNI:     ").append(clienteTicket.getDni()).append("\n");
        }
        sb.append("--------------------------------------------\n");
        double totalBrutoTicket = 0;
        for (ItemVenta i : venta.getItems()) {
            totalBrutoTicket += i.getCantidad() * i.getPrecioUnitario();
            sb.append(String.format("%-22s %2d x %6.2f%n",
                truncar(i.getNombreProducto(), 22), i.getCantidad(), i.getPrecioUnitario()));
            if (i.getDescuento() > 0) {
                double ahorroLinea = i.getCantidad() * i.getPrecioUnitario() - i.getSubtotal();
                sb.append(String.format("   Desc: -%.0f%%   (- S/ %.2f)%n",
                    i.getDescuento(), ahorroLinea));
            }
            sb.append(String.format("                              S/ %7.2f%n", i.getSubtotal()));
        }
        sb.append("--------------------------------------------\n");
        double descuentoTicket = totalBrutoTicket - ticket.getTotalCobrado();
        if (descuentoTicket > 0.005) {
            sb.append(String.format("Subtotal                       S/ %7.2f%n", totalBrutoTicket));
            sb.append(String.format("Descuento                     -S/ %7.2f%n", descuentoTicket));
        }
        sb.append(String.format("TOTAL                          S/ %7.2f%n", ticket.getTotalCobrado()));
        sb.append("Método de pago: ").append(venta.getMetodoPago()).append("\n");
        if (ticket.getVuelto() > 0) {
            sb.append(String.format("Recibido: S/ %.2f   Vuelto: S/ %.2f%n",
                ticket.getMontoPagado(), ticket.getVuelto()));
        }
        sb.append("============================================\n");
        sb.append("       ¡Gracias por su compra!              \n");
        sb.append("============================================\n");

        JTextArea ta = new JTextArea(sb.toString());
        ta.setFont(GalaxTheme.FUENTE_TICKET);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_TICKET);
        ta.setMargin(new Insets(12, 16, 12, 16));

        // Mostrar vuelto en grande si aplica
        String tituloDialog = "Ticket emitido";
        if (ticket.getVuelto() > 0) {
            tituloDialog = String.format("VUELTO: S/ %.2f", ticket.getVuelto());
        }

        // Espejar a la pantalla del cliente (HU-18): "Gracias por su compra"
        // y, si aplica, el vuelto en grande.
        if (pantallaCliente != null) {
            try {
                pantallaCliente.mostrarCobroFinalizado(ticket.getTotalCobrado(), ticket.getVuelto());
            } catch (Exception ex) {
                System.err.println("[POSView] Pantalla del cliente no disponible: " + ex.getMessage());
            }
        }

        JOptionPane.showMessageDialog(this, new JScrollPane(ta), tituloDialog,
            JOptionPane.PLAIN_MESSAGE);
    }

    private String truncar(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    // --------------------------------------------------------------------
    //   Utilidades comunes
    // --------------------------------------------------------------------

    private void manejarResultadoYActualizar(VentaController.ResultadoOperacion r) {
        if (r.fueExitoso()) {
            mensaje(r.getMensaje(), true);
            refrescarTabla();
        } else {
            mensaje(r.getMensaje(), false);
        }
    }

    /**
     * Reacciona al cambio de la columna "Cant." en la tabla del ticket.
     * Valida el nuevo valor, llama al controller para aplicar el cambio
     * y refresca la tabla. Si el valor es inválido o hay stock insuficiente,
     * se restaura la cantidad anterior y se muestra el motivo en la barra
     * de mensajes.
     */
    private void cambiarCantidadItem(int fila, String texto) {
        int cantidadAnterior = ventaActiva.getItems().get(fila).getCantidad();
        int nueva;
        try {
            nueva = Integer.parseInt(texto.trim());
        } catch (NumberFormatException ex) {
            mensaje("Cantidad inválida. Use un número entero.", false);
            refrescarTabla();
            return;
        }
        VentaController.ResultadoOperacion r =
            VentaController.cambiarCantidadItem(token, ventaActiva, fila, nueva);
        if (r.fueExitoso()) {
            mensaje(r.getMensaje(), true);
            refrescarTabla();
        } else {
            // Revertir: la celda visual ya cambió, pero el modelo de
            // datos no se modificó. refrescarTabla devolverá la vista al
            // estado anterior.
            mensaje(r.getMensaje(), false);
            // Garantía adicional: asegurar que el objeto siga con el valor
            // anterior (algunos flujos de IllegalArgumentException podrían
            // dejarlo a medio aplicar).
            ventaActiva.getItems().get(fila).setCantidad(cantidadAnterior);
            ventaActiva.recalcularTotal();
            refrescarTabla();
        }
    }

    private void refrescarTabla() {
        modeloTabla.setRowCount(0);
        int idx = 1;
        double totalBruto = 0;
        for (ItemVenta i : ventaActiva.getItems()) {
            totalBruto += i.getCantidad() * i.getPrecioUnitario();
            modeloTabla.addRow(new Object[]{
                idx++,
                i.getNombreProducto(),
                i.getCantidad(),
                String.format("S/ %.2f", i.getPrecioUnitario()),
                (i.getDescuento() > 0) ? String.format("%.0f%%", i.getDescuento()) : "-",
                String.format("S/ %.2f", i.getSubtotal())
            });
        }
        labelTotal.setText(String.format("S/ %.2f", ventaActiva.getTotal()));

        // Monto descontado = total bruto (sin descuentos) − total neto.
        // Cuando hay descuento se muestra el ahorro en S/ (verde); si no,
        // se mantiene la nota neutra.
        double descuentoTotal = totalBruto - ventaActiva.getTotal();
        if (descuentoTotal > 0.005) {
            labelDescuento.setText(String.format("Descuento aplicado:  − S/ %.2f", descuentoTotal));
            labelDescuento.setForeground(GalaxTheme.EXITO);
        } else {
            labelDescuento.setText("Incluye descuentos aplicados");
            labelDescuento.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        }

        // Espejar a la pantalla del cliente (HU-18 esc.1): se muestra el
        // último ítem agregado al ticket o se vuelve al saludo si el ticket
        // quedó vacío (por ej. tras anular todos los ítems).
        if (pantallaCliente != null) {
            try {
                if (ventaActiva.getItems().isEmpty()) {
                    pantallaCliente.mostrarBienvenida();
                } else {
                    ItemVenta ultimo = ventaActiva.getItems().get(ventaActiva.getItems().size() - 1);
                    pantallaCliente.actualizar(
                        ultimo.getNombreProducto(),
                        ultimo.getPrecioUnitario(),
                        ventaActiva.getTotal());
                }
            } catch (Exception ex) {
                // HU-18 esc.3: si la pantalla falla, no afectamos al POS
                System.err.println("[POSView] Pantalla del cliente no disponible: " + ex.getMessage());
            }
        }
    }

    /**
     * Muestra un mensaje en la barra inferior con color verde (éxito) o rojo (error).
     * Usa un punto coloreado como prefijo para que el estado sea legible aun
     * con visión periférica, sin saturar la barra completa de color.
     */
    private void mensaje(String texto, boolean exito) {
        String color = exito
            ? String.format("#%02x%02x%02x",
                GalaxTheme.EXITO.getRed(), GalaxTheme.EXITO.getGreen(), GalaxTheme.EXITO.getBlue())
            : String.format("#%02x%02x%02x",
                GalaxTheme.ACCION_CRITICA.getRed(), GalaxTheme.ACCION_CRITICA.getGreen(),
                GalaxTheme.ACCION_CRITICA.getBlue());
        labelMensaje.setText("<html><span style='color:" + color + "; font-size:14px;'>●</span> "
            + escapeHtml(texto) + "</html>");
        labelMensaje.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /**
     * HU-09: cierre de sesión con verificación de venta activa.
     */
    private void intentarCerrarSesion() {
        if (!ventaActiva.getItems().isEmpty()) {
            // HU-09 esc.2
            JOptionPane.showMessageDialog(this,
                "Hay una venta en curso. Finalice o cancele la venta antes de cerrar sesión.",
                "Venta activa", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int op = JOptionPane.showConfirmDialog(this,
            "¿Está seguro de cerrar sesión?", "Cerrar sesión",
            JOptionPane.YES_NO_OPTION);
        if (op == JOptionPane.YES_OPTION) {
            AuthController.cerrarSesion(token);
            // Cerrar también la pantalla del cliente para no dejar ventanas huérfanas
            if (pantallaCliente != null) {
                try { pantallaCliente.dispose(); } catch (Exception ignored) {}
            }
            new LoginView().setVisible(true);
            dispose();
        }
    }
}

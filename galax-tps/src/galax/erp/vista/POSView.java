package galax.erp.vista;

import galax.erp.controlador.CajaController;
import galax.erp.controlador.ClienteController;
import galax.erp.controlador.ConsultaIdentidadController;
import galax.erp.controlador.FacturacionController;
import galax.erp.controlador.DevolucionController;
import galax.erp.controlador.FidelizacionController;
import galax.erp.controlador.PromocionController;
import galax.erp.controlador.VentaController;
import galax.erp.dominio.*;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * POSView (ERP) — Punto de venta del cajero reconectado a PostgreSQL.
 *
 * Cambios respecto al TPS / versión previa (M1-POS):
 *   - Cobro ACID (BigDecimal) vía VentaController; Venta es solo la cabecera.
 *   - Panel CLIENTE fijo arriba: campo DNI (Enter) con nombre y puntos; el cobro
 *     exige DNI o permite marcar la venta como "cliente ocasional" (sin puntos).
 *   - Fidelización (RF-VEN-01): F7 canjea puntos como descuento; al cobrar, los
 *     puntos se acumulan automáticamente (lo resuelve VentaController).
 *   - Tabla con columna "Cant. desc."; selección MÚLTIPLE para "Borrar producto".
 *   - Búsqueda manual EN VIVO; comprobante (ComprobanteTicket) tras el cobro.
 *   - Sin descuento manual del cajero: los descuentos vienen de promos o canje.
 */
public class POSView extends JFrame {

    private final String token;
    private final Usuario cajero;

    private Venta ventaActiva;
    private final List<ItemVenta> items = new ArrayList<>();

    private JTextField campoEscaneo;
    private JTable tablaItems;
    private DefaultTableModel modeloTabla;
    private JLabel labelTotal;
    private JLabel labelDescuento;
    private JLabel labelMensaje;
    private JLabel labelHora;

    // Panel CLIENTE (DNI fijo arriba, espejo del mockup)
    private JTextField campoDni;
    private JLabel labelClienteNombre;
    private JLabel labelClientePuntos;
    private Cliente clienteActual = null;

    // Canje de puntos pendiente de aplicar al cobro (RF-VEN-01)
    private int puntosCanjeados = 0;
    private BigDecimal descuentoPuntos = BigDecimal.ZERO;

    // Lote FEFO previsto por producto (perecibles), para la sublínea informativa de la tabla
    private final java.util.Map<Integer, String> loteFEFOInfo = new java.util.HashMap<>();
    // Promos aplicadas al ticket (id_promocion → nombre), recalculadas en cada refresco
    private java.util.Map<Integer, String> promoNombres = new java.util.HashMap<>();

    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    public POSView(String token) {
        this.token  = token;
        this.cajero = GestorSesion.getUsuario(token);
        this.ventaActiva = nuevaVenta();

        setTitle("GALAX ERP — Punto de Venta");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(1080, 680));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { intentarCerrarSesion(); }
        });

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout(18, 0));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));

        // Tabla de ítems (columna Cant. editable)
        modeloTabla = new DefaultTableModel(
            new Object[]{"#", "Producto", "Cant.", "P.Unit.", "Desc%", "Cant. desc.", "Subtotal"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 2; }
        };
        tablaItems = new JTable(modeloTabla);
        estilizarTabla();

        modeloTabla.addTableModelListener(new javax.swing.event.TableModelListener() {
            private boolean bloqueado = false;
            @Override public void tableChanged(javax.swing.event.TableModelEvent e) {
                if (bloqueado) return;
                if (e.getType() != javax.swing.event.TableModelEvent.UPDATE || e.getColumn() != 2) return;
                int fila = e.getFirstRow();
                if (fila < 0 || fila >= items.size()) return;
                Object val = modeloTabla.getValueAt(fila, 2);
                bloqueado = true;
                try {
                    cambiarCantidadItem(fila, val == null ? "" : val.toString().trim());
                } finally { bloqueado = false; }
            }
        });

        JScrollPane scroll = new JScrollPane(tablaItems);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel panelTicket = new JPanel(new BorderLayout());
        panelTicket.setBackground(GalaxTheme.FONDO_PANEL);
        panelTicket.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));

        JPanel headerTicket = new JPanel(new BorderLayout());
        headerTicket.setBackground(GalaxTheme.FONDO_PANEL);
        headerTicket.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(12, 18, 12, 18)));

        JLabel lblTicket = new JLabel("Ticket de venta en curso");
        lblTicket.setFont(GalaxTheme.FUENTE_SUBTITULO);
        lblTicket.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JLabel lblHint = new JLabel("Escanee o use F4 para agregar productos");
        lblHint.setFont(GalaxTheme.FUENTE_CAPTION);
        lblHint.setForeground(GalaxTheme.TEXTO_TERCIARIO);

        headerTicket.add(lblTicket, BorderLayout.WEST);
        headerTicket.add(lblHint, BorderLayout.EAST);
        panelTicket.add(headerTicket, BorderLayout.NORTH);
        panelTicket.add(scroll, BorderLayout.CENTER);
        panelTicket.add(construirPanelTotal(), BorderLayout.SOUTH);

        cuerpo.add(panelTicket, BorderLayout.CENTER);
        cuerpo.add(construirPanelAcciones(), BorderLayout.EAST);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  Listo");
        labelMensaje.setFont(GalaxTheme.FUENTE_BODY);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        SwingUtilities.invokeLater(() -> {
            campoEscaneo.requestFocusInWindow();
            iniciarReloj();
        });
    }

    // ── Construcción de UI ──────────────────────────────────────────────────
    private JPanel construirEncabezado() {
        JPanel cont = new JPanel(new BorderLayout());
        cont.setBackground(GalaxTheme.FONDO_PANEL);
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
        JLabel sub = new JLabel("Punto de Venta");
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(logo); left.add(sub);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 16, 0));
        right.setOpaque(false);
        JLabel lblCajero = new JLabel("Cajero: " + cajero.getUsuario());
        lblCajero.setFont(GalaxTheme.FUENTE_BODY);
        lblCajero.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        labelHora = new JLabel("");
        labelHora.setFont(GalaxTheme.FUENTE_BODY);
        labelHora.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JButton btnSalir = GalaxTheme.botonGhost("Cerrar sesión");
        btnSalir.addActionListener(e -> intentarCerrarSesion());
        right.add(lblCajero);
        right.add(new JLabel("·") {{ setForeground(GalaxTheme.TEXTO_TERCIARIO); }});
        right.add(labelHora);
        right.add(Box.createHorizontalStrut(8));
        right.add(btnSalir);

        header.add(left, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        cont.add(acento, BorderLayout.NORTH);
        cont.add(header, BorderLayout.CENTER);
        return cont;
    }

    private JPanel construirPanelTotal() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(GalaxTheme.FONDO_ALTERNO);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(18, 24, 18, 28)));

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel cap = new JLabel("TOTAL A COBRAR");
        cap.setFont(GalaxTheme.FUENTE_CAPTION);
        cap.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        cap.setAlignmentX(Component.LEFT_ALIGNMENT);
        labelDescuento = new JLabel("Sin descuentos aplicados");
        labelDescuento.setFont(GalaxTheme.FUENTE_CAPTION);
        labelDescuento.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        labelDescuento.setAlignmentX(Component.LEFT_ALIGNMENT);
        izq.add(cap); izq.add(labelDescuento);

        labelTotal = new JLabel("S/ 0.00");
        labelTotal.setFont(GalaxTheme.FUENTE_MONTO);
        labelTotal.setForeground(GalaxTheme.ACCION_PRIMARIA);

        p.add(izq, BorderLayout.WEST);
        p.add(labelTotal, BorderLayout.EAST);
        return p;
    }

    private JComponent construirPanelAcciones() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GalaxTheme.FONDO_PANEL);
        panel.setBorder(new EmptyBorder(18, 18, 18, 18));

        // ── Cliente (DNI fijo arriba) ──
        panel.add(seccionHeader("Cliente"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        campoDni = new JTextField();
        GalaxTheme.estilizarCampo(campoDni);
        campoDni.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoDni.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoDni.putClientProperty("JTextField.placeholderText", "DNI (8 dígitos) + Enter");
        campoDni.addActionListener(e -> resolverCliente());
        panel.add(campoDni);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        labelClienteNombre = new JLabel("Sin cliente asociado");
        labelClienteNombre.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        labelClienteNombre.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        labelClienteNombre.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(labelClienteNombre);
        labelClientePuntos = new JLabel(" ");
        labelClientePuntos.setFont(GalaxTheme.FUENTE_CAPTION);
        labelClientePuntos.setForeground(GalaxTheme.ACENTO_DORADO);
        labelClientePuntos.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(labelClientePuntos);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnCanjear = botonAccion("F7  Canjear puntos", "gift", AMBAR_TEXTO, AMBAR_BORDE);
        btnCanjear.addActionListener(e -> abrirCanje());
        panel.add(btnCanjear);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Escaneo ──
        panel.add(seccionHeader("Escaneo"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        campoEscaneo = new JTextField();
        GalaxTheme.estilizarCampo(campoEscaneo);
        campoEscaneo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        campoEscaneo.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        campoEscaneo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoEscaneo.putClientProperty("JTextField.placeholderText", "Código de barras…");
        campoEscaneo.addActionListener(e -> procesarEscaneo());
        panel.add(campoEscaneo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnEscanear = GalaxTheme.botonPrimario("Escanear (Enter)");
        btnEscanear.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnEscanear.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnEscanear.addActionListener(e -> procesarEscaneo());
        panel.add(btnEscanear);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Modificar ticket ──
        panel.add(seccionHeader("Modificar ticket  [F4 Buscar · F3 Borrar]"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnBuscar = botonAccion("F4  Búsqueda manual", "search");
        btnBuscar.addActionListener(e -> abrirBusquedaManual());
        panel.add(btnBuscar);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnBorrar = botonAccion("F3  Borrar producto", "trash",
            GalaxTheme.ACCION_CRITICA, CRITICO_BORDE);
        btnBorrar.addActionListener(e -> borrarProductos());
        panel.add(btnBorrar);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Cobro ──
        panel.add(seccionHeader("Cobro"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnEfectivo = GalaxTheme.botonPrimario("F9  Cobrar en Efectivo");
        btnEfectivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnEfectivo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        btnEfectivo.addActionListener(e -> cobrarEfectivo());
        panel.add(btnEfectivo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnDigital = botonAccion("F2  Cobrar Yape / Plin", "smartphone",
            GalaxTheme.ACCION_PRIMARIA, GalaxTheme.ACCION_PRIMARIA);
        btnDigital.addActionListener(e -> cobrarDigital());
        panel.add(btnDigital);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Otras opciones ──
        panel.add(seccionHeader("Otras opciones"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnCierre = botonAccion("Cierre de caja", "lock");
        btnCierre.addActionListener(e -> new CierreCajaView(token).setVisible(true));
        panel.add(btnCierre);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnDevoluciones = botonAccion("Devoluciones", "devolver");
        btnDevoluciones.addActionListener(e -> new DevolucionesView(token).setVisible(true));
        panel.add(btnDevoluciones);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnReimprimir = botonAccion("Reimprimir ticket", "printer");
        btnReimprimir.addActionListener(e -> new ReimpresionView(token).setVisible(true));
        panel.add(btnReimprimir);

        JScrollPane scroll = new JScrollPane(panel,
            JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        scroll.getViewport().setBackground(GalaxTheme.FONDO_PANEL);
        scroll.setPreferredSize(new Dimension(360, 0));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    // ── Cliente y fidelización ──────────────────────────────────────────────
    /** Resuelve el DNI escrito: asocia al cliente (con puntos) u ofrece registrarlo. */
    private void resolverCliente() {
        String dni = campoDni.getText().trim();
        if (dni.isEmpty()) return;
        if (!dni.matches("\\d{8}")) { mostrarMensajeError("El DNI debe tener 8 dígitos."); return; }

        ClienteController.ResultadoCliente rc = ClienteController.buscarPorDni(token, dni);
        if (rc.fueExitoso()) {
            setClienteActual((Cliente) rc.getDato());
            mostrarMensajeExito("Cliente: " + clienteActual.getNombresApellidos());
            refrescarTabla();
            campoEscaneo.requestFocusInWindow();
            return;
        }
        // No registrado: intentar traer el nombre de RENIEC (en segundo plano, sin
        // congelar la caja) y ofrecer el alta con el nombre ya sugerido.
        new SwingWorker<ConsultaIdentidadController.Resultado, Void>() {
            @Override protected ConsultaIdentidadController.Resultado doInBackground() {
                return ConsultaIdentidadController.consultarDni(token, dni);
            }
            @Override protected void done() {
                String sugerido = "";
                try {
                    ConsultaIdentidadController.Resultado r = get();
                    if (r.ok) sugerido = r.nombreCompleto;
                } catch (Exception ignore) { /* sin RENIEC: alta manual */ }
                ofrecerAltaCliente(dni, sugerido);
            }
        }.execute();
    }

    /** Ofrece registrar el cliente del DNI, con el nombre de RENIEC precargado si se obtuvo. */
    private void ofrecerAltaCliente(String dni, String nombreSugerido) {
        int op = JOptionPane.showConfirmDialog(this,
            "DNI no registrado. ¿Registrar al cliente ahora?", "Nuevo cliente", JOptionPane.YES_NO_OPTION);
        if (op == JOptionPane.YES_OPTION) {
            String nombre = (String) JOptionPane.showInputDialog(this, "Nombre completo del cliente:",
                "Nuevo cliente", JOptionPane.PLAIN_MESSAGE, null, null, nombreSugerido);
            if (nombre != null && !nombre.isBlank()) {
                ClienteController.ResultadoCliente rn = ClienteController.crear(token, dni, nombre.trim());
                if (rn.fueExitoso()) {
                    setClienteActual((Cliente) rn.getDato());
                    mostrarMensajeExito("Cliente registrado y asociado.");
                } else mostrarMensajeError(rn.getMensaje());
            }
        }
        refrescarTabla();
        campoEscaneo.requestFocusInWindow();
    }

    /** Fija (o limpia, con null) el cliente de la venta; reinicia el canje pendiente. */
    private void setClienteActual(Cliente c) {
        clienteActual = c;
        puntosCanjeados = 0;
        descuentoPuntos = BigDecimal.ZERO;
        if (c != null) {
            ventaActiva.setIdCliente(c.getId());
            campoDni.setText(c.getDni() != null ? c.getDni() : "");
            labelClienteNombre.setText(c.getNombresApellidos());
            labelClientePuntos.setText("Puntos: " + c.getSaldoPuntos());
        } else {
            ventaActiva.setIdCliente(null);
            campoDni.setText("");
            labelClienteNombre.setText("Sin cliente asociado");
            labelClientePuntos.setText(" ");
        }
    }

    /** Abre el canje de puntos (F7): valida cliente, saldo mínimo y ticket no vacío. */
    private void abrirCanje() {
        if (clienteActual == null) { mostrarMensajeError("Asocie un cliente (DNI) para canjear puntos."); return; }
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        FidelizacionController.Config cfg = FidelizacionController.obtener(token);
        if (clienteActual.getSaldoPuntos() < cfg.canjeMinimo) {
            mostrarMensajeError("Saldo insuficiente para canjear (mínimo " + cfg.canjeMinimo + " pts).");
            return;
        }
        BigDecimal totalBruto = VentaController.calcularTotal(items);
        CanjePuntosDialog d = new CanjePuntosDialog(this, clienteActual, totalBruto, cfg);
        d.setVisible(true);
        if (d.seAplico()) {
            puntosCanjeados = d.getPuntosCanjeados();
            descuentoPuntos = d.getDescuento();
            refrescarTabla();
            mostrarMensajeExito(String.format("Canje aplicado: -S/ %.2f (%d pts).",
                descuentoPuntos, puntosCanjeados));
        }
        campoEscaneo.requestFocusInWindow();
    }

    /**
     * Garantiza "DNI en cada venta": si no hay cliente, intenta resolver el DNI escrito;
     * si aún no hay, ofrece ingresarlo o marcar la venta como cliente ocasional (sin
     * puntos). Devuelve false si el cobro debe abortarse.
     */
    private boolean asegurarClienteParaCobro() {
        if (clienteActual != null) return true;
        if (!campoDni.getText().trim().isEmpty()) {
            resolverCliente();
            if (clienteActual != null) return true;
        }
        Object[] opciones = {"Ingresar DNI", "Cliente ocasional"};
        int op = JOptionPane.showOptionDialog(this,
            "La venta no tiene cliente.\nIngrese el DNI para acumular puntos, o continúe como cliente ocasional.",
            "DNI del cliente", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
        if (op == 1) {                 // Cliente ocasional → venta sin cliente
            ventaActiva.setIdCliente(null);
            return true;
        }
        campoDni.requestFocusInWindow(); // Ingresar DNI (o cerró el diálogo) → abortar
        return false;
    }

    // ── Lógica de POS ───────────────────────────────────────────────────────
    private void procesarEscaneo() {
        String codigo = campoEscaneo.getText().trim();
        campoEscaneo.setText("");
        if (codigo.isEmpty()) return;
        VentaController.ResultadoOperacion r = VentaController.escanearProducto(token, ventaActiva, items, codigo);
        if (r.fueExitoso()) {
            recordarLoteFEFO(r.getDato());
            refrescarTabla();
            mostrarMensajeExito(r.getMensaje());
        } else if (r.getEstado() == VentaController.ResultadoOperacion.Estado.BLOQUEO_FEFO) {
            mostrarBloqueoFEFO((VentaController.InfoBloqueoFEFO) r.getDato());
        } else {
            mostrarMensajeError(r.getMensaje());
        }
        campoEscaneo.requestFocusInWindow();
    }

    private void abrirBusquedaManual() {
        List<Producto> productos = VentaController.listarProductosActivos(token);
        if (productos.isEmpty()) { mostrarMensajeError("No hay productos para buscar."); return; }
        BusquedaProductoDialog d = new BusquedaProductoDialog(this, productos);
        d.setVisible(true);
        Producto p = d.getSeleccionado();
        if (p == null) { campoEscaneo.requestFocusInWindow(); return; }
        VentaController.ResultadoOperacion r = VentaController.agregarProductoManual(token, items, p.getId(), 1);
        if (r.fueExitoso()) { recordarLoteFEFO(r.getDato()); refrescarTabla(); mostrarMensajeExito(r.getMensaje()); }
        else if (r.getEstado() == VentaController.ResultadoOperacion.Estado.BLOQUEO_FEFO)
            mostrarBloqueoFEFO((VentaController.InfoBloqueoFEFO) r.getDato());
        else mostrarMensajeError(r.getMensaje());
        campoEscaneo.requestFocusInWindow();
    }

    /** Borra los productos SELECCIONADOS (uno o varios). Sin selección, cancela la venta. */
    private void borrarProductos() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket ya está vacío."); return; }
        int[] filas = tablaItems.getSelectedRows();
        if (filas.length == 0) {
            int confirm = JOptionPane.showConfirmDialog(this,
                "No hay productos seleccionados. ¿Cancelar toda la venta?",
                "Cancelar venta", JOptionPane.YES_NO_OPTION);
            if (confirm != JOptionPane.YES_OPTION) return;
            VentaController.ResultadoOperacion r = VentaController.eliminarProductos(token, items, null);
            if (r.fueExitoso()) {
                ventaActiva = nuevaVenta();
                setClienteActual(null);
                refrescarTabla();
                mostrarMensajeExito(r.getMensaje());
            }
            return;
        }
        String msg = filas.length == 1
            ? "¿Borrar el producto seleccionado?"
            : "¿Borrar los " + filas.length + " productos seleccionados?";
        int confirm = JOptionPane.showConfirmDialog(this, msg, "Confirmar", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        VentaController.ResultadoOperacion r = VentaController.eliminarProductos(token, items, filas);
        if (r.fueExitoso()) { refrescarTabla(); mostrarMensajeExito(r.getMensaje()); }
    }

    private void cobrarEfectivo() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        if (!asegurarClienteParaCobro()) return;
        BigDecimal total = VentaController.calcularTotal(items).subtract(descuentoPuntos).max(BigDecimal.ZERO);
        String val = JOptionPane.showInputDialog(this,
            String.format("Total a cobrar: S/ %.2f\nMonto recibido del cliente:", total));
        if (val == null) return;
        try {
            BigDecimal monto = new BigDecimal(val.trim().replace(",", "."));
            VentaController.ResultadoOperacion r = VentaController.cobrarEfectivo(
                token, ventaActiva, items, monto, puntosCanjeados, descuentoPuntos);
            if (r.fueExitoso()) {
                emitirComprobante((VentaController.ResultadoCobro) r.getDato());
            } else {
                mostrarMensajeError(r.getMensaje());
            }
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Ingrese un monto numérico válido.");
        }
    }

    private void cobrarDigital() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        if (!asegurarClienteParaCobro()) return;
        BigDecimal total = VentaController.calcularTotal(items).subtract(descuentoPuntos).max(BigDecimal.ZERO);
        String[] opciones = {"Yape", "Plin"};
        int sel = JOptionPane.showOptionDialog(this,
            String.format("Total: S/ %.2f\nConfirme el método de pago digital:", total),
            "Pago digital", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
        if (sel < 0) return;
        String metodo = sel == 0 ? Venta.PAGO_YAPE : Venta.PAGO_PLIN;
        VentaController.ResultadoOperacion r = VentaController.cobrarDigital(
            token, ventaActiva, items, metodo, puntosCanjeados, descuentoPuntos);
        if (r.fueExitoso()) {
            emitirComprobante((VentaController.ResultadoCobro) r.getDato());
        } else {
            mostrarMensajeError(r.getMensaje());
        }
    }

    /** Muestra el comprobante (con fidelización si hubo cliente) y reinicia el ticket. */
    private void emitirComprobante(VentaController.ResultadoCobro rc) {
        List<ItemVenta> copia = new ArrayList<>(items);
        Cliente cli = clienteActual;
        Venta vendida = ventaActiva;
        ComprobanteTicket.Puntos pts = (cli == null) ? null
            : new ComprobanteTicket.Puntos(rc.puntosGanados, rc.puntosCanjeados, rc.descuentoCanje, rc.saldoFinal);
        ComprobanteTicket.mostrar(this, rc.ticket, vendida, cli, copia, pts);
        reiniciarTicket();
        // Boleta electrónica ante SUNAT (Nubefact o simulación): en segundo plano, para
        // no congelar la caja. La venta ya está cobrada; si falla, queda reintentable.
        emitirBoletaElectronica(vendida, copia, cli);
    }

    /** Emite la boleta electrónica de la venta recién cobrada y avisa en la barra de estado. */
    private void emitirBoletaElectronica(Venta venta, List<ItemVenta> items, Cliente cli) {
        new SwingWorker<FacturacionController.Resultado, Void>() {
            @Override protected FacturacionController.Resultado doInBackground() {
                return FacturacionController.emitirBoleta(token, venta, items, cli);
            }
            @Override protected void done() {
                try {
                    FacturacionController.Resultado r = get();
                    if (r.ok) mostrarMensajeExito(r.mensaje);
                    else      mostrarMensajeError(r.mensaje);
                } catch (Exception ignore) { /* la venta ya quedó cobrada */ }
            }
        }.execute();
    }

    // ── Helpers de UI ───────────────────────────────────────────────────────
    private void refrescarTabla() {
        // Promociones automáticas (RF-VEN-02): se recalculan en vivo porque dependen
        // de las cantidades del ticket; fijan el descuento por línea y marcan la promo.
        promoNombres = PromocionController.aplicarVigentes(token, items);
        modeloTabla.setRowCount(0);
        for (int i = 0; i < items.size(); i++) {
            ItemVenta it = items.get(i);
            BigDecimal bruto = it.getPrecioUnitario().multiply(BigDecimal.valueOf(it.getCantidad()));
            BigDecimal sub = VentaController.subtotal(it);
            BigDecimal descMonto = bruto.subtract(sub);
            modeloTabla.addRow(new Object[]{
                i + 1,
                nombreConLote(it),
                it.getCantidad(),
                String.format("S/ %.2f", it.getPrecioUnitario()),
                it.getDescuento().compareTo(BigDecimal.ZERO) == 0
                    ? "—" : it.getDescuento().toPlainString() + "%",
                descMonto.signum() == 0 ? "—" : String.format("S/ %.2f", descMonto),
                String.format("S/ %.2f", sub)
            });
        }
        BigDecimal totalItems = VentaController.calcularTotal(items);
        // Si el canje quedó por encima del total (por cambios del ticket), se cancela.
        if (descuentoPuntos.signum() > 0 && descuentoPuntos.compareTo(totalItems) > 0) {
            descuentoPuntos = BigDecimal.ZERO;
            puntosCanjeados = 0;
            mostrarMensajeError("El canje superaba el nuevo total: se canceló.");
        }
        BigDecimal total = totalItems.subtract(descuentoPuntos).max(BigDecimal.ZERO);
        labelTotal.setText(String.format("S/ %.2f", total));

        // Nota de ahorro (descuentos por línea/promo + canje de puntos)
        BigDecimal brutoSinDesc = items.stream()
            .map(i -> i.getPrecioUnitario().multiply(BigDecimal.valueOf(i.getCantidad())))
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal ahorro = brutoSinDesc.subtract(total);
        if (ahorro.signum() > 0) {
            String txt = String.format("Ahorro total: S/ %.2f", ahorro);
            if (descuentoPuntos.signum() > 0) txt += String.format("  (canje -S/ %.2f)", descuentoPuntos);
            labelDescuento.setText(txt);
            labelDescuento.setForeground(new Color(0x2E7D32));
        } else {
            labelDescuento.setText("Sin descuentos aplicados");
            labelDescuento.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        }
    }

    private void cambiarCantidadItem(int fila, String texto) {
        try {
            int nuevaCant = Integer.parseInt(texto);
            VentaController.ResultadoOperacion r = VentaController.cambiarCantidadItem(token, items, fila, nuevaCant);
            if (r.fueExitoso()) {
                refrescarTabla();
                mostrarMensajeExito(r.getMensaje());
            } else {
                mostrarMensajeError(r.getMensaje());
                if (fila < items.size())
                    modeloTabla.setValueAt(items.get(fila).getCantidad(), fila, 2);
            }
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Cantidad no válida.");
            if (fila < items.size())
                modeloTabla.setValueAt(items.get(fila).getCantidad(), fila, 2);
        }
    }

    private void reiniciarTicket() {
        items.clear();
        ventaActiva = nuevaVenta();
        puntosCanjeados = 0;
        descuentoPuntos = BigDecimal.ZERO;
        loteFEFOInfo.clear();
        setClienteActual(null);
        refrescarTabla();
        mostrarMensajeExito("Listo para la siguiente venta.");
        campoEscaneo.requestFocusInWindow();
    }

    private void intentarCerrarSesion() {
        if (!items.isEmpty()) {
            int confirm = JOptionPane.showConfirmDialog(this,
                "Hay productos en el ticket. ¿Cerrar sesión de todas formas?",
                "Cerrar sesión", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (confirm != JOptionPane.YES_OPTION) return;
        }
        GestorSesion.cerrarSesion(token);
        dispose();
        SwingUtilities.invokeLater(() -> new galax.erp.vista.LoginView().setVisible(true));
    }

    private Venta nuevaVenta() {
        Venta v = new Venta();
        v.setIdCajero(cajero.getId());
        return v;
    }

    private void estilizarTabla() {
        tablaItems.setFont(GalaxTheme.FUENTE_BODY);
        tablaItems.setRowHeight(40);
        tablaItems.setBackground(GalaxTheme.FONDO_PANEL);
        tablaItems.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tablaItems.setSelectionBackground(new Color(0xF3E5F5)); // lavanda suave sobre burgundy
        tablaItems.setGridColor(GalaxTheme.BORDE_SUTIL);
        tablaItems.setFocusable(false);
        tablaItems.setShowHorizontalLines(true);
        tablaItems.setShowVerticalLines(false);
        tablaItems.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        tablaItems.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tablaItems.getTableHeader().setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        tablaItems.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {36, 175, 55, 80, 60, 95, 85};
        for (int i = 0; i < anchos.length; i++)
            tablaItems.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
    }

    private JLabel seccionHeader(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(new Font("Segoe UI", Font.BOLD, 11));
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // Acentos de contexto del mockup (galax_pos_extendido.html): "Canjear puntos" en
    // ámbar y "Borrar producto" en rojo crítico llevan su propio texto + borde de color.
    private static final Color AMBAR_TEXTO   = new Color(0x85, 0x4F, 0x0B);
    private static final Color AMBAR_BORDE   = new Color(0xE8, 0xCF, 0x9A);
    private static final Color CRITICO_BORDE = new Color(0xE9, 0xB7, 0xB7);

    private JButton botonAccion(String texto, String icono) {
        return botonAccion(texto, icono, GalaxTheme.TEXTO_PRINCIPAL, GalaxTheme.BORDE);
    }

    private JButton botonAccion(String texto, String icono, Color colorTexto, Color colorBorde) {
        JButton b = GalaxTheme.botonSecundario(texto, colorTexto, colorBorde);
        b.setIcon(Iconos.icono(icono, 14, colorTexto));
        b.setIconTextGap(8);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        return b;
    }

    /** Guarda la descripción del lote FEFO previsto del producto recién agregado (perecibles). */
    private void recordarLoteFEFO(Object dato) {
        if (!(dato instanceof ItemVenta)) return;
        int idProd = ((ItemVenta) dato).getIdProducto();
        String info = VentaController.descripcionLoteFEFO(token, idProd);
        if (info != null) loteFEFOInfo.put(idProd, info);
    }

    /** Nombre del producto con una sublínea de lote FEFO (si aplica) para la celda de la tabla. */
    private String nombreConLote(ItemVenta it) {
        String lote = loteFEFOInfo.get(it.getIdProducto());
        String promo = (it.getIdPromocion() != null) ? promoNombres.get(it.getIdPromocion()) : null;
        if (lote == null && promo == null) return it.getNombreProducto();
        StringBuilder sb = new StringBuilder("<html>").append(esc(it.getNombreProducto()));
        if (promo != null)
            sb.append("<br><span style='color:#1F6B3B;font-size:9px;'>Promo: ").append(esc(promo)).append("</span>");
        if (lote != null)
            sb.append("<br><span style='color:#6C757D;font-size:9px;'>").append(lote).append("</span>");
        return sb.append("</html>").toString();
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Aviso de venta bloqueada por lote vencido (espejo pos_bloqueo_fefo). */
    private void mostrarBloqueoFEFO(VentaController.InfoBloqueoFEFO info) {
        String fecha = info.fechaVencimiento != null
            ? info.fechaVencimiento.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "—";
        String msg = "<html><body style='width:330px;font-family:Segoe UI;'>"
            + "<b>No se puede vender: lote vencido.</b><br><br>"
            + "Producto: <b>" + info.nombreProducto + "</b><br>"
            + "Lote " + info.numeroLoteVencido + " &middot; venci&oacute; el " + fecha + "<br><br>"
            + "Stock total: " + info.stockTotal + " u &nbsp;&middot;&nbsp; en vencidos: " + info.enVencidos
            + " u &nbsp;&middot;&nbsp; vendible (FEFO): <b>" + info.vendible + " u</b><br><br>"
            + "Por la regla FEFO y seguridad alimentaria no se puede vender un lote vencido. "
            + "Avisa al encargado de inventario para darlo de baja (Inventario &rsaquo; Bajas)."
            + "</body></html>";
        JOptionPane.showMessageDialog(this, msg, "Venta bloqueada · lote vencido", JOptionPane.ERROR_MESSAGE);
        mostrarMensajeError("Venta bloqueada: " + info.nombreProducto + " solo tiene lotes vencidos.");
    }

    private void mostrarMensajeExito(String msg) {
        galax.erp.vista.componentes.Componentes.mensaje(labelMensaje, "check", msg, new Color(0x2E7D32));
    }

    private void mostrarMensajeError(String msg) {
        galax.erp.vista.componentes.Componentes.mensaje(labelMensaje, "x", msg, new Color(0xC62828));
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "digital");
        am.put("digital", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { cobrarDigital(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "borrar");
        am.put("borrar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { borrarProductos(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "buscar");
        am.put("buscar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { abrirBusquedaManual(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "foco");
        am.put("foco", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) {
            campoEscaneo.requestFocusInWindow(); campoEscaneo.selectAll(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F7, 0), "canje");
        am.put("canje", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { abrirCanje(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "efectivo");
        am.put("efectivo", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { cobrarEfectivo(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "limpiar");
        am.put("limpiar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) {
            campoEscaneo.setText(""); campoEscaneo.requestFocusInWindow(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_L, InputEvent.CTRL_DOWN_MASK), "cerrar");
        am.put("cerrar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { intentarCerrarSesion(); } });
    }

    private void iniciarReloj() {
        new Timer(1000, e -> {
            if (!isDisplayable()) { ((Timer) e.getSource()).stop(); return; }
            labelHora.setText(java.time.LocalTime.now().format(FMT_HORA));
        }).start();
    }
}

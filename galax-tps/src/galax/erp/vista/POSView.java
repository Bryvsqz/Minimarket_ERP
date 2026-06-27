package galax.erp.vista;

import galax.erp.controlador.CajaController;
import galax.erp.controlador.ClienteController;
import galax.erp.controlador.DevolucionController;
import galax.erp.controlador.VentaController;
import galax.erp.dominio.*;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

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
 * Cambios respecto al TPS:
 *   - Usa ERP VentaController (BigDecimal, cobro ACID en un solo commit).
 *   - Gestiona List<ItemVenta> en memoria; Venta es solo la cabecera.
 *   - Acceso a CierreCajaView, DevolucionesView, ReimpresionView desde el POS.
 *   - Botón "Asociar cliente" (DNI → saldo puntos se muestra, asocia a la venta).
 *   - GestorSesion en lugar del TokenManager del TPS.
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
    private JLabel labelClienteAsociado;

    // Cliente asociado a la venta actual (opcional)
    private Cliente clienteActual = null;

    private static final DateTimeFormatter FMT_HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    public POSView(String token) {
        this.token  = token;
        this.cajero = GestorSesion.getUsuario(token);
        this.ventaActiva = nuevaVenta();

        setTitle("GALAX ERP — Punto de Venta");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setSize(1180, 720);
        setMinimumSize(new Dimension(1080, 660));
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
            new Object[]{"#", "Producto", "Cant.", "P.Unit.", "Desc%", "Subtotal"}, 0) {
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

        labelClienteAsociado = new JLabel("Sin cliente asociado");
        labelClienteAsociado.setFont(GalaxTheme.FUENTE_CAPTION);
        labelClienteAsociado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        headerTicket.add(lblTicket, BorderLayout.WEST);
        headerTicket.add(labelClienteAsociado, BorderLayout.EAST);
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

    private JPanel construirPanelAcciones() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GalaxTheme.FONDO_PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 18, 18, 18)));
        panel.setPreferredSize(new Dimension(340, 0));

        // ── Escaneo ──
        panel.add(seccionHeader("Escaneo"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        campoEscaneo = new JTextField();
        GalaxTheme.estilizarCampo(campoEscaneo);
        campoEscaneo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        campoEscaneo.setFont(new Font("Segoe UI", Font.PLAIN, 16));
        campoEscaneo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoEscaneo.addActionListener(e -> procesarEscaneo());
        panel.add(campoEscaneo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnEscanear = GalaxTheme.botonPrimario("Escanear (Enter)");
        btnEscanear.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnEscanear.addActionListener(e -> procesarEscaneo());
        panel.add(btnEscanear);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Acciones del ticket ──
        panel.add(seccionHeader("Ticket  [F3 Anular · F4 Buscar · F6 Desc.]"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnBuscar = botonAccion("F4  Búsqueda manual");
        btnBuscar.addActionListener(e -> abrirBusquedaManual());
        panel.add(btnBuscar);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnDescuento = botonAccion("F6  Aplicar descuento");
        btnDescuento.addActionListener(e -> abrirDescuento());
        panel.add(btnDescuento);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnAnular = botonAccion("F3  Anular ítem / cancelar");
        btnAnular.addActionListener(e -> abrirAnular());
        panel.add(btnAnular);

        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnCliente = botonAccion("Asociar cliente (DNI)");
        btnCliente.addActionListener(e -> asociarCliente());
        panel.add(btnCliente);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Cobro ──
        panel.add(seccionHeader("Cobro"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnEfectivo = GalaxTheme.botonPrimario("F9  Cobrar en Efectivo");
        btnEfectivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnEfectivo.addActionListener(e -> cobrarEfectivo());
        panel.add(btnEfectivo);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnDigital = botonAccion("F2  Cobrar Yape / Plin");
        btnDigital.addActionListener(e -> cobrarDigital());
        panel.add(btnDigital);

        panel.add(Box.createRigidArea(new Dimension(0, 20)));

        // ── Otras opciones ──
        panel.add(seccionHeader("Otras opciones"));
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        JButton btnCierre = botonAccion("Cierre de caja");
        btnCierre.addActionListener(e -> new CierreCajaView(token).setVisible(true));
        panel.add(btnCierre);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnDevoluciones = botonAccion("Devoluciones");
        btnDevoluciones.addActionListener(e -> new DevolucionesView(token).setVisible(true));
        panel.add(btnDevoluciones);
        panel.add(Box.createRigidArea(new Dimension(0, 6)));
        JButton btnReimprimir = botonAccion("Reimprimir ticket");
        btnReimprimir.addActionListener(e -> new ReimpresionView(token).setVisible(true));
        panel.add(btnReimprimir);

        return panel;
    }

    // ── Lógica de POS ───────────────────────────────────────────────────────
    private void procesarEscaneo() {
        String codigo = campoEscaneo.getText().trim();
        campoEscaneo.setText("");
        if (codigo.isEmpty()) return;
        VentaController.ResultadoOperacion r = VentaController.escanearProducto(token, ventaActiva, items, codigo);
        if (r.fueExitoso()) {
            refrescarTabla();
            mostrarMensajeExito(r.getMensaje());
        } else {
            mostrarMensajeError(r.getMensaje());
        }
        campoEscaneo.requestFocusInWindow();
    }

    private void abrirBusquedaManual() {
        String texto = JOptionPane.showInputDialog(this,
            "Ingrese parte del nombre del producto:", "Búsqueda manual", JOptionPane.PLAIN_MESSAGE);
        if (texto == null || texto.isBlank()) return;
        VentaController.ResultadoOperacion r = VentaController.buscarProductoManual(token, texto);
        if (!r.fueExitoso()) { mostrarMensajeError(r.getMensaje()); return; }

        @SuppressWarnings("unchecked")
        List<Producto> lista = (List<Producto>) r.getDato();
        String[] opciones = lista.stream()
            .map(p -> p.getNombre() + "  (S/ " + p.getPrecioVenta() + "  Stock:" + p.getStock() + ")")
            .toArray(String[]::new);
        int sel = JOptionPane.showOptionDialog(this, "Seleccione el producto:", "Búsqueda manual",
            JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, opciones, opciones[0]);
        if (sel < 0) return;
        Producto p = lista.get(sel);

        String cantStr = JOptionPane.showInputDialog(this, "Cantidad de " + p.getNombre() + ":", "1");
        if (cantStr == null) return;
        try {
            int cant = Integer.parseInt(cantStr.trim());
            VentaController.ResultadoOperacion r2 = VentaController.agregarProductoManual(token, items, p.getId(), cant);
            if (r2.fueExitoso()) { refrescarTabla(); mostrarMensajeExito(r2.getMensaje()); }
            else mostrarMensajeError(r2.getMensaje());
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Cantidad no válida.");
        }
    }

    private void abrirDescuento() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        String val = JOptionPane.showInputDialog(this,
            "Porcentaje de descuento (0-100).\nDejar en blanco para aplicar a todo el ticket:", "0");
        if (val == null) return;
        try {
            double pct = Double.parseDouble(val.trim());
            int[] indices = null;
            int fila = tablaItems.getSelectedRow();
            if (fila >= 0 && fila < items.size()) indices = new int[]{fila};
            VentaController.ResultadoOperacion r = VentaController.aplicarDescuento(token, items, indices, pct);
            if (r.fueExitoso()) { refrescarTabla(); mostrarMensajeExito(r.getMensaje()); }
            else mostrarMensajeError(r.getMensaje());
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Ingrese un número válido.");
        }
    }

    private void abrirAnular() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket ya está vacío."); return; }
        int fila = tablaItems.getSelectedRow();
        int[] indices = (fila >= 0 && fila < items.size()) ? new int[]{fila} : null;
        String msg = (indices == null)
            ? "¿Cancelar toda la venta actual?" : "¿Eliminar el ítem seleccionado?";
        int confirm = JOptionPane.showConfirmDialog(this, msg, "Confirmar", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;
        VentaController.ResultadoOperacion r = VentaController.eliminarProductos(token, items, indices);
        if (r.fueExitoso()) {
            if (indices == null) {
                clienteActual = null;
                ventaActiva = nuevaVenta();
                labelClienteAsociado.setText("Sin cliente asociado");
            }
            refrescarTabla();
            mostrarMensajeExito(r.getMensaje());
        }
    }

    private void asociarCliente() {
        String dni = JOptionPane.showInputDialog(this, "DNI del cliente (8 dígitos):", "Asociar cliente", JOptionPane.PLAIN_MESSAGE);
        if (dni == null || dni.isBlank()) return;
        ClienteController.ResultadoCliente rc = ClienteController.buscarPorDni(token, dni.trim());
        if (rc.fueExitoso()) {
            clienteActual = (Cliente) rc.getDato();
            ventaActiva.setIdCliente(clienteActual.getId());
            labelClienteAsociado.setText("Cliente: " + clienteActual.getNombresApellidos()
                + "  |  Puntos: " + clienteActual.getSaldoPuntos());
            mostrarMensajeExito("Cliente asociado: " + clienteActual.getNombresApellidos());
        } else {
            int op = JOptionPane.showConfirmDialog(this,
                "Cliente no registrado. ¿Registrarlo ahora?", "Nuevo cliente", JOptionPane.YES_NO_OPTION);
            if (op == JOptionPane.YES_OPTION) {
                String nombre = JOptionPane.showInputDialog(this, "Nombre completo del cliente:");
                if (nombre != null && !nombre.isBlank()) {
                    ClienteController.ResultadoCliente rn = ClienteController.crear(token, dni.trim(), nombre.trim());
                    if (rn.fueExitoso()) {
                        clienteActual = (Cliente) rn.getDato();
                        ventaActiva.setIdCliente(clienteActual.getId());
                        labelClienteAsociado.setText("Cliente: " + clienteActual.getNombresApellidos());
                        mostrarMensajeExito("Cliente registrado y asociado.");
                    } else mostrarMensajeError(rn.getMensaje());
                }
            }
        }
    }

    private void cobrarEfectivo() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        BigDecimal total = VentaController.calcularTotal(items);
        String val = JOptionPane.showInputDialog(this,
            String.format("Total a cobrar: S/ %.2f\nMonto recibido del cliente:", total));
        if (val == null) return;
        try {
            BigDecimal monto = new BigDecimal(val.trim().replace(",", "."));
            VentaController.ResultadoOperacion r = VentaController.cobrarEfectivo(token, ventaActiva, items, monto);
            if (r.fueExitoso()) {
                Ticket ticket = (Ticket) r.getDato();
                mostrarDialogoTicket(ticket, total, monto, monto.subtract(total));
                reiniciarTicket();
            } else {
                mostrarMensajeError(r.getMensaje());
            }
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Ingrese un monto numérico válido.");
        }
    }

    private void cobrarDigital() {
        if (items.isEmpty()) { mostrarMensajeError("El ticket está vacío."); return; }
        String[] opciones = {"Yape", "Plin"};
        int sel = JOptionPane.showOptionDialog(this,
            String.format("Total: S/ %.2f\nConfirme el método de pago digital:", VentaController.calcularTotal(items)),
            "Pago digital", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, opciones, opciones[0]);
        if (sel < 0) return;
        String metodo = sel == 0 ? Venta.PAGO_YAPE : Venta.PAGO_PLIN;
        VentaController.ResultadoOperacion r = VentaController.cobrarDigital(token, ventaActiva, items, metodo);
        if (r.fueExitoso()) {
            mostrarMensajeExito(r.getMensaje() + " — Ticket emitido.");
            reiniciarTicket();
        } else {
            mostrarMensajeError(r.getMensaje());
        }
    }

    // ── Helpers de UI ───────────────────────────────────────────────────────
    private void refrescarTabla() {
        modeloTabla.setRowCount(0);
        for (int i = 0; i < items.size(); i++) {
            ItemVenta it = items.get(i);
            BigDecimal sub = VentaController.subtotal(it);
            modeloTabla.addRow(new Object[]{
                i + 1,
                it.getNombreProducto(),
                it.getCantidad(),
                String.format("S/ %.2f", it.getPrecioUnitario()),
                it.getDescuento().compareTo(BigDecimal.ZERO) == 0
                    ? "—" : it.getDescuento().toPlainString() + "%",
                String.format("S/ %.2f", sub)
            });
        }
        BigDecimal total = VentaController.calcularTotal(items);
        labelTotal.setText(String.format("S/ %.2f", total));

        // Informar ahorro si hay algún descuento
        boolean hayDescuento = items.stream().anyMatch(i -> i.getDescuento().compareTo(BigDecimal.ZERO) > 0);
        if (hayDescuento) {
            BigDecimal bruto = items.stream()
                .map(i -> i.getPrecioUnitario().multiply(BigDecimal.valueOf(i.getCantidad())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal ahorro = bruto.subtract(total);
            labelDescuento.setText(String.format("Ahorro total: S/ %.2f", ahorro));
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
                // Revertir a la cantidad anterior en la tabla
                if (fila < items.size())
                    modeloTabla.setValueAt(items.get(fila).getCantidad(), fila, 2);
            }
        } catch (NumberFormatException ex) {
            mostrarMensajeError("Cantidad no válida.");
            if (fila < items.size())
                modeloTabla.setValueAt(items.get(fila).getCantidad(), fila, 2);
        }
    }

    private void mostrarDialogoTicket(Ticket ticket, BigDecimal total, BigDecimal pagado, BigDecimal vuelto) {
        String msg = String.format(
            "Ticket: %s\n\nTotal cobrado: S/ %.2f\nMonto pagado:  S/ %.2f\nVuelto:        S/ %.2f",
            ticket.getCorrelativo(), total, pagado, vuelto);
        JOptionPane.showMessageDialog(this, msg, "Cobro exitoso", JOptionPane.INFORMATION_MESSAGE);
    }

    private void reiniciarTicket() {
        items.clear();
        clienteActual = null;
        ventaActiva = nuevaVenta();
        labelClienteAsociado.setText("Sin cliente asociado");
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
        tablaItems.setRowHeight(36);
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
        // Anchos de columna
        int[] anchos = {40, 200, 60, 90, 70, 90};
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

    private JButton botonAccion(String texto) {
        JButton b = GalaxTheme.botonSecundario(texto);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        return b;
    }

    private void mostrarMensajeExito(String msg) {
        labelMensaje.setText("  ✓  " + msg);
        labelMensaje.setForeground(new Color(0x2E7D32));
    }

    private void mostrarMensajeError(String msg) {
        labelMensaje.setText("  ✗  " + msg);
        labelMensaje.setForeground(new Color(0xC62828));
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "digital");
        am.put("digital", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { cobrarDigital(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "anular");
        am.put("anular", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { abrirAnular(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "buscar");
        am.put("buscar", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { abrirBusquedaManual(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "foco");
        am.put("foco", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) {
            campoEscaneo.requestFocusInWindow(); campoEscaneo.selectAll(); } });

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F6, 0), "descuento");
        am.put("descuento", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { abrirDescuento(); } });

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

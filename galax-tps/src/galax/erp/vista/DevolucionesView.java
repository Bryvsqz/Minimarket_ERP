package galax.erp.vista;

import galax.erp.controlador.DevolucionController;
import galax.erp.dominio.Devolucion;
import galax.erp.dominio.Ticket;
import galax.erp.dominio.Venta;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * DevolucionesView (ERP) — procesamiento de devoluciones reconectado a PostgreSQL.
 * Flujo: ingresa correlativo → carga ítems → selecciona ítem → procesa.
 * Atajos: F3 buscar ticket, F2 procesar devolución, F5 refrescar historial, Esc cerrar.
 */
public class DevolucionesView extends JFrame {

    private final String token;
    private JTextField campoCorrelativo;
    private DefaultTableModel modeloItems;
    private DefaultTableModel modeloHistorico;
    private JTable tablaItems;
    private JLabel labelMensaje;
    private JLabel labelTicketInfo;

    private Ticket ticketCargado;
    private Venta ventaCargada;
    private List<DevolucionController.ItemTicket> itemsCargados;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public DevolucionesView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Devoluciones");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new GridLayout(1, 2, 20, 0));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirPanelBusqueda());
        cuerpo.add(construirPanelHistorico());
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Buscar ticket  ·  F2 Procesar devolución  ·  Esc Cerrar");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargarHistorico();
    }

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Devoluciones");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnVolver = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnVolver.addActionListener(e -> dispose());
        enc.add(titulo, BorderLayout.WEST);
        enc.add(btnVolver, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelBusqueda() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 20, 18, 20)));

        JLabel lCor = new JLabel("Correlativo del ticket (ej. GLX-000023):");
        lCor.setFont(GalaxTheme.FUENTE_BODY);
        lCor.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lCor.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lCor);
        p.add(Box.createRigidArea(new Dimension(0, 6)));

        campoCorrelativo = new JTextField();
        GalaxTheme.estilizarCampo(campoCorrelativo);
        campoCorrelativo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoCorrelativo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campoCorrelativo.addActionListener(e -> buscarTicket());
        p.add(campoCorrelativo);
        p.add(Box.createRigidArea(new Dimension(0, 10)));

        JButton btnBuscar = GalaxTheme.botonPrimario("F3  Buscar ticket");
        btnBuscar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnBuscar.addActionListener(e -> buscarTicket());
        p.add(btnBuscar);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        labelTicketInfo = new JLabel(" ");
        labelTicketInfo.setFont(GalaxTheme.FUENTE_CAPTION);
        labelTicketInfo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelTicketInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(labelTicketInfo);
        p.add(Box.createRigidArea(new Dimension(0, 10)));

        modeloItems = new DefaultTableModel(
            new Object[]{"Producto", "Cant. Disponible", "P. Unit.", "Subtotal"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tablaItems = new JTable(modeloItems);
        tablaItems.setFont(GalaxTheme.FUENTE_BODY);
        tablaItems.setRowHeight(30);
        tablaItems.setBackground(GalaxTheme.FONDO_PANEL);
        tablaItems.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tablaItems.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        JScrollPane scroll = new JScrollPane(tablaItems);
        scroll.setPreferredSize(new Dimension(0, 180));
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(scroll);
        p.add(Box.createRigidArea(new Dimension(0, 14)));

        JButton btnProcesar = GalaxTheme.botonPrimario("F2  Procesar devolución");
        btnProcesar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnProcesar.addActionListener(e -> procesarDevolucion());
        p.add(btnProcesar);
        return p;
    }

    private JPanel construirPanelHistorico() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));
        JLabel tit = new JLabel("Historial de devoluciones");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        p.add(tit, BorderLayout.NORTH);

        modeloHistorico = new DefaultTableModel(
            new Object[]{"Ticket", "Producto", "Cant.", "Monto", "Tipo", "Admin", "Fecha"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloHistorico);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(30);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);

        JButton btnRefrescar = GalaxTheme.botonSecundario("F5  Refrescar");
        btnRefrescar.addActionListener(e -> cargarHistorico());
        p.add(btnRefrescar, BorderLayout.SOUTH);
        return p;
    }

    private void buscarTicket() {
        String corr = campoCorrelativo.getText().trim().toUpperCase();
        if (corr.isEmpty()) { mostrarError("Ingrese el correlativo del ticket."); return; }

        DevolucionController.ResultadoDevolucion r = DevolucionController.buscarTicket(token, corr);
        if (r.fueExitoso()) {
            Object[] data = (Object[]) r.getDato();
            ticketCargado  = (Ticket) data[0];
            ventaCargada   = (Venta)  data[1];
            @SuppressWarnings("unchecked")
            List<DevolucionController.ItemTicket> filas =
                (List<DevolucionController.ItemTicket>) data[2];
            itemsCargados = filas;

            modeloItems.setRowCount(0);
            for (DevolucionController.ItemTicket it : filas) {
                modeloItems.addRow(new Object[]{
                    it.nombreProducto,
                    it.cantidad,
                    String.format("S/ %.2f", it.precioUnitario),
                    String.format("S/ %.2f", it.subtotal)
                });
            }
            labelTicketInfo.setText(r.getMensaje());
            mostrarExito("Ticket cargado.");
        } else {
            ticketCargado = null; ventaCargada = null; itemsCargados = null;
            modeloItems.setRowCount(0);
            labelTicketInfo.setText(" ");
            mostrarError(r.getMensaje());
        }
    }

    private void procesarDevolucion() {
        if (ticketCargado == null || itemsCargados == null || itemsCargados.isEmpty()) {
            mostrarError("Cargue un ticket primero (F3)."); return;
        }
        int fila = tablaItems.getSelectedRow();
        if (fila < 0 || fila >= itemsCargados.size()) {
            mostrarError("Seleccione el producto a devolver."); return;
        }
        DevolucionController.ItemTicket it = itemsCargados.get(fila);

        String cantStr = JOptionPane.showInputDialog(this,
            "Cantidad a devolver de '" + it.nombreProducto + "' (máx " + it.cantidad + "):", "1");
        if (cantStr == null) return;
        int cant;
        try { cant = Integer.parseInt(cantStr.trim()); }
        catch (NumberFormatException ex) { mostrarError("Cantidad no válida."); return; }

        String[] tipos = {Devolucion.TIPO_REEMBOLSO, Devolucion.TIPO_CAMBIO};
        int selTipo = JOptionPane.showOptionDialog(this,
            "¿Tipo de resolución?", "Tipo de devolución",
            JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, tipos, tipos[0]);
        if (selTipo < 0) return;

        String motivo = JOptionPane.showInputDialog(this, "Motivo (opcional):", "");
        BigDecimal monto = it.precioUnitario.multiply(BigDecimal.valueOf(cant))
            .setScale(2, RoundingMode.HALF_UP);

        DevolucionController.ResultadoDevolucion r = DevolucionController.procesarDevolucion(
            token, ventaCargada.getId(), ticketCargado.getCorrelativo(),
            it.idProducto, it.nombreProducto, cant, monto, tipos[selTipo], motivo);

        if (r.fueExitoso()) {
            mostrarExito(r.getMensaje());
            cargarHistorico();
            // Recargar ticket para ver saldo pendiente
            buscarTicket();
        } else {
            mostrarError(r.getMensaje());
        }
    }

    private void cargarHistorico() {
        modeloHistorico.setRowCount(0);
        List<Devolucion> lista = DevolucionController.listarTodas(token);
        for (Devolucion d : lista) {
            modeloHistorico.addRow(new Object[]{
                d.getCorrelativoTicket(),
                d.getNombreProducto(),
                d.getCantidad(),
                String.format("S/ %.2f", d.getMontoDevolver()),
                d.getTipoResolucion(),
                d.getNombreAdmin(),
                d.getFechaHora().format(FMT)
            });
        }
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        am.put("buscar", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { buscarTicket(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "procesar");
        am.put("procesar", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { procesarDevolucion(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refrescar");
        am.put("refrescar", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarHistorico(); }});
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() { @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }});
    }

    private void mostrarExito(String msg) {
        labelMensaje.setText("  ✓  " + msg);
        labelMensaje.setForeground(new Color(0x2E7D32));
    }
    private void mostrarError(String msg) {
        labelMensaje.setText("  ✗  " + msg);
        labelMensaje.setForeground(new Color(0xC62828));
    }
}

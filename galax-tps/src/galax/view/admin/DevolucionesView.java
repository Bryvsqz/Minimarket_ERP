package galax.view.admin;

import galax.controller.DevolucionController;
import galax.model.entities.Devolucion;
import galax.model.entities.Ticket;
import galax.model.entities.Venta;
import galax.util.GalaxTheme;
import galax.util.Validator;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * DevolucionesView - Pantalla del administrador para procesar devoluciones
 * (HU-GALAX-19).
 *
 * Flujo:
 *   1. El admin ingresa el correlativo del ticket (ej. GLX-000023)
 *   2. Si el ticket existe, se muestran sus items en una tabla
 *   3. El admin selecciona el item a devolver, indica cantidad,
 *      tipo de resolución (reembolso o cambio) y motivo
 *   4. Al confirmar, el stock se reingresa y queda registrada la devolución
 *
 * Atajos: F3 buscar ticket, F2 procesar devolución, F5 refrescar histórico,
 *         Esc cerrar.
 */
public class DevolucionesView extends JFrame {

    private final String token;
    private JTextField campoCorrelativo;
    private DefaultTableModel modeloItems;
    private DefaultTableModel modeloHistorico;
    private JTable tablaItems;
    private JLabel labelMensaje;
    private JLabel labelTicketInfo;

    // Estado del ticket cargado
    private Ticket ticketCargado;
    private Venta ventaCargada;
    private List<DevolucionController.ItemTicket> itemsCargados;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public DevolucionesView(String token) {
        this.token = token;

        setTitle("TPS Galax - Devoluciones");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1180, 740);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
        cargarHistorico();
    }

    /**
     * Atajos: F3 buscar, F2 procesar devolución, F5 refrescar, Esc cerrar.
     */
    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "buscar");
        am.put("buscar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { buscarTicket(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "procesar");
        am.put("procesar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { procesarDevolucion(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refrescar");
        am.put("refrescar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarHistorico(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // --------------------------------------------------------------------
    //   Construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Devoluciones", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout(0, 14));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 10, 24));

        cuerpo.add(construirPanelBusqueda(), BorderLayout.NORTH);

        // Split: items del ticket arriba, histórico de devoluciones abajo
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
            construirPanelItemsTicket(), construirPanelHistorico());
        split.setResizeWeight(0.55);
        split.setBorder(null);
        split.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        cuerpo.add(split, BorderLayout.CENTER);
        return cuerpo;
    }

    private JPanel construirPanelBusqueda() {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setBackground(GalaxTheme.FONDO_PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 20, 16, 20)));

        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        izq.setOpaque(false);

        JLabel lbl = new JLabel("Correlativo del ticket");
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        campoCorrelativo = new JTextField(14);
        GalaxTheme.estilizarCampo(campoCorrelativo);
        campoCorrelativo.setPreferredSize(new Dimension(200, 38));
        campoCorrelativo.putClientProperty("JTextField.placeholderText", "GLX-000023");
        campoCorrelativo.setToolTipText("Ejemplo: GLX-000023");

        JButton btnBuscar = GalaxTheme.botonPrimario("Buscar ticket  ·  F3");
        btnBuscar.addActionListener(e -> buscarTicket());

        izq.add(lbl);
        izq.add(campoCorrelativo);
        izq.add(btnBuscar);

        labelTicketInfo = new JLabel("Sin ticket cargado");
        labelTicketInfo.setFont(GalaxTheme.FUENTE_BODY);
        labelTicketInfo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        panel.add(izq, BorderLayout.WEST);
        panel.add(labelTicketInfo, BorderLayout.EAST);
        return panel;
    }

    private JPanel construirPanelItemsTicket() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(10, 0, 0, 0));

        JLabel tit = GalaxTheme.seccionLabel("Ítems del ticket — seleccione el producto a devolver");

        modeloItems = new DefaultTableModel(
            new Object[]{"Producto", "Cant. pendiente", "P. Unit.", "Subtotal"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        tablaItems = new JTable(modeloItems);
        // Selección múltiple: el admin puede elegir uno, varios o ningún
        // producto del ticket para devolver (consistente con el POS).
        tablaItems.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        estilizarTabla(tablaItems);

        JScrollPane scroll = new JScrollPane(tablaItems);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.setOpaque(false);
        JButton btnDevolver = GalaxTheme.botonPrimario("Procesar devolución  ·  F2");
        btnDevolver.addActionListener(e -> procesarDevolucion());
        acciones.add(btnDevolver);

        panel.add(tit, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        panel.add(acciones, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel construirPanelHistorico() {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(10, 0, 0, 0));

        JLabel tit = GalaxTheme.seccionLabel("Histórico de devoluciones");

        modeloHistorico = new DefaultTableModel(
            new Object[]{"#", "Fecha", "Ticket", "Producto", "Cant.", "Monto",
                         "Tipo", "Motivo", "Autorizó"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        JTable tablaHist = new JTable(modeloHistorico);
        estilizarTabla(tablaHist);

        JScrollPane scroll = new JScrollPane(tablaHist);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);

        panel.add(tit, BorderLayout.NORTH);
        panel.add(card, BorderLayout.CENTER);
        return panel;
    }

    private void estilizarTabla(JTable t) {
        t.setRowHeight(30);
        t.setShowGrid(false);
        t.setFillsViewportHeight(true);
        t.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);
        JTableHeader h = t.getTableHeader();
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, 34));
    }

    private JPanel construirBarraInferior() {
        labelMensaje = GalaxTheme.crearStatusBar(
            "Ingrese el correlativo del ticket y pulse F3 para buscar.");
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(labelMensaje, BorderLayout.CENTER);
        return wrap;
    }

    // --------------------------------------------------------------------
    //   Lógica
    // --------------------------------------------------------------------

    /**
     * Carga el histórico de devoluciones desde el archivo.
     */
    private void cargarHistorico() {
        modeloHistorico.setRowCount(0);
        List<Devolucion> devs = DevolucionController.listarTodas(token);
        devs.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        int idx = 1;
        for (Devolucion d : devs) {
            modeloHistorico.addRow(new Object[]{
                idx++,
                d.getFechaHora().format(FMT),
                d.getCorrelativoTicket(),
                d.getNombreProducto(),
                d.getCantidad(),
                String.format("S/ %.2f", d.getMontoDevolver()),
                d.getTipoResolucion(),
                d.getMotivo(),
                d.getNombreAdmin()
            });
        }
    }

    /**
     * Busca un ticket por correlativo. Si lo encuentra, llena la tabla
     * superior con sus items y deja el estado listo para procesar.
     */
    @SuppressWarnings("unchecked")
    private void buscarTicket() {
        String correlativo = campoCorrelativo.getText().trim();
        DevolucionController.ResultadoDevolucion r =
            DevolucionController.buscarTicket(token, correlativo);

        modeloItems.setRowCount(0);
        ticketCargado = null;
        ventaCargada = null;
        itemsCargados = null;

        if (!r.fueExitoso()) {
            labelTicketInfo.setText("Sin ticket cargado.");
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            return;
        }

        Object[] data = (Object[]) r.getDato();
        ticketCargado  = (Ticket) data[0];
        ventaCargada   = (Venta)  data[1];
        itemsCargados  = (List<DevolucionController.ItemTicket>) data[2];

        for (DevolucionController.ItemTicket it : itemsCargados) {
            modeloItems.addRow(new Object[]{
                it.nombreProducto,
                it.cantidad,
                String.format("S/ %.2f", it.precioUnitario),
                String.format("S/ %.2f", it.subtotal)
            });
        }
        labelTicketInfo.setText(String.format(
            "Ticket %s   -   %s   -   Total cobrado: S/ %.2f",
            ticketCargado.getCorrelativo(),
            ticketCargado.getFechaHora().format(FMT),
            ticketCargado.getTotalCobrado()));
        mensaje(r.getMensaje(), GalaxTheme.EXITO);
    }

    /**
     * Procesa la devolución de uno, varios o todos los productos del
     * ticket. Si no hay selección, se devuelven TODOS los productos
     * con sus cantidades completas. Para cada producto seleccionado se
     * pregunta cuántas unidades devolver. El tipo de resolución y el
     * motivo se ingresan una sola vez y aplican a toda la operación.
     */
    private void procesarDevolucion() {
        if (ticketCargado == null || itemsCargados == null) {
            mensaje("Primero busque un ticket válido.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        int[] filas = tablaItems.getSelectedRows();
        // Si no hay filas seleccionadas, tomamos TODOS los items del ticket
        java.util.List<DevolucionController.ItemTicket> aDevolver = new java.util.ArrayList<>();
        if (filas.length == 0) {
            aDevolver.addAll(itemsCargados);
        } else {
            for (int f : filas) aDevolver.add(itemsCargados.get(f));
        }

        // Diálogo para tipo y motivo (válidos para toda la devolución)
        JComboBox<String> cmbTipo = new JComboBox<>(new String[]{"REEMBOLSO", "CAMBIO"});
        cmbTipo.setFont(GalaxTheme.FUENTE_BODY);
        JTextArea aMotivo = new JTextArea(3, 28);
        aMotivo.setLineWrap(true);
        aMotivo.setWrapStyleWord(true);
        JScrollPane scrollMotivo = new JScrollPane(aMotivo);

        // Construir la tabla de productos a devolver con sus cantidades editables
        javax.swing.table.DefaultTableModel modeloCantidades = new javax.swing.table.DefaultTableModel(
            new Object[]{"Producto", "Cant. pendiente", "Cant. a devolver"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 2; }
        };
        for (DevolucionController.ItemTicket it : aDevolver) {
            modeloCantidades.addRow(new Object[]{it.nombreProducto, it.cantidad, it.cantidad});
        }
        JTable tablaCant = new JTable(modeloCantidades);
        tablaCant.setRowHeight(26);
        JScrollPane scrollCant = new JScrollPane(tablaCant);
        scrollCant.setPreferredSize(new Dimension(420, 140));

        String descripcion = (filas.length == 0)
            ? "Se devolverán TODOS los productos del ticket (" + aDevolver.size() + ")."
            : "Se devolverán " + aDevolver.size() + " producto(s) seleccionado(s).";

        Object[] msg = {
            descripcion,
            "Edite la columna 'Cant. a devolver' si desea devolver menos:",
            scrollCant,
            "Tipo de resolución:", cmbTipo,
            "Motivo:", scrollMotivo
        };
        int op = JOptionPane.showConfirmDialog(this, msg,
            "Procesar devolución", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;

        // Detener edición pendiente en la celda para que getValueAt vea el valor más reciente
        if (tablaCant.isEditing()) tablaCant.getCellEditor().stopCellEditing();

        // Validar cantidades una a una antes de procesar
        for (int i = 0; i < aDevolver.size(); i++) {
            DevolucionController.ItemTicket it = aDevolver.get(i);
            String txt = String.valueOf(modeloCantidades.getValueAt(i, 2)).trim();
            if (!Validator.esEnteroValido(txt)) {
                mensaje("Cantidad inválida en fila " + (i + 1) + ".", GalaxTheme.ACCION_CRITICA);
                return;
            }
            int n = Integer.parseInt(txt);
            if (n <= 0 || n > it.cantidad) {
                mensaje("Cantidad fuera de rango en '" + it.nombreProducto
                    + "' (debe ser 1.." + it.cantidad + ").", GalaxTheme.ACCION_CRITICA);
                return;
            }
        }

        String tipo = (String) cmbTipo.getSelectedItem();
        String motivo = aMotivo.getText().trim();

        // Procesar cada devolución. Si una falla, se aborta el resto
        // (las devoluciones ya procesadas quedan en el sistema; es seguro
        // porque cada una es atómica y auditable).
        int procesadas = 0;
        StringBuilder errores = new StringBuilder();
        for (int i = 0; i < aDevolver.size(); i++) {
            DevolucionController.ItemTicket it = aDevolver.get(i);
            int n = Integer.parseInt(String.valueOf(modeloCantidades.getValueAt(i, 2)).trim());
            double monto = n * it.precioUnitario;
            DevolucionController.ResultadoDevolucion r =
                DevolucionController.procesarDevolucion(token,
                    ventaCargada.getId(), ticketCargado.getCorrelativo(),
                    it.idProducto, it.nombreProducto, n, monto, tipo, motivo);
            if (r.fueExitoso()) {
                procesadas++;
            } else {
                errores.append("- ").append(it.nombreProducto).append(": ")
                    .append(r.getMensaje()).append("\n");
            }
        }

        if (procesadas > 0) {
            mensaje("Devoluciones procesadas: " + procesadas + "/" + aDevolver.size(),
                GalaxTheme.EXITO);
            JOptionPane.showMessageDialog(this,
                procesadas + " devolución(es) procesadas correctamente."
                + (errores.length() > 0 ? "\n\nErrores:\n" + errores : ""),
                "Devolución procesada", JOptionPane.INFORMATION_MESSAGE);
            cargarHistorico();
            buscarTicket();
        } else {
            mensaje("No se procesó ninguna devolución.", GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this,
                "No se pudo procesar la devolución:\n\n" + errores,
                "Error", JOptionPane.WARNING_MESSAGE);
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

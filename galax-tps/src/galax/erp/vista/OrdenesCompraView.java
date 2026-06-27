package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.LineaRecepcion;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.*;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * OrdenesCompraView — lista de órdenes de compra con filtro por estado,
 * editor de OC nueva y dialog de recepción parcial/total (RF-COM-02, RF-COM-03).
 * Administrador y Gerente: crean órdenes; solo Gerente aprueba (desde AprobacionOrdenesView).
 */
public class OrdenesCompraView extends JFrame {

    private final String token;
    private final boolean esAdminOGerente;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JComboBox<String> cboFiltro;
    private List<OrdenCompra> ordenesCargadas;
    private List<Proveedor> proveedoresCargados;

    private static final String[] ESTADOS_FILTRO = {
        "Todos", OrdenCompra.BORRADOR, OrdenCompra.PENDIENTE_APROBACION,
        OrdenCompra.APROBADA, OrdenCompra.ENVIADA,
        OrdenCompra.RECIBIDA_PARCIAL, OrdenCompra.RECIBIDA_TOTAL, OrdenCompra.ANULADA
    };

    public OrdenesCompraView(String token) {
        this.token           = token;
        this.esAdminOGerente = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)
                            || GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);

        setTitle("GALAX ERP — Órdenes de compra");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1050, 620);
        setMinimumSize(new Dimension(900, 500));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirBarra(), BorderLayout.NORTH);
        cuerpo.add(construirTabla(), BorderLayout.CENTER);
        cuerpo.add(construirBotonesAccion(), BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        JLabel status = GalaxTheme.crearStatusBar("  F4 Nueva OC  ·  F2 Recibir mercadería  ·  Esc cerrar");
        add(status, BorderLayout.SOUTH);

        registrarAtajos();
        proveedoresCargados = ComprasController.listarProveedores(token);
        cargarTabla();
        setVisible(true);
    }

    private JPanel construirEncabezado() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 24, 14, 24)));
        JLabel acento = new JLabel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setOpaque(true);
        acento.setPreferredSize(new Dimension(0, 3));
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JLabel titulo = new JLabel("Órdenes de compra");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        header.add(titulo, BorderLayout.WEST);
        if (esAdminOGerente) {
            JButton btnNueva = GalaxTheme.botonPrimario("+ Nueva OC");
            btnNueva.addActionListener(e -> abrirEditorOC());
            header.add(btnNueva, BorderLayout.EAST);
        }
        p.add(acento, BorderLayout.NORTH);
        p.add(header, BorderLayout.CENTER);
        return p;
    }

    private JPanel construirBarra() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setOpaque(false);
        barra.setBorder(new EmptyBorder(0, 0, 12, 0));
        cboFiltro = new JComboBox<>(ESTADOS_FILTRO);
        cboFiltro.setFont(GalaxTheme.FUENTE_BODY);
        cboFiltro.addActionListener(e -> cargarTabla());
        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar");
        btnRefrescar.addActionListener(e -> cargarTabla());
        barra.add(new JLabel("Estado:"));
        barra.add(cboFiltro);
        barra.add(btnRefrescar);
        return barra;
    }

    private JScrollPane construirTabla() {
        String[] cols = {"N° OC", "Proveedor", "Fecha emisión", "Total (S/)", "Estado"};
        modeloTabla = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(26);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(55);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(260);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(160);
        tabla.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (e.getClickCount() == 2) verDetalles();
            }
        });
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        return scroll;
    }

    private JPanel construirBotonesAccion() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        p.setOpaque(false);
        JButton btnDetalle = GalaxTheme.botonGhost("Ver detalle");
        btnDetalle.addActionListener(e -> verDetalles());
        JButton btnRecibir = GalaxTheme.botonSecundario("Recibir mercadería");
        btnRecibir.addActionListener(e -> abrirRecepcion());
        p.add(btnDetalle);
        if (esAdminOGerente) p.add(btnRecibir);
        return p;
    }

    private void registrarAtajos() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (!isActive() || e.getID() != KeyEvent.KEY_PRESSED) return false;
            switch (e.getKeyCode()) {
                case KeyEvent.VK_F4: if (esAdminOGerente) abrirEditorOC(); return true;
                case KeyEvent.VK_F2: if (esAdminOGerente) abrirRecepcion(); return true;
                case KeyEvent.VK_ESCAPE: dispose(); return true;
            }
            return false;
        });
    }

    private void cargarTabla() {
        modeloTabla.setRowCount(0);
        String filtro = (String) cboFiltro.getSelectedItem();
        ordenesCargadas = ComprasController.listarOrdenes(token);
        if (filtro != null && !filtro.equals("Todos")) {
            ordenesCargadas = ordenesCargadas.stream()
                .filter(oc -> oc.getEstado().equals(filtro))
                .collect(java.util.stream.Collectors.toList());
        }
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (OrdenCompra oc : ordenesCargadas) {
            String nombreProv = nombreProveedor(oc.getIdProveedor());
            modeloTabla.addRow(new Object[]{
                "OC-" + oc.getId(), nombreProv,
                oc.getFechaEmision() != null ? oc.getFechaEmision().format(fmt) : "—",
                "S/ " + oc.getTotal().setScale(2),
                oc.getEstado()
            });
        }
    }

    private String nombreProveedor(int idProv) {
        return proveedoresCargados.stream()
            .filter(p -> p.getId() == idProv)
            .findFirst()
            .map(Proveedor::getRazonSocial)
            .orElse("ID " + idProv);
    }

    private void verDetalles() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una orden."); return; }
        OrdenCompra oc = ordenesCargadas.get(fila);
        List<DetalleOrdenCompra> detalles = ComprasController.listarDetallesOrden(token, oc.getId());
        List<Producto> productos = InventarioController.listarProductos(token);

        StringBuilder sb = new StringBuilder();
        sb.append("OC-").append(oc.getId()).append(" — ").append(nombreProveedor(oc.getIdProveedor()))
          .append("\nEstado: ").append(oc.getEstado())
          .append("\nTotal: S/ ").append(oc.getTotal().setScale(2))
          .append(oc.getObservacion() != null ? "\nObservación: " + oc.getObservacion() : "")
          .append("\n\nLÍNEAS:\n");
        for (DetalleOrdenCompra d : detalles) {
            String nombreProd = productos.stream()
                .filter(p -> p.getId() == d.getIdProducto())
                .findFirst().map(Producto::getNombre).orElse("ID " + d.getIdProducto());
            sb.append("  • ").append(nombreProd)
              .append("  ×  ").append(d.getCantidad())
              .append("  @ S/ ").append(d.getCostoUnitario().setScale(2))
              .append("  [recibido: ").append(d.getCantidadRecibida()).append("]\n");
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setFont(GalaxTheme.FUENTE_MONO);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(580, 300));
        JOptionPane.showMessageDialog(this, sp, "Detalle de la orden", JOptionPane.PLAIN_MESSAGE);
    }

    private void abrirEditorOC() {
        OrdenCompraEditorDialog dlg = new OrdenCompraEditorDialog(this, token, proveedoresCargados);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) cargarTabla();
    }

    private void abrirRecepcion() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una orden."); return; }
        OrdenCompra oc = ordenesCargadas.get(fila);
        if (!oc.getEstado().equals(OrdenCompra.APROBADA) &&
            !oc.getEstado().equals(OrdenCompra.ENVIADA)  &&
            !oc.getEstado().equals(OrdenCompra.RECIBIDA_PARCIAL)) {
            JOptionPane.showMessageDialog(this,
                "Solo se puede recibir en estado APROBADA, ENVIADA o RECIBIDA_PARCIAL.\n" +
                "Estado actual: " + oc.getEstado(), "No disponible", JOptionPane.WARNING_MESSAGE);
            return;
        }
        RecepcionMercaderiaDialog dlg = new RecepcionMercaderiaDialog(this, token, oc, nombreProveedor(oc.getIdProveedor()));
        dlg.setVisible(true);
        if (dlg.fueRegistrado()) cargarTabla();
    }

    // ══════════════════════════════════════════════════════════════════════
    //   Dialog: Editor de OC nueva
    // ══════════════════════════════════════════════════════════════════════

    static class OrdenCompraEditorDialog extends JDialog {

        private final String token;
        private final List<Proveedor> proveedores;
        private boolean guardado = false;

        private JComboBox<String> cboProveedor;
        private DefaultTableModel modeloLineas;
        private JTable tablaLineas;
        private List<Producto> productos;
        private JLabel lblTotal;

        OrdenCompraEditorDialog(JFrame padre, String token, List<Proveedor> proveedores) {
            super(padre, "Nueva orden de compra", true);
            this.token      = token;
            this.proveedores = proveedores;
            this.productos  = InventarioController.listarProductos(token);
            setSize(750, 520);
            setResizable(false);
            setLocationRelativeTo(padre);
            getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
            setLayout(new BorderLayout());
            add(construirCuerpo(), BorderLayout.CENTER);
            add(construirBotones(), BorderLayout.SOUTH);
        }

        private JPanel construirCuerpo() {
            JPanel p = new JPanel(new BorderLayout(0, 12));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(new EmptyBorder(16, 20, 8, 20));

            // Selección de proveedor
            JPanel cabecera = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            cabecera.setOpaque(false);
            String[] noms = proveedores.stream().map(pr -> pr.getId() + " — " + pr.getRazonSocial())
                .toArray(String[]::new);
            cboProveedor = new JComboBox<>(noms);
            cboProveedor.setFont(GalaxTheme.FUENTE_BODY);
            cboProveedor.setPreferredSize(new Dimension(340, 28));
            cabecera.add(new JLabel("Proveedor:"));
            cabecera.add(cboProveedor);
            p.add(cabecera, BorderLayout.NORTH);

            // Tabla de líneas
            String[] cols = {"Producto", "Cantidad", ""};
            modeloLineas = new DefaultTableModel(cols, 0);
            tablaLineas = new JTable(modeloLineas);
            tablaLineas.setFont(GalaxTheme.FUENTE_BODY);
            tablaLineas.setRowHeight(26);
            tablaLineas.getColumnModel().getColumn(0).setPreferredWidth(360);
            tablaLineas.getColumnModel().getColumn(1).setPreferredWidth(80);
            tablaLineas.getColumnModel().getColumn(2).setPreferredWidth(60);
            // Configurar combo de productos en columna 0
            String[] nombresProductos = productos.stream().map(pr -> pr.getId() + " — " + pr.getNombre())
                .toArray(String[]::new);
            JComboBox<String> comboProd = new JComboBox<>(nombresProductos);
            comboProd.setFont(GalaxTheme.FUENTE_BODY);
            tablaLineas.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(comboProd));

            JScrollPane scroll = new JScrollPane(tablaLineas);
            scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));

            // Botones de líneas + total
            JPanel panelLineas = new JPanel(new BorderLayout(0, 6));
            panelLineas.setOpaque(false);

            JPanel ctrlLineas = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
            ctrlLineas.setOpaque(false);
            JButton btnAgregar = GalaxTheme.botonSecundario("+ Agregar línea");
            btnAgregar.addActionListener(e -> {
                if (!productos.isEmpty()) {
                    Producto pr = productos.get(0);
                    modeloLineas.addRow(new Object[]{pr.getId() + " — " + pr.getNombre(), 1, "✕"});
                }
            });
            JButton btnEliminar = GalaxTheme.botonGhost("Eliminar línea");
            btnEliminar.addActionListener(e -> {
                int fila = tablaLineas.getSelectedRow();
                if (fila >= 0) modeloLineas.removeRow(fila);
            });
            ctrlLineas.add(btnAgregar);
            ctrlLineas.add(btnEliminar);

            lblTotal = new JLabel("Total estimado: S/ 0.00");
            lblTotal.setFont(GalaxTheme.FUENTE_BODY_BOLD);
            lblTotal.setForeground(GalaxTheme.ACCION_PRIMARIA);

            JPanel pieLineas = new JPanel(new BorderLayout());
            pieLineas.setOpaque(false);
            pieLineas.add(ctrlLineas, BorderLayout.WEST);
            pieLineas.add(lblTotal, BorderLayout.EAST);

            panelLineas.add(scroll, BorderLayout.CENTER);
            panelLineas.add(pieLineas, BorderLayout.SOUTH);
            p.add(panelLineas, BorderLayout.CENTER);

            // Aviso umbral
            BigDecimal umbral = ComprasController.obtenerUmbralPublico(token);
            JLabel lblAviso = new JLabel("Órdenes superiores a S/ " + umbral.setScale(2) + " requieren aprobación del Gerente.");
            lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
            lblAviso.setForeground(GalaxTheme.ADVERTENCIA);
            p.add(lblAviso, BorderLayout.SOUTH);

            return p;
        }

        private JPanel construirBotones() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
            JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
            btnCancelar.addActionListener(e -> dispose());
            JButton btnGuardar = GalaxTheme.botonPrimario("Crear orden");
            btnGuardar.addActionListener(e -> crear());
            p.add(btnCancelar);
            p.add(btnGuardar);
            return p;
        }

        private void crear() {
            if (tablaLineas.isEditing()) tablaLineas.getCellEditor().stopCellEditing();
            int idxProv = cboProveedor.getSelectedIndex();
            if (idxProv < 0 || proveedores.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Seleccione un proveedor."); return;
            }
            int idProveedor = proveedores.get(idxProv).getId();

            List<int[]> lineas = new ArrayList<>();
            for (int i = 0; i < modeloLineas.getRowCount(); i++) {
                Object val = modeloLineas.getValueAt(i, 0);
                if (val == null) continue;
                String strProd = val.toString();
                int idProd;
                try { idProd = Integer.parseInt(strProd.split(" — ")[0].trim()); }
                catch (Exception ex) { continue; }
                Object cantObj = modeloLineas.getValueAt(i, 1);
                int cant = 1;
                try { cant = Integer.parseInt(cantObj.toString()); } catch (Exception ex) {}
                lineas.add(new int[]{idProd, cant});
            }
            if (lineas.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Agregue al menos una línea."); return;
            }

            ResultadoCompras res = ComprasController.crearOrden(token, idProveedor, lineas);
            if (res.fueExitoso()) {
                guardado = true;
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Orden creada", JOptionPane.INFORMATION_MESSAGE);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        boolean fueGuardado() { return guardado; }
    }

    // ══════════════════════════════════════════════════════════════════════
    //   Dialog: Recepción de mercadería
    // ══════════════════════════════════════════════════════════════════════

    static class RecepcionMercaderiaDialog extends JDialog {

        private final String token;
        private final OrdenCompra oc;
        private boolean registrado = false;

        private List<DetalleOrdenCompra> detalles;
        private List<Producto> productos;
        private JTextField[] txtCantidad;
        private JTextField[] txtLote;
        private JTextField[] txtVenc;
        private JTextField txtObservacion;
        private JTextField txtVencCxP;

        RecepcionMercaderiaDialog(JFrame padre, String token, OrdenCompra oc, String nombreProv) {
            super(padre, "Registrar recepción — OC-" + oc.getId(), true);
            this.token    = token;
            this.oc       = oc;
            this.detalles = ComprasController.listarDetallesOrden(token, oc.getId());
            this.productos = InventarioController.listarProductos(token);
            setSize(700, detalles.size() * 54 + 260);
            setResizable(false);
            setLocationRelativeTo(padre);
            getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
            setLayout(new BorderLayout());
            add(construirCuerpo(nombreProv), BorderLayout.CENTER);
            add(construirBotones(), BorderLayout.SOUTH);
        }

        private JScrollPane construirCuerpo(String nombreProv) {
            JPanel p = new JPanel(new BorderLayout(0, 10));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(new EmptyBorder(16, 20, 8, 20));

            JLabel lblProv = new JLabel("Proveedor: " + nombreProv);
            lblProv.setFont(GalaxTheme.FUENTE_BODY);
            p.add(lblProv, BorderLayout.NORTH);

            // Líneas de recepción
            JPanel panelLineas = new JPanel(new GridBagLayout());
            panelLineas.setOpaque(false);
            GridBagConstraints g = new GridBagConstraints();
            g.insets = new Insets(4, 4, 4, 4);
            g.fill = GridBagConstraints.HORIZONTAL;

            // Encabezados
            String[] headers = {"Producto", "Pedido", "Recibido", "N° Lote", "Vence (dd/MM/yyyy)"};
            int[] widths = {240, 60, 70, 110, 120};
            for (int c = 0; c < headers.length; c++) {
                g.gridx = c; g.gridy = 0; g.weightx = c == 0 ? 1.0 : 0;
                JLabel lbl = new JLabel(headers[c]);
                lbl.setFont(GalaxTheme.FUENTE_CAPTION);
                lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                lbl.setPreferredSize(new Dimension(widths[c], 18));
                panelLineas.add(lbl, g);
            }

            txtCantidad = new JTextField[detalles.size()];
            txtLote     = new JTextField[detalles.size()];
            txtVenc     = new JTextField[detalles.size()];

            for (int i = 0; i < detalles.size(); i++) {
                DetalleOrdenCompra d = detalles.get(i);
                int pendiente = d.getCantidad() - d.getCantidadRecibida();
                String nombreProd = productos.stream()
                    .filter(pr -> pr.getId() == d.getIdProducto())
                    .findFirst().map(Producto::getNombre).orElse("ID " + d.getIdProducto());
                boolean esPerecible = productos.stream()
                    .filter(pr -> pr.getId() == d.getIdProducto())
                    .findFirst().map(Producto::isEsPerecible).orElse(false);

                g.gridy = i + 1;
                g.gridx = 0; g.weightx = 1.0;
                JLabel lblProd = new JLabel(nombreProd);
                lblProd.setFont(GalaxTheme.FUENTE_BODY);
                panelLineas.add(lblProd, g);

                g.gridx = 1; g.weightx = 0;
                JLabel lblPedido = new JLabel(String.valueOf(d.getCantidad()) + " [+" + d.getCantidadRecibida() + "]");
                lblPedido.setFont(GalaxTheme.FUENTE_BODY);
                lblPedido.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                panelLineas.add(lblPedido, g);

                g.gridx = 2;
                txtCantidad[i] = new JTextField(String.valueOf(pendiente), 5);
                txtCantidad[i].setFont(GalaxTheme.FUENTE_BODY);
                panelLineas.add(txtCantidad[i], g);

                g.gridx = 3;
                txtLote[i] = new JTextField(esPerecible ? "" : "—", 8);
                txtLote[i].setFont(GalaxTheme.FUENTE_BODY);
                txtLote[i].setEnabled(esPerecible);
                panelLineas.add(txtLote[i], g);

                g.gridx = 4;
                txtVenc[i] = new JTextField(esPerecible ? "" : "—", 9);
                txtVenc[i].setFont(GalaxTheme.FUENTE_BODY);
                txtVenc[i].setEnabled(esPerecible);
                panelLineas.add(txtVenc[i], g);
            }

            // Observación + fecha vencimiento CxP
            g.gridy = detalles.size() + 2; g.gridx = 0; g.gridwidth = 2; g.weightx = 0;
            JLabel lblObs = new JLabel("Observación:");
            lblObs.setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(lblObs, g);
            g.gridx = 2; g.gridwidth = 3; g.weightx = 1;
            txtObservacion = new JTextField();
            txtObservacion.setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(txtObservacion, g);

            g.gridy = detalles.size() + 3; g.gridx = 0; g.gridwidth = 2; g.weightx = 0;
            JLabel lblVencCxP = new JLabel("Venc. CxP (dd/MM/yyyy):");
            lblVencCxP.setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(lblVencCxP, g);
            g.gridx = 2; g.gridwidth = 2; g.weightx = 0;
            txtVencCxP = new JTextField(LocalDate.now().plusDays(30)
                .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 9);
            txtVencCxP.setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(txtVencCxP, g);

            p.add(panelLineas, BorderLayout.CENTER);
            return new JScrollPane(p);
        }

        private JPanel construirBotones() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
            JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
            btnCancelar.addActionListener(e -> dispose());
            JButton btnRegistrar = GalaxTheme.botonPrimario("Registrar recepción");
            btnRegistrar.addActionListener(e -> registrar());
            p.add(btnCancelar);
            p.add(btnRegistrar);
            return p;
        }

        private void registrar() {
            List<LineaRecepcion> lineas = new ArrayList<>();
            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

            for (int i = 0; i < detalles.size(); i++) {
                DetalleOrdenCompra d = detalles.get(i);
                int cant;
                try { cant = Integer.parseInt(txtCantidad[i].getText().trim()); }
                catch (Exception ex) { cant = 0; }
                if (cant <= 0) continue;

                boolean esPerecible = productos.stream()
                    .filter(p -> p.getId() == d.getIdProducto())
                    .findFirst().map(Producto::isEsPerecible).orElse(false);

                String numeroLote = null;
                LocalDate fechaVenc = null;
                if (esPerecible) {
                    numeroLote = txtLote[i].getText().trim();
                    String strVenc = txtVenc[i].getText().trim();
                    if (numeroLote.isEmpty() || strVenc.isEmpty()) {
                        JOptionPane.showMessageDialog(this,
                            "Producto perecible requiere número de lote y fecha de vencimiento.",
                            "Datos incompletos", JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    try { fechaVenc = LocalDate.parse(strVenc, fmt); }
                    catch (Exception ex) {
                        JOptionPane.showMessageDialog(this,
                            "Fecha de vencimiento inválida. Use dd/MM/yyyy.", "Error", JOptionPane.ERROR_MESSAGE);
                        return;
                    }
                }

                Producto prod = productos.stream().filter(p -> p.getId() == d.getIdProducto())
                    .findFirst().orElse(null);
                BigDecimal costo = prod != null && prod.getCostoPromedio().signum() > 0
                    ? prod.getCostoPromedio() : d.getCostoUnitario();

                lineas.add(new LineaRecepcion(d.getId(), d.getIdProducto(), cant, costo, numeroLote, fechaVenc));
            }

            if (lineas.isEmpty()) {
                JOptionPane.showMessageDialog(this, "Ingrese al menos una línea con cantidad > 0.");
                return;
            }

            LocalDate fechaVencCxP = null;
            try {
                String strVencCxP = txtVencCxP.getText().trim();
                if (!strVencCxP.isEmpty())
                    fechaVencCxP = LocalDate.parse(strVencCxP, DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            } catch (Exception ignored) {}

            ResultadoCompras res = ComprasController.registrarRecepcion(
                token, oc.getId(), txtObservacion.getText(), lineas, fechaVencCxP);

            if (res.fueExitoso()) {
                registrado = true;
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Recepción registrada", JOptionPane.INFORMATION_MESSAGE);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        boolean fueRegistrado() { return registrado; }
    }
}

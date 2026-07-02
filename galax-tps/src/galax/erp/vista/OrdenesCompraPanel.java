package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * OrdenesCompraPanel — pestaña "Órdenes de compra" del módulo Compras
 * (Must RF-COM-02), espejo de galax_ordenes_compra_lista.html. Panel in-shell:
 * reemplaza a los antiguos JFrames OrdenesCompraView y AprobacionOrdenesView.
 *
 * LISTA ÚNICA CON ACCIONES POR ROL: la bandeja de aprobación del Gerente ya no es
 * una ventana aparte — sobre una OC en PENDIENTE_APROBACION, el Gerente ve los
 * botones Aprobar / Rechazar (espejo de galax_aprobacion_ordenes_bandeja +
 * _detalle); el filtro "PENDIENTE_APROBACION" hace de bandeja. Admin y Gerente
 * crean órdenes; la regla del umbral la aplica ComprasController.
 */
public class OrdenesCompraPanel extends JPanel {

    private static final String[] ESTADOS_FILTRO = {
        "Todos", OrdenCompra.BORRADOR, OrdenCompra.PENDIENTE_APROBACION,
        OrdenCompra.APROBADA, OrdenCompra.ENVIADA,
        OrdenCompra.RECIBIDA_PARCIAL, OrdenCompra.RECIBIDA_TOTAL,
        OrdenCompra.RECHAZADA, OrdenCompra.ANULADA
    };

    private final String token;
    private final boolean esGerente;
    private final boolean puedeCrear;   // Admin o Gerente

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JComboBox<String> cboFiltro;
    private JLabel labelMensaje;
    private JButton btnAprobar, btnRechazar;

    private List<OrdenCompra> ordenesCargadas = List.of();
    private List<Proveedor> proveedores = List.of();

    public OrdenesCompraPanel(String token) {
        this.token      = token;
        this.esGerente  = GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);
        this.puedeCrear = esGerente || GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);
        add(construirPie(),   BorderLayout.SOUTH);

        proveedores = ComprasController.listarProveedores(token);
        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Órdenes de compra");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filtros.setOpaque(false);
        JLabel lblEstado = new JLabel("Estado:");
        lblEstado.setFont(GalaxTheme.FUENTE_BODY);
        lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        cboFiltro = new JComboBox<>(ESTADOS_FILTRO);
        cboFiltro.setFont(GalaxTheme.FUENTE_BODY);
        cboFiltro.addActionListener(e -> cargar());
        filtros.add(lblEstado);
        filtros.add(cboFiltro);
        if (esGerente) {
            // Atajo de bandeja: salta directo a las órdenes que esperan su decisión.
            JButton btnBandeja = GalaxTheme.botonSecundario("Por aprobar");
            btnBandeja.addActionListener(e -> cboFiltro.setSelectedItem(OrdenCompra.PENDIENTE_APROBACION));
            filtros.add(btnBandeja);
        }

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar");
        btnRefrescar.addActionListener(e -> cargar());
        derecha.add(btnRefrescar);
        if (puedeCrear) {
            JButton btnNueva = GalaxTheme.botonPrimario("Nueva OC");
            btnNueva.addActionListener(e -> abrirEditorOC());
            derecha.add(btnNueva);
        }

        JPanel izquierda = new JPanel(new FlowLayout(FlowLayout.LEFT, 14, 0));
        izquierda.setOpaque(false);
        izquierda.add(titulo);
        izquierda.add(filtros);

        barra.add(izquierda, BorderLayout.WEST);
        barra.add(derecha,   BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"N° OC", "Proveedor", "Fecha emisión", "Total (S/)", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {60, 300, 130, 100, 160};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        tabla.getSelectionModel().addListSelectionListener(e -> actualizarAcciones());
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) verDetalle();
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    private JComponent construirPie() {
        JPanel pie = new JPanel(new BorderLayout());
        pie.setOpaque(false);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        pie.add(labelMensaje, BorderLayout.WEST);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        acciones.setOpaque(false);
        JButton btnDetalle = GalaxTheme.botonGhost("Ver detalle");
        btnDetalle.addActionListener(e -> verDetalle());
        acciones.add(btnDetalle);
        if (esGerente) {
            // Resolución de la OC: solo aparece habilitada sobre PENDIENTE_APROBACION.
            btnRechazar = GalaxTheme.botonCritico("Rechazar");
            btnRechazar.addActionListener(e -> resolver(false));
            btnRechazar.setEnabled(false);
            btnAprobar = GalaxTheme.botonPrimario("Aprobar");
            btnAprobar.addActionListener(e -> resolver(true));
            btnAprobar.setEnabled(false);
            acciones.add(btnRechazar);
            acciones.add(btnAprobar);
        }
        pie.add(acciones, BorderLayout.EAST);
        return pie;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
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
            modeloTabla.addRow(new Object[]{
                "OC-" + oc.getId(), nombreProveedor(oc.getIdProveedor()),
                oc.getFechaEmision() != null ? oc.getFechaEmision().format(fmt) : "—",
                Fmt.dec(oc.getTotal()),
                oc.getEstado()
            });
        }
        long porAprobar = ordenesCargadas.stream()
            .filter(oc -> oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION)).count();
        labelMensaje.setText(ordenesCargadas.size() + " orden(es)"
            + (esGerente && porAprobar > 0 ? "  ·  " + porAprobar + " esperando su aprobación" : ""));
        actualizarAcciones();
    }

    /** Habilita Aprobar/Rechazar solo para el Gerente sobre una OC pendiente. */
    private void actualizarAcciones() {
        if (btnAprobar == null) return;
        OrdenCompra oc = seleccionada();
        boolean pendiente = oc != null && oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION);
        btnAprobar.setEnabled(pendiente);
        btnRechazar.setEnabled(pendiente);
    }

    private OrdenCompra seleccionada() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= ordenesCargadas.size()) return null;
        return ordenesCargadas.get(fila);
    }

    private String nombreProveedor(int idProv) {
        return proveedores.stream()
            .filter(p -> p.getId() == idProv)
            .findFirst().map(Proveedor::getRazonSocial).orElse("ID " + idProv);
    }

    // ── Acciones ─────────────────────────────────────────────────────────────

    private void verDetalle() {
        OrdenCompra oc = seleccionada();
        if (oc == null) { labelMensaje.setText("Seleccione una orden primero."); return; }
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
            sb.append("  - ").append(nombreProd)
              .append("  x ").append(d.getCantidad())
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
        if (proveedores.isEmpty()) proveedores = ComprasController.listarProveedores(token);
        Window owner = SwingUtilities.getWindowAncestor(this);
        OrdenCompraEditorDialog dlg = new OrdenCompraEditorDialog(owner, token, proveedores);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) cargar();
    }

    /** GERENTE aprueba o rechaza la OC seleccionada (RF-COM-02: rechazo con motivo). */
    private void resolver(boolean aprobar) {
        OrdenCompra oc = seleccionada();
        if (oc == null) { labelMensaje.setText("Seleccione una orden primero."); return; }

        String observacion = null;
        if (!aprobar) {
            observacion = JOptionPane.showInputDialog(this,
                "Ingrese el motivo del rechazo (obligatorio):",
                "Rechazar OC-" + oc.getId(), JOptionPane.WARNING_MESSAGE);
            if (observacion == null || observacion.isBlank()) return; // canceló
        } else {
            int conf = JOptionPane.showConfirmDialog(this,
                "¿Aprobar OC-" + oc.getId() + " por S/ " + oc.getTotal().setScale(2) + "?",
                "Confirmar aprobación", JOptionPane.YES_NO_OPTION);
            if (conf != JOptionPane.YES_OPTION) return;
        }

        ResultadoCompras res = ComprasController.resolverOrden(token, oc.getId(), aprobar, observacion);
        if (res.fueExitoso()) {
            labelMensaje.setText(res.getMensaje());
            cargar();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}

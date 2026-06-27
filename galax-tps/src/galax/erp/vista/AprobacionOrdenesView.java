package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.controlador.InventarioController;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * AprobacionOrdenesView — bandeja del Gerente para aprobar o rechazar
 * órdenes de compra que superan el umbral (RF-COM-02).
 * Exclusivo para el rol GERENTE.
 */
public class AprobacionOrdenesView extends JFrame {

    private final String token;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private List<OrdenCompra> ordenesPendientes;
    private List<Proveedor> proveedores;

    public AprobacionOrdenesView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Aprobación de órdenes de compra");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(960, 560);
        setMinimumSize(new Dimension(820, 440));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirTabla(), BorderLayout.CENTER);
        cuerpo.add(construirBotonesAccion(), BorderLayout.SOUTH);
        add(cuerpo, BorderLayout.CENTER);

        JLabel status = GalaxTheme.crearStatusBar("  Solo se muestran órdenes PENDIENTE_APROBACION  ·  Esc cerrar");
        add(status, BorderLayout.SOUTH);

        proveedores = ComprasController.listarProveedores(token);
        cargarTabla();

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (!isActive() || e.getID() != java.awt.event.KeyEvent.KEY_PRESSED) return false;
            if (e.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) { dispose(); return true; }
            return false;
        });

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
        JLabel titulo = new JLabel("Bandeja de aprobación — Órdenes de compra");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar");
        btnRefrescar.addActionListener(e -> cargarTabla());
        header.add(titulo, BorderLayout.WEST);
        header.add(btnRefrescar, BorderLayout.EAST);
        p.add(acento, BorderLayout.NORTH);
        p.add(header, BorderLayout.CENTER);
        return p;
    }

    private JScrollPane construirTabla() {
        String[] cols = {"N° OC", "Proveedor", "Fecha", "Total (S/)", "Creada por"};
        modeloTabla = new DefaultTableModel(cols, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(26);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(60);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(280);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(130);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(100);

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        return scroll;
    }

    private JPanel construirBotonesAccion() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 8));
        p.setOpaque(false);

        JButton btnDetalle = GalaxTheme.botonGhost("Ver detalle");
        btnDetalle.addActionListener(e -> verDetalle());

        JButton btnAprobar = GalaxTheme.botonPrimario("Aprobar");
        btnAprobar.addActionListener(e -> resolver(true));

        JButton btnRechazar = GalaxTheme.botonCritico("Rechazar");
        btnRechazar.addActionListener(e -> resolver(false));

        p.add(btnDetalle);
        p.add(btnRechazar);
        p.add(btnAprobar);
        return p;
    }

    private void cargarTabla() {
        modeloTabla.setRowCount(0);
        ordenesPendientes = ComprasController.listarOrdenesPendientesAprobacion(token);
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (OrdenCompra oc : ordenesPendientes) {
            modeloTabla.addRow(new Object[]{
                "OC-" + oc.getId(),
                nombreProveedor(oc.getIdProveedor()),
                oc.getFechaEmision() != null ? oc.getFechaEmision().format(fmt) : "—",
                "S/ " + oc.getTotal().setScale(2),
                "ID " + oc.getIdUsuarioCrea()
            });
        }
    }

    private String nombreProveedor(int idProv) {
        return proveedores.stream()
            .filter(p -> p.getId() == idProv)
            .findFirst().map(Proveedor::getRazonSocial).orElse("ID " + idProv);
    }

    private void verDetalle() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una orden."); return; }
        OrdenCompra oc = ordenesPendientes.get(fila);
        List<DetalleOrdenCompra> detalles = ComprasController.listarDetallesOrden(token, oc.getId());
        List<Producto> productos = InventarioController.listarProductos(token);

        StringBuilder sb = new StringBuilder();
        sb.append("OC-").append(oc.getId()).append("  —  ").append(nombreProveedor(oc.getIdProveedor()))
          .append("\nTotal: S/ ").append(oc.getTotal().setScale(2))
          .append("\n\nLÍNEAS:\n");
        for (DetalleOrdenCompra d : detalles) {
            String nombre = productos.stream().filter(p -> p.getId() == d.getIdProducto())
                .findFirst().map(Producto::getNombre).orElse("ID " + d.getIdProducto());
            sb.append("  • ").append(nombre)
              .append("  ×  ").append(d.getCantidad())
              .append("  @ S/ ").append(d.getCostoUnitario().setScale(2))
              .append("  = S/ ").append(d.getCostoUnitario().multiply(
                  java.math.BigDecimal.valueOf(d.getCantidad())).setScale(2)).append("\n");
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setFont(GalaxTheme.FUENTE_MONO);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(540, 260));
        JOptionPane.showMessageDialog(this, sp, "Detalle de la orden", JOptionPane.PLAIN_MESSAGE);
    }

    private void resolver(boolean aprobar) {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione una orden."); return; }
        OrdenCompra oc = ordenesPendientes.get(fila);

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
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Listo", JOptionPane.INFORMATION_MESSAGE);
            cargarTabla();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}

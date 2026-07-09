package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * RecepcionPanel — pestaña "Recepción" del módulo Compras (Should RF-COM-03).
 * Bandeja de trabajo: lista SOLO las órdenes recibibles (APROBADA, ENVIADA o
 * RECIBIDA_PARCIAL) con su avance de unidades; "Recibir" abre el diálogo modal
 * {@link RecepcionMercaderiaDialog} (espejo de galax_recepcion_mercaderia.html),
 * que registra la recepción TRANSACCIONAL: entrada de stock (núcleo compartido
 * con el ingreso directo de M2) + detalle de recepción + cantidad_recibida +
 * estado de la OC + cuenta por pagar si el proveedor es a crédito.
 *
 * Admin y Gerente reciben; el resto solo consulta la bandeja.
 */
public class RecepcionPanel extends JPanel {

    private final String token;
    private final boolean puedeRecibir;   // Admin o Gerente

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;

    private List<OrdenCompra> recibibles = List.of();
    private List<Proveedor> proveedores = List.of();

    public RecepcionPanel(String token) {
        this.token        = token;
        this.puedeRecibir = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)
                         || GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);
        add(construirPie(),   BorderLayout.SOUTH);

        proveedores = ComprasController.listarProveedores(token);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) cargar();
        });
        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel titulo = new JLabel("Recepción de mercadería");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel sub = new JLabel("Órdenes listas para recibir (aprobadas, enviadas o con recepción parcial). Al confirmar se recalcula el costo promedio.");
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setBorder(new EmptyBorder(2, 0, 0, 3));
        izq.add(titulo);
        izq.add(sub);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        JButton btnRefrescar = GalaxTheme.botonSecundario("Actualizar");
        btnRefrescar.setIcon(Iconos.gris("rotate", 13));
        btnRefrescar.setIconTextGap(6);
        btnRefrescar.addActionListener(e -> cargar());
        der.add(btnRefrescar);
        if (puedeRecibir) {
            JButton btnRecibir = GalaxTheme.botonPrimario("Recibir");
            btnRecibir.addActionListener(e -> abrirRecepcion());
            der.add(btnRecibir);
        }

        barra.add(izq, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"N° OC", "Proveedor", "Fecha emisión", "Total (S/)", "Avance (u.)", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {60, 280, 130, 100, 110, 150};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        if (puedeRecibir) {
            tabla.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (e.getClickCount() == 2) abrirRecepcion();
                }
            });
        }

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    private JComponent construirPie() {
        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        return labelMensaje;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
        modeloTabla.setRowCount(0);
        recibibles = ComprasController.listarOrdenes(token).stream()
            .filter(oc -> oc.getEstado().equals(OrdenCompra.APROBADA)
                       || oc.getEstado().equals(OrdenCompra.ENVIADA)
                       || oc.getEstado().equals(OrdenCompra.RECIBIDA_PARCIAL))
            .collect(Collectors.toList());

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
        for (OrdenCompra oc : recibibles) {
            // Avance de unidades recibidas vs. pedidas (todas las líneas de la OC).
            List<DetalleOrdenCompra> dets = ComprasController.listarDetallesOrden(token, oc.getId());
            int pedido = dets.stream().mapToInt(DetalleOrdenCompra::getCantidad).sum();
            int recibido = dets.stream().mapToInt(DetalleOrdenCompra::getCantidadRecibida).sum();

            modeloTabla.addRow(new Object[]{
                "OC-" + oc.getId(),
                nombreProveedor(oc.getIdProveedor()),
                oc.getFechaEmision() != null ? oc.getFechaEmision().format(fmt) : "—",
                Fmt.dec(oc.getTotal()),
                recibido + " / " + pedido,
                oc.getEstado()
            });
        }
        labelMensaje.setText(recibibles.size() + " orden(es) por recibir"
            + (puedeRecibir ? "  ·  doble clic o botón «Recibir»" : "  ·  solo consulta"));
    }

    private String nombreProveedor(int idProv) {
        return proveedores.stream()
            .filter(p -> p.getId() == idProv)
            .findFirst().map(Proveedor::getRazonSocial).orElse("ID " + idProv);
    }

    private void abrirRecepcion() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= recibibles.size()) {
            labelMensaje.setText("Seleccione una orden primero.");
            return;
        }
        OrdenCompra oc = recibibles.get(fila);
        Proveedor prov = proveedores.stream()
            .filter(p -> p.getId() == oc.getIdProveedor()).findFirst().orElse(null);
        Window owner = SwingUtilities.getWindowAncestor(this);
        RecepcionMercaderiaDialog dlg = new RecepcionMercaderiaDialog(owner, token, oc, prov);
        dlg.setVisible(true);
        if (dlg.fueRegistrado()) cargar();
    }
}

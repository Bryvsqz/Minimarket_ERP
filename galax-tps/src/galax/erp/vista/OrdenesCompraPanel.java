package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;
import java.awt.*;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OrdenesCompraPanel — pestaña "Órdenes de compra" del módulo Compras
 * (Must RF-COM-02), espejo 1:1 de galax_ordenes_compra_lista.html: búsqueda en
 * vivo por número o proveedor + filtro por estado + tabla con badges y acción
 * por fila (✎ reabre un BORRADOR en el editor; Ver muestra el detalle tipo
 * ticket). La lista se recarga sola al volver a la pestaña.
 *
 * LISTA ÚNICA CON ACCIONES POR ROL: la bandeja de aprobación del Gerente ya no es
 * una ventana aparte — sobre una OC en PENDIENTE_APROBACION, el Gerente ve los
 * botones Aprobar / Rechazar; el filtro "Por aprobar" hace de bandeja.
 */
public class OrdenesCompraPanel extends JPanel {

    private static final String[] FILTRO_LABELS = {
        "Todos los estados", "Borrador", "Por aprobar", "Aprobada", "Enviada",
        "Recibida parcial", "Recibida", "Rechazada", "Anulada"
    };
    private static final String[] FILTRO_RAW = {
        null, OrdenCompra.BORRADOR, OrdenCompra.PENDIENTE_APROBACION,
        OrdenCompra.APROBADA, OrdenCompra.ENVIADA,
        OrdenCompra.RECIBIDA_PARCIAL, OrdenCompra.RECIBIDA_TOTAL,
        OrdenCompra.RECHAZADA, OrdenCompra.ANULADA
    };

    private static final int COL_ESTADO = 4;
    private static final int COL_ACCION = 5;
    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final boolean esGerente;
    private final boolean puedeCrear;   // Admin o Gerente

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private JComboBox<String> cboFiltro;
    private JLabel labelMensaje;
    private JButton btnAprobar, btnRechazar, btnAnular;

    private List<OrdenCompra> todas = List.of();
    /** Órdenes visibles, alineadas 1:1 con las filas de la tabla. */
    private final List<OrdenCompra> filtradas = new ArrayList<>();
    private List<Proveedor> proveedores = List.of();
    private Map<Integer, String> nombresProductos;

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

        cargar();
        // Recarga al volver a la pestaña: recepciones y aprobaciones cambian estados.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) cargar();
        });
    }

    /** Barra del mockup: búsqueda (flexible) + filtro por estado + Nueva orden. */
    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(8, 0));
        barra.setOpaque(false);

        campoBusqueda = new JTextField();
        GalaxTheme.estilizarCampo(campoBusqueda);
        campoBusqueda.putClientProperty("JTextField.placeholderText", "Buscar por número o proveedor…");
        campoBusqueda.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filtrar(); }
            public void removeUpdate(DocumentEvent e) { filtrar(); }
            public void changedUpdate(DocumentEvent e) { filtrar(); }
        });

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        cboFiltro = new JComboBox<>(FILTRO_LABELS);
        cboFiltro.setFont(GalaxTheme.FUENTE_BODY);
        cboFiltro.addActionListener(e -> filtrar());
        derecha.add(cboFiltro);
        if (puedeCrear) {
            JButton btnNueva = GalaxTheme.botonPrimario("Nueva orden");
            btnNueva.addActionListener(e -> abrirEditorOC(null));
            derecha.add(btnNueva);
        }

        barra.add(campoBusqueda, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"N°", "Proveedor", "Fecha", "Total", "Estado", ""}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {64, 280, 90, 100, 116, 44};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer gris = new DefaultTableCellRenderer();
        gris.setForeground(GalaxTheme.ACCION_SECUNDARIA);
        tabla.getColumnModel().getColumn(0).setCellRenderer(gris);
        tabla.getColumnModel().getColumn(2).setCellRenderer(gris);
        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(COL_ESTADO).setCellRenderer(new EstadoRenderer());
        tabla.getColumnModel().getColumn(COL_ACCION).setCellRenderer(new AccionRenderer());

        tabla.getSelectionModel().addListSelectionListener(e -> actualizarAcciones());
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila < 0 || fila >= filtradas.size()) return;
                int col = tabla.columnAtPoint(e.getPoint());
                if (col == COL_ACCION || e.getClickCount() == 2) abrirFila(filtradas.get(fila));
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

        if (puedeCrear) {
            JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            acciones.setOpaque(false);
            // Ciclo de vida: anular una OC sin recepciones (o eliminar un borrador).
            btnAnular = GalaxTheme.botonSecundario("Anular");
            btnAnular.addActionListener(e -> anular());
            btnAnular.setEnabled(false);
            acciones.add(btnAnular);
            if (esGerente) {
                // Resolución de la OC: solo habilitada sobre PENDIENTE_APROBACION.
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
        }
        return pie;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void cargar() {
        proveedores = ComprasController.listarProveedores(token);
        todas = ComprasController.listarOrdenes(token);
        filtrar();
    }

    private void filtrar() {
        String q = campoBusqueda.getText().trim().toLowerCase();
        String raw = FILTRO_RAW[cboFiltro.getSelectedIndex()];
        modeloTabla.setRowCount(0);
        filtradas.clear();
        for (OrdenCompra oc : todas) {
            if (raw != null && !oc.getEstado().equals(raw)) continue;
            String numero = String.format("oc-%04d", oc.getId());
            String proveedor = nombreProveedor(oc.getIdProveedor()).toLowerCase();
            if (!q.isEmpty() && !numero.contains(q)
                && !String.valueOf(oc.getId()).contains(q)
                && !proveedor.contains(q)) continue;
            filtradas.add(oc);
            modeloTabla.addRow(new Object[]{
                String.format("OC-%04d", oc.getId()),
                nombreProveedor(oc.getIdProveedor()),
                oc.getFechaEmision() != null ? oc.getFechaEmision().format(FMT_FECHA) : "—",
                Fmt.soles(oc.getTotal()),
                oc.getEstado(), ""
            });
        }
        long porAprobar = filtradas.stream()
            .filter(oc -> oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION)).count();
        labelMensaje.setText(filtradas.size() + " orden(es)"
            + (esGerente && porAprobar > 0 ? "  ·  " + porAprobar + " esperando su aprobación" : ""));
        actualizarAcciones();
    }

    /** Habilita Aprobar/Rechazar (Gerente, OC pendiente) y Anular (OC sin recepciones). */
    private void actualizarAcciones() {
        OrdenCompra oc = seleccionada();
        if (btnAprobar != null) {
            boolean pendiente = oc != null && oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION);
            btnAprobar.setEnabled(pendiente);
            btnRechazar.setEnabled(pendiente);
        }
        if (btnAnular != null) {
            btnAnular.setEnabled(oc != null && esAnulable(oc.getEstado()));
            btnAnular.setText(oc != null && oc.getEstado().equals(OrdenCompra.BORRADOR)
                ? "Eliminar borrador" : "Anular");
        }
    }

    /** Estados desde los que la OC aún puede anularse (nunca con mercadería recibida). */
    private static boolean esAnulable(String estado) {
        return estado.equals(OrdenCompra.BORRADOR)
            || estado.equals(OrdenCompra.PENDIENTE_APROBACION)
            || estado.equals(OrdenCompra.APROBADA)
            || estado.equals(OrdenCompra.ENVIADA);
    }

    private OrdenCompra seleccionada() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= filtradas.size()) return null;
        return filtradas.get(fila);
    }

    private Proveedor proveedorDe(int idProv) {
        return proveedores.stream().filter(p -> p.getId() == idProv).findFirst().orElse(null);
    }

    private String nombreProveedor(int idProv) {
        Proveedor p = proveedorDe(idProv);
        return p != null ? p.getRazonSocial() : "ID " + idProv;
    }

    // ── Acciones ─────────────────────────────────────────────────────────────

    /** ✎ sobre un BORRADOR lo reabre en el editor; el resto muestra el detalle. */
    private void abrirFila(OrdenCompra oc) {
        if (oc.getEstado().equals(OrdenCompra.BORRADOR) && puedeCrear) abrirEditorOC(oc);
        else verDetalle(oc);
    }

    /** Detalle compacto tipo ticket (reemplaza al antiguo JOptionPane ancho). */
    private void verDetalle(OrdenCompra oc) {
        if (nombresProductos == null) {
            nombresProductos = new HashMap<>();
            for (Producto p : InventarioController.listarProductos(token))
                nombresProductos.put(p.getId(), p.getNombre());
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        DetalleOcTicketDialog dlg = new DetalleOcTicketDialog(owner, token, oc,
            proveedorDe(oc.getIdProveedor()), nombresProductos);
        dlg.setVisible(true);
        if (dlg.fueEstadoCambiado()) cargar();   // APROBADA → ENVIADA al exportar el PDF
    }

    private void abrirEditorOC(OrdenCompra borrador) {
        if (proveedores.isEmpty()) proveedores = ComprasController.listarProveedores(token);
        if (proveedores.isEmpty()) { labelMensaje.setText("Registre un proveedor primero."); return; }
        Window owner = SwingUtilities.getWindowAncestor(this);
        OrdenCompraEditorDialog dlg = new OrdenCompraEditorDialog(owner, token, proveedores, borrador);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) {
            cargar();
            labelMensaje.setText(dlg.getMensajeResultado());
        }
    }

    /** Anula la OC seleccionada (con motivo) o elimina el borrador (RF-COM-02). */
    private void anular() {
        OrdenCompra oc = seleccionada();
        if (oc == null) { labelMensaje.setText("Seleccione una orden primero."); return; }

        ResultadoCompras res;
        if (oc.getEstado().equals(OrdenCompra.BORRADOR)) {
            int conf = JOptionPane.showConfirmDialog(this,
                "¿Eliminar el borrador OC-" + oc.getId() + "? Esta acción no se puede deshacer.",
                "Eliminar borrador", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (conf != JOptionPane.YES_OPTION) return;
            res = ComprasController.eliminarBorrador(token, oc.getId());
        } else {
            String motivo = JOptionPane.showInputDialog(this,
                "Ingrese el motivo de anulación (obligatorio):",
                "Anular OC-" + oc.getId(), JOptionPane.WARNING_MESSAGE);
            if (motivo == null || motivo.isBlank()) return; // canceló
            res = ComprasController.anularOrden(token, oc.getId(), motivo.trim());
        }
        if (res.fueExitoso()) {
            labelMensaje.setText(res.getMensaje());
            cargar();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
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

    // ── Renderers ────────────────────────────────────────────────────────────

    /** Badge de estado con la paleta del mockup. */
    private class EstadoRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            String estado = String.valueOf(v);
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            wrap.add(Componentes.pill(EstadosOc.etiqueta(estado),
                EstadosOc.fg(estado), EstadosOc.bg(estado)));
            return wrap;
        }
    }

    /** Acción por fila: ✎ (editar borrador) o "Ver" (detalle tipo ticket). */
    private class AccionRenderer implements TableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object v,
                boolean sel, boolean foc, int fila, int col) {
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 7));
            wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
            if (fila < filtradas.size()) {
                boolean borrador = filtradas.get(fila).getEstado().equals(OrdenCompra.BORRADOR);
                JLabel l = new JLabel(borrador && puedeCrear ? "✎" : "Ver");
                l.setFont(borrador && puedeCrear
                    ? new Font("Segoe UI", Font.PLAIN, 14) : GalaxTheme.FUENTE_CAPTION);
                l.setForeground(borrador && puedeCrear
                    ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.ACCION_PRIMARIA);
                l.setToolTipText(borrador && puedeCrear ? "Editar borrador" : "Ver detalle");
                wrap.add(l);
            }
            return wrap;
        }
    }
}

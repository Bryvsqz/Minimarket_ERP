package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.erp.dominio.ProductoProveedor;
import galax.erp.dominio.Proveedor;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * OrdenCompraEditorDialog — editor de una OC (RF-COM-02), espejo 1:1 de
 * galax_orden_compra_editor.html: badge "Borrador", proveedor con su RUC y
 * condición debajo, fecha de emisión, líneas con costo unitario EDITABLE (el
 * precio lo pone el proveedor; el costo promedio se prellena como sugerencia)
 * y subtotal calculado, total grande y aviso de umbral dinámico.
 * Crea órdenes nuevas o reabre BORRADORES (icono ✎ de la lista). Los botones
 * siguen el flujo del mockup: Guardar borrador · Enviar (sobre el umbral queda
 * pendiente del Gerente; debajo se aprueba automáticamente).
 */
public class OrdenCompraEditorDialog extends JDialog {

    private static final Color LABEL    = GalaxTheme.ACCION_SECUNDARIA;   // #495057
    private static final Color AMBAR_BG = new Color(0xFA, 0xEE, 0xDA);
    private static final Color AMBAR_FG = new Color(0x85, 0x4F, 0x0B);

    private final String token;
    private final List<Proveedor> proveedores;
    private final OrdenCompra borrador;    // null = orden nueva
    private final BigDecimal umbral;

    private boolean guardado = false;
    private String mensajeResultado = "";

    private JComboBox<Proveedor> cboProveedor;
    private JLabel lblInfoProveedor, lblTotal, lblAviso, labelError;
    private JPanel panelAviso;
    private DefaultTableModel modeloLineas;
    private JTable tablaLineas;

    /** Catálogo activo completo (resuelve líneas existentes) e índice por id. */
    private final Map<String, Producto> productosPorNombre = new LinkedHashMap<>();
    private final Map<Integer, Producto> productosPorId = new LinkedHashMap<>();
    /** Subconjunto que suministra el proveedor seleccionado (poblado del combo de la columna Producto). */
    private final Map<String, Producto> productosDelProveedor = new LinkedHashMap<>();
    private JComboBox<String> comboProd;
    private boolean cuerpoListo = false;
    private boolean recalculando = false;
    /** Índices de filas con cantidad o costo inválidos: bloquean el guardado. */
    private final java.util.Set<Integer> filasInvalidas = new java.util.LinkedHashSet<>();

    public OrdenCompraEditorDialog(Window owner, String token, List<Proveedor> proveedores) {
        this(owner, token, proveedores, null);
    }

    public OrdenCompraEditorDialog(Window owner, String token, List<Proveedor> proveedores,
                                   OrdenCompra borrador) {
        super(owner, borrador == null ? "Nueva orden de compra" : "Editar orden de compra",
              ModalityType.APPLICATION_MODAL);
        this.token       = token;
        this.proveedores = proveedores;
        this.borrador    = borrador;
        this.umbral      = ComprasController.obtenerUmbralPublico(token);

        for (Producto p : InventarioController.listarProductos(token)) {
            productosPorId.put(p.getId(), p);
            if ("ACTIVO".equals(p.getEstado())) productosPorNombre.put(p.getNombre(), p);
        }

        setSize(600, 560);
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        if (borrador != null) cargarLineasDelBorrador();
        recalcular();
    }

    // ── Cabecera: franja + título + badge Borrador + cerrar ─────────────────

    private JComponent construirCabecera() {
        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel franja = new JPanel();
        franja.setBackground(GalaxTheme.ACCION_PRIMARIA);
        franja.setMaximumSize(new Dimension(Integer.MAX_VALUE, 4));
        franja.setPreferredSize(new Dimension(10, 4));
        norte.add(franja);

        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(GalaxTheme.FONDO_PANEL);
        head.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(11, 18, 11, 18)));
        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        izq.setOpaque(false);
        JLabel titulo = new JLabel(getTitle());
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        izq.add(titulo);
        izq.add(Componentes.pill("Borrador", GalaxTheme.TEXTO_SECUNDARIO, new Color(0xF1, 0xF2, 0xF4)));
        head.add(izq, BorderLayout.WEST);
        norte.add(head);
        return norte;
    }

    // ── Cuerpo ───────────────────────────────────────────────────────────────

    private JComponent construirCuerpo() {
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(13, 18, 8, 18));

        // Fila proveedor + fecha de emisión
        cboProveedor = new JComboBox<>(proveedores.stream()
            .filter(p -> Proveedor.ESTADO_ACTIVO.equals(p.getEstado()) || esDelBorrador(p))
            .toArray(Proveedor[]::new));
        cboProveedor.setFont(GalaxTheme.FUENTE_BODY);
        cboProveedor.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                super.getListCellRendererComponent(l, v, i, s, f);
                if (v instanceof Proveedor) setText(((Proveedor) v).getRazonSocial());
                return this;
            }
        });
        cboProveedor.addActionListener(e -> actualizarInfoProveedor());

        lblInfoProveedor = new JLabel(" ");
        lblInfoProveedor.setFont(GalaxTheme.FUENTE_CAPTION);
        lblInfoProveedor.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        JPanel colProv = new JPanel();
        colProv.setLayout(new BoxLayout(colProv, BoxLayout.Y_AXIS));
        colProv.setOpaque(false);
        colProv.add(etiqueta("Proveedor *"));
        colProv.add(Box.createRigidArea(new Dimension(0, 4)));
        cboProveedor.setAlignmentX(Component.LEFT_ALIGNMENT);
        cboProveedor.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        colProv.add(cboProveedor);
        colProv.add(Box.createRigidArea(new Dimension(0, 3)));
        lblInfoProveedor.setAlignmentX(Component.LEFT_ALIGNMENT);
        colProv.add(lblInfoProveedor);

        JTextField txtFecha = new JTextField();
        GalaxTheme.estilizarCampo(txtFecha);
        LocalDate fecha = (borrador != null && borrador.getFechaEmision() != null)
            ? borrador.getFechaEmision().toLocalDate() : LocalDate.now();
        txtFecha.setText(fecha.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        txtFecha.setEditable(false);   // la asigna la BD al crear (DEFAULT now())
        JPanel colFecha = new JPanel();
        colFecha.setLayout(new BoxLayout(colFecha, BoxLayout.Y_AXIS));
        colFecha.setOpaque(false);
        colFecha.add(etiqueta("Fecha de emisión"));
        colFecha.add(Box.createRigidArea(new Dimension(0, 4)));
        txtFecha.setAlignmentX(Component.LEFT_ALIGNMENT);
        txtFecha.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        colFecha.add(txtFecha);

        JPanel filaCab = new JPanel(new BorderLayout(12, 0));
        filaCab.setOpaque(false);
        filaCab.setAlignmentX(Component.LEFT_ALIGNMENT);
        colFecha.setPreferredSize(new Dimension(150, 60));
        filaCab.add(colProv, BorderLayout.CENTER);
        filaCab.add(colFecha, BorderLayout.EAST);
        filaCab.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));
        cuerpo.add(filaCab);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));

        // "Detalle de la orden" + link Agregar producto
        JPanel encTabla = new JPanel(new BorderLayout());
        encTabla.setOpaque(false);
        encTabla.setAlignmentX(Component.LEFT_ALIGNMENT);
        encTabla.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        JLabel cap = new JLabel("Detalle de la orden");
        cap.setFont(GalaxTheme.FUENTE_CAPTION);
        cap.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        encTabla.add(cap, BorderLayout.WEST);
        JLabel link = new JLabel("+ Agregar producto");
        link.setFont(GalaxTheme.FUENTE_CAPTION);
        link.setForeground(GalaxTheme.ACCION_PRIMARIA);
        link.setCursor(new Cursor(Cursor.HAND_CURSOR));
        link.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { agregarLinea(); }
        });
        encTabla.add(link, BorderLayout.EAST);
        cuerpo.add(encTabla);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 7)));

        cuerpo.add(construirTabla());
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));

        // Total de la orden
        JPanel filaTotal = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        filaTotal.setOpaque(false);
        filaTotal.setAlignmentX(Component.LEFT_ALIGNMENT);
        filaTotal.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        JLabel lblCapTotal = new JLabel("Total de la orden");
        lblCapTotal.setFont(GalaxTheme.FUENTE_BODY);
        lblCapTotal.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblTotal = new JLabel("S/ 0.00");
        lblTotal.setFont(new Font("Segoe UI", Font.PLAIN, 22));
        lblTotal.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        filaTotal.add(lblCapTotal);
        filaTotal.add(lblTotal);
        cuerpo.add(filaTotal);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 8)));

        // Aviso de umbral (dinámico)
        panelAviso = new JPanel(new BorderLayout());
        panelAviso.setBorder(new EmptyBorder(10, 12, 10, 12));
        panelAviso.setAlignmentX(Component.LEFT_ALIGNMENT);
        panelAviso.setMaximumSize(new Dimension(Integer.MAX_VALUE, 56));
        lblAviso = new JLabel();
        lblAviso.setFont(GalaxTheme.FUENTE_CAPTION);
        panelAviso.add(lblAviso, BorderLayout.CENTER);
        cuerpo.add(panelAviso);

        labelError = new JLabel(" ");
        labelError.setFont(GalaxTheme.FUENTE_CAPTION);
        labelError.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelError.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 6)));
        cuerpo.add(labelError);

        actualizarInfoProveedor();
        if (borrador != null) {
            seleccionarProveedor(borrador.getIdProveedor());
            cboProveedor.setEnabled(false);   // el proveedor del borrador no cambia
        }
        cuerpoListo = true;
        return cuerpo;
    }

    private JComponent construirTabla() {
        // El costo unitario (c==2) es EDITABLE: el precio lo pone el proveedor; el
        // costo promedio solo se prellena como sugerencia (RF-COM-02).
        modeloLineas = new DefaultTableModel(new Object[]{"Producto", "Cant.", "Costo unit.", "Subtotal", ""}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0 || c == 1 || c == 2; }
        };
        tablaLineas = new JTable(modeloLineas);
        Componentes.estilizarTabla(tablaLineas);
        tablaLineas.setRowHeight(28);
        int[] anchos = {250, 54, 94, 104, 30};
        for (int i = 0; i < anchos.length; i++)
            tablaLineas.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        comboProd = new JComboBox<>();   // se llena según el proveedor seleccionado
        comboProd.setFont(GalaxTheme.FUENTE_BODY);
        tablaLineas.getColumnModel().getColumn(0).setCellEditor(new DefaultCellEditor(comboProd));

        javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int c = 1; c <= 2; c++) tablaLineas.getColumnModel().getColumn(c).setCellRenderer(der);
        // Subtotal: "—" en burdeos marca la fila inválida (cantidad o costo).
        javax.swing.table.DefaultTableCellRenderer derSub = new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
                setForeground("—".equals(String.valueOf(v))
                    ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_PRINCIPAL);
                return this;
            }
        };
        derSub.setHorizontalAlignment(SwingConstants.RIGHT);
        tablaLineas.getColumnModel().getColumn(3).setCellRenderer(derSub);
        // Columna de eliminar fila: ícono de basurero (antes era el texto "✕", que se
        // veía como un rectángulo gris apenas clicable).
        javax.swing.table.DefaultTableCellRenderer elim = new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int fila, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, fila, col);
                setText("");
                setIcon(Iconos.gris("trash", 14));
                setHorizontalAlignment(SwingConstants.CENTER);
                return this;
            }
        };
        tablaLineas.getColumnModel().getColumn(4).setCellRenderer(elim);

        modeloLineas.addTableModelListener(e -> {
            if (e.getType() != TableModelEvent.UPDATE || recalculando) return;
            // Cambió el producto de la fila → re-sugerir su costo promedio como costo.
            if (e.getColumn() == 0 && e.getFirstRow() >= 0) {
                Producto p = productosPorNombre.get(String.valueOf(
                    modeloLineas.getValueAt(e.getFirstRow(), 0)));
                if (p != null) {
                    recalculando = true;
                    modeloLineas.setValueAt(textoCosto(p.getCostoPromedio()), e.getFirstRow(), 2);
                    recalculando = false;
                }
            }
            // Costo digitado con más de 2 decimales → se redondea solo (HALF_UP),
            // el precio pactado se expresa en céntimos de sol.
            if (e.getColumn() == 2 && e.getFirstRow() >= 0) {
                BigDecimal c = parseCosto(modeloLineas.getValueAt(e.getFirstRow(), 2));
                if (c != null && c.scale() > 2) {
                    recalculando = true;
                    modeloLineas.setValueAt(textoCosto(c), e.getFirstRow(), 2);
                    recalculando = false;
                }
            }
            recalcular();
        });
        tablaLineas.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                boolean sobreEliminar = tablaLineas.rowAtPoint(e.getPoint()) >= 0
                    && tablaLineas.columnAtPoint(e.getPoint()) == 4;
                tablaLineas.setCursor(new Cursor(sobreEliminar ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        });
        tablaLineas.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tablaLineas.rowAtPoint(e.getPoint());
                if (fila >= 0 && tablaLineas.columnAtPoint(e.getPoint()) == 4) {
                    if (tablaLineas.isEditing()) tablaLineas.getCellEditor().stopCellEditing();
                    modeloLineas.removeRow(fila);
                    recalcular();
                }
            }
        });

        JScrollPane sp = new JScrollPane(tablaLineas);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        sp.setPreferredSize(new Dimension(10, 170));
        sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 170));
        return sp;
    }

    private JComponent construirPie() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnBorrador = GalaxTheme.botonSecundario("Guardar borrador");
        btnBorrador.addActionListener(e -> guardarBorrador(false));
        JButton btnEnviar = GalaxTheme.botonPrimario("Enviar");
        btnEnviar.addActionListener(e -> guardarBorrador(true));
        p.add(btnCancelar);
        p.add(btnBorrador);
        p.add(btnEnviar);
        return p;
    }

    // ── Lógica de líneas y totales ───────────────────────────────────────────

    private void agregarLinea() {
        if (productosDelProveedor.isEmpty()) {
            labelError.setText("El proveedor seleccionado no tiene productos asignados. "
                + "Vincúlalos primero en Proveedores."); return;
        }
        String primero = productosDelProveedor.keySet().iterator().next();
        modeloLineas.addRow(new Object[]{primero, 1,
            textoCosto(productosDelProveedor.get(primero).getCostoPromedio()), "", "✕"});
        recalcular();
    }

    /**
     * Precarga la orden con un proveedor y sus líneas sugeridas (idProducto → cantidad).
     * Lo usa "Generar OC" de Reposición (INV-04 c3): la cantidad sugerida es la base de la orden.
     */
    public void precargar(int idProveedor, Map<Integer, Integer> cantidades) {
        seleccionarProveedor(idProveedor);   // dispara el filtrado de productos del proveedor
        modeloLineas.setRowCount(0);
        for (Map.Entry<Integer, Integer> e : cantidades.entrySet()) {
            Producto p = productosPorId.get(e.getKey());
            if (p == null) continue;
            modeloLineas.addRow(new Object[]{p.getNombre(), e.getValue(),
                textoCosto(p.getCostoPromedio()), "", "✕"});
        }
        recalcular();
    }

    private void cargarLineasDelBorrador() {
        for (DetalleOrdenCompra d : ComprasController.listarDetallesOrden(token, borrador.getId())) {
            Producto p = productosPorId.get(d.getIdProducto());
            modeloLineas.addRow(new Object[]{
                p != null ? p.getNombre() : "Producto " + d.getIdProducto(),
                d.getCantidad(), textoCosto(d.getCostoUnitario()), "", "✕"});
        }
    }

    /**
     * Recalcula subtotales, total y aviso con el costo DIGITADO en cada línea, y
     * marca las filas inválidas (cantidad < 1 o costo <= 0) en vez de ignorarlas:
     * el subtotal muestra "—" en burdeos y el guardado queda bloqueado.
     */
    private void recalcular() {
        recalculando = true;
        try {
            BigDecimal total = BigDecimal.ZERO;
            filasInvalidas.clear();
            for (int i = 0; i < modeloLineas.getRowCount(); i++) {
                Producto p = productosPorNombre.get(String.valueOf(modeloLineas.getValueAt(i, 0)));
                int cant = parseCantidad(modeloLineas.getValueAt(i, 1));
                BigDecimal costo = parseCosto(modeloLineas.getValueAt(i, 2));
                if (p == null || cant <= 0 || costo == null || costo.signum() <= 0) {
                    modeloLineas.setValueAt("—", i, 3);
                    filasInvalidas.add(i);
                    continue;
                }
                BigDecimal subtotal = costo.multiply(BigDecimal.valueOf(cant));
                modeloLineas.setValueAt(Fmt.dec(subtotal), i, 3);
                total = total.add(subtotal);
            }
            lblTotal.setText(Fmt.soles(total));
            pintarAviso(total);
            labelError.setText(filasInvalidas.isEmpty() ? " "
                : "Fila " + (filasInvalidas.iterator().next() + 1)
                  + ": cantidad (mínimo 1) o costo unitario (> 0) inválido.");
        } finally {
            recalculando = false;
        }
    }

    /** Aviso del mockup: ámbar si supera el umbral; informativo gris si no. */
    private void pintarAviso(BigDecimal total) {
        boolean supera = total.compareTo(umbral) > 0;
        if (supera) {
            panelAviso.setBackground(AMBAR_BG);
            lblAviso.setForeground(AMBAR_FG);
            lblAviso.setText("<html>Supera el umbral de aprobación (S/ " + umbral.setScale(2)
                + "). Al enviarla quedará <b>pendiente de aprobación del Gerente</b>; no se enviará "
                + "al proveedor hasta que la apruebe.</html>");
        } else {
            panelAviso.setBackground(GalaxTheme.FONDO_ALTERNO);
            lblAviso.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lblAviso.setText("<html>Dentro del umbral de aprobación (S/ " + umbral.setScale(2)
                + "): al enviarla se aprobará automáticamente. El costo unitario es el pactado "
                + "con el proveedor (se sugiere el costo promedio).</html>");
        }
    }

    private void actualizarInfoProveedor() {
        Proveedor p = (Proveedor) cboProveedor.getSelectedItem();
        lblInfoProveedor.setText(p == null ? " "
            : "RUC " + p.getRuc() + " · "
              + (Proveedor.COND_CREDITO.equals(p.getCondicionPago()) ? "Crédito" : "Contado"));
        // Filtra el combo de la columna Producto a lo que suministra ESTE proveedor (RF-COM-01).
        boolean cambioDeUsuario = cuerpoListo && borrador == null;
        recargarProductosDeProveedor();
        if (cambioDeUsuario) {   // al cambiar de proveedor, el detalle previo ya no aplica
            if (tablaLineas != null && tablaLineas.isEditing()) tablaLineas.getCellEditor().stopCellEditing();
            modeloLineas.setRowCount(0);
            recalcular();
        }
    }

    /** Rearma el combo de la columna Producto con lo que suministra el proveedor seleccionado. */
    private void recargarProductosDeProveedor() {
        productosDelProveedor.clear();
        Proveedor prov = (Proveedor) cboProveedor.getSelectedItem();
        if (prov != null) {
            for (ProductoProveedor pp : ComprasController.listarProductosDeProveedor(token, prov.getId())) {
                Producto p = productosPorId.get(pp.getIdProducto());
                if (p != null && "ACTIVO".equals(p.getEstado()))
                    productosDelProveedor.put(p.getNombre(), p);
            }
        }
        if (comboProd != null) {
            comboProd.removeAllItems();
            for (String nombre : productosDelProveedor.keySet()) comboProd.addItem(nombre);
        }
    }

    private void seleccionarProveedor(int idProveedor) {
        for (int i = 0; i < cboProveedor.getItemCount(); i++)
            if (cboProveedor.getItemAt(i).getId() == idProveedor) {
                cboProveedor.setSelectedIndex(i);
                return;
            }
    }

    private boolean esDelBorrador(Proveedor p) {
        return borrador != null && p.getId() == borrador.getIdProveedor();
    }

    private int parseCantidad(Object v) {
        try { return Integer.parseInt(String.valueOf(v).trim()); }
        catch (Exception e) { return 0; }
    }

    /** Costo digitado en la celda, o null si no es un número válido. */
    private BigDecimal parseCosto(Object v) {
        try { return new BigDecimal(String.valueOf(v).trim().replace(",", ".")); }
        catch (Exception e) { return null; }
    }

    /** Texto editable de un costo, redondeado a 2 decimales (el costo promedio
     *  puede traer más precisión y era tedioso redondearlo a mano). */
    private static String textoCosto(BigDecimal c) {
        if (c == null || c.signum() <= 0) return "";
        return c.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    // ── Guardar / Enviar ─────────────────────────────────────────────────────

    /** Guarda el borrador y, si enviar=true, lo somete a la regla del umbral. */
    private void guardarBorrador(boolean enviar) {
        if (tablaLineas.isEditing()) tablaLineas.getCellEditor().stopCellEditing();
        Proveedor prov = (Proveedor) cboProveedor.getSelectedItem();
        if (prov == null) { labelError.setText("Seleccione un proveedor."); return; }

        recalcular();   // estado de validez con lo último digitado
        if (!filasInvalidas.isEmpty()) {
            labelError.setText("Corrija la fila " + (filasInvalidas.iterator().next() + 1)
                + " antes de guardar: cantidad mínima 1 y costo unitario mayor a 0.");
            return;
        }
        List<ComprasController.LineaOC> lineas = new ArrayList<>();
        for (int i = 0; i < modeloLineas.getRowCount(); i++) {
            Producto p = productosPorNombre.get(String.valueOf(modeloLineas.getValueAt(i, 0)));
            int cant = parseCantidad(modeloLineas.getValueAt(i, 1));
            BigDecimal costo = parseCosto(modeloLineas.getValueAt(i, 2))
                .setScale(2, java.math.RoundingMode.HALF_UP);
            lineas.add(new ComprasController.LineaOC(p.getId(), cant, costo));
        }
        if (lineas.isEmpty()) { labelError.setText("Agregue al menos una línea."); return; }

        Integer idExistente = borrador != null ? borrador.getId() : null;
        ResultadoCompras res = ComprasController.guardarBorrador(token, idExistente, prov.getId(), lineas);
        if (!res.fueExitoso()) { labelError.setText(res.getMensaje()); return; }
        guardado = true;
        mensajeResultado = res.getMensaje();

        if (enviar) {
            OrdenCompra oc = (OrdenCompra) res.getDatos();
            ResultadoCompras envio = ComprasController.enviarOrden(token, oc.getId());
            if (!envio.fueExitoso()) { labelError.setText(envio.getMensaje()); return; }
            mensajeResultado = envio.getMensaje();
        }
        dispose();
    }

    private JLabel etiqueta(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(LABEL);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    public boolean fueGuardado() { return guardado; }

    /** Mensaje del controlador para el pie de la lista (qué pasó con la orden). */
    public String getMensajeResultado() { return mensajeResultado; }
}

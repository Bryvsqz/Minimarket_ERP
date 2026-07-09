package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.Producto;
import galax.erp.dominio.ProductoProveedor;
import galax.erp.dominio.Proveedor;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.ToggleSegmentado;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ProveedorEditorDialog — alta / edición de un proveedor (RF-COM-01), espejo 1:1 de
 * galax_proveedor_dialogo_edicion.html: secciones "Datos generales" y "Contacto",
 * RUC validado en vivo (11 dígitos + unicidad), condición de pago como toggle
 * Contado/Crédito y, al editar, la tabla "Productos que suministra" (costo de
 * referencia) más el aviso de que un proveedor con órdenes solo se inactiva.
 * Todos los campos son obligatorios; el teléfono es de 9 dígitos. El RUC no se
 * cambia al editar (clave de negocio). El estado se cambia desde el maestro.
 */
public class ProveedorEditorDialog extends JDialog {

    private static final Color LABEL      = GalaxTheme.ACCION_SECUNDARIA;   // #495057
    private static final Color AMBAR_BG   = new Color(0xFA, 0xEE, 0xDA);
    private static final Color AMBAR_FG   = new Color(0x85, 0x4F, 0x0B);

    private final String token;
    private final Proveedor proveedor; // null = nuevo
    private boolean guardado = false;

    private JTextField txtRuc, txtRazon, txtContacto, txtTelefono;
    private ToggleSegmentado togglePago;
    private JLabel hintRuc, hintTelefono, labelError;

    private DefaultTableModel modeloProductos;
    private final List<ProductoProveedor> vinculos = new ArrayList<>();
    // Snapshot al abrir: permite calcular altas/bajas y que "Cancelar" no persista nada.
    private final List<ProductoProveedor> vinculosOriginales = new ArrayList<>();
    private final Map<Integer, Producto> productosPorId = new HashMap<>();

    public ProveedorEditorDialog(Window owner, String token, Proveedor proveedor) {
        super(owner, proveedor == null ? "Nuevo proveedor" : "Editar proveedor",
              ModalityType.APPLICATION_MODAL);
        this.token     = token;
        this.proveedor = proveedor;

        setSize(452, proveedor == null ? 470 : 690);
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirCabecera(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        if (proveedor != null) {
            cargarProductosDeProveedor();
            validarRucEnVivo();      // pinta el check verde del RUC ya existente
        }
    }

    // ── Cabecera: franja burdeos + título + cerrar ───────────────────────────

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
        JLabel titulo = new JLabel(getTitle());
        titulo.setFont(new Font("Segoe UI", Font.PLAIN, 15));
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        head.add(titulo, BorderLayout.WEST);
        norte.add(head);
        return norte;
    }

    // ── Cuerpo: datos generales, contacto y (al editar) productos + aviso ────

    private JComponent construirCuerpo() {
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(13, 18, 8, 18));

        txtRuc      = campoTexto();
        txtRazon    = campoTexto();
        txtContacto = campoTexto();
        txtTelefono = campoTexto();
        togglePago  = new ToggleSegmentado("Contado", "Crédito");

        hintRuc = hint("11 dígitos");
        hintTelefono = hint("9 dígitos");

        // En alta, el RUC lleva un botón "Buscar" que autocompleta la razón social
        // desde SUNAT (RF-COM-01, opcional). Al editar, el RUC no se cambia.
        JComponent campoRuc = txtRuc;
        if (proveedor != null) {
            txtRuc.setText(proveedor.getRuc());
            txtRuc.setEditable(false);
            txtRazon.setText(proveedor.getRazonSocial());
            txtContacto.setText(proveedor.getContacto() != null ? proveedor.getContacto() : "");
            txtTelefono.setText(proveedor.getTelefono() != null ? proveedor.getTelefono() : "");
            togglePago.setSeleccion(Proveedor.COND_CREDITO.equals(proveedor.getCondicionPago())
                ? "Crédito" : "Contado");
        } else {
            txtRuc.getDocument().addDocumentListener(new SimpleDoc(this::validarRucEnVivo));
            campoRuc = rucConBuscar();
        }
        txtTelefono.getDocument().addDocumentListener(new SimpleDoc(this::validarTelefonoEnVivo));

        cuerpo.add(caption("Datos generales"));
        cuerpo.add(espacio(8));
        cuerpo.add(campoConEtiqueta("Razón social *", txtRazon, null));
        cuerpo.add(espacio(11));
        cuerpo.add(fila(
            campoConEtiqueta("RUC *", campoRuc, hintRuc),
            campoConEtiqueta("Condición de pago *", togglePago, null), 150));
        cuerpo.add(espacio(13));

        cuerpo.add(caption("Contacto"));
        cuerpo.add(espacio(8));
        cuerpo.add(fila(
            campoConEtiqueta("Persona de contacto *", txtContacto, null),
            campoConEtiqueta("Teléfono *", txtTelefono, hintTelefono), 150));

        if (proveedor != null) {
            cuerpo.add(espacio(15));
            cuerpo.add(encabezadoProductos());
            cuerpo.add(espacio(7));
            cuerpo.add(tablaProductos());
            int ocs = ComprasController.contarOrdenesDeProveedor(token, proveedor.getId());
            if (ocs > 0) {
                cuerpo.add(espacio(12));
                cuerpo.add(avisoAmbar("Tiene órdenes de compra asociadas: no puede eliminarse, solo inactivarse."));
            }
        }

        labelError = new JLabel(" ");
        labelError.setFont(GalaxTheme.FUENTE_CAPTION);
        labelError.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelError.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(espacio(9));
        cuerpo.add(labelError);
        cuerpo.add(Box.createVerticalGlue());
        return cuerpo;
    }

    /** Sección "Productos que suministra" + link "+ Agregar producto". */
    private JComponent encabezadoProductos() {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        JLabel t = new JLabel("Productos que suministra");
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        p.add(t, BorderLayout.WEST);
        JLabel link = new JLabel("+ Agregar producto");
        link.setFont(GalaxTheme.FUENTE_CAPTION);
        link.setForeground(GalaxTheme.ACCION_PRIMARIA);
        link.setCursor(new Cursor(Cursor.HAND_CURSOR));
        link.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { agregarProducto(); }
        });
        p.add(link, BorderLayout.EAST);
        return p;
    }

    private JComponent tablaProductos() {
        modeloProductos = new DefaultTableModel(new Object[]{"Producto", "Costo ref. (S/)", ""}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloProductos);
        Componentes.estilizarTabla(tabla);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(250);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(100);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(34);
        javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(1).setCellRenderer(der);
        // Columna de eliminar: ícono de tacho Feather (igual que el detalle de la OC).
        javax.swing.table.DefaultTableCellRenderer cen = new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, v, sel, foc, row, col);
                setText("");
                setIcon(Iconos.gris("trash", 14));
                setHorizontalAlignment(SwingConstants.CENTER);
                return this;
            }
        };
        tabla.getColumnModel().getColumn(2).setCellRenderer(cen);
        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int fila = tabla.rowAtPoint(e.getPoint());
                if (fila >= 0 && tabla.columnAtPoint(e.getPoint()) == 2) quitarProducto(fila);
            }
        });
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        sp.setPreferredSize(new Dimension(10, 118));
        sp.setMaximumSize(new Dimension(Integer.MAX_VALUE, 118));
        return sp;
    }

    // ── Pie: Cancelar / Guardar ──────────────────────────────────────────────

    private JComponent construirPie() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 12));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonSecundario("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
        btnGuardar.addActionListener(e -> guardar());
        p.add(btnCancelar);
        p.add(btnGuardar);
        return p;
    }

    /** Campo RUC + botón "Buscar" que trae la razón social de SUNAT (opcional). */
    private JComponent rucConBuscar() {
        JButton btn = GalaxTheme.botonSecundario("Buscar");
        btn.setIcon(Iconos.gris("search", 14));
        btn.setIconTextGap(5);
        btn.setToolTipText("Traer la razón social desde SUNAT");
        btn.addActionListener(e -> autocompletarRuc(btn));
        JPanel wrap = new JPanel(new BorderLayout(6, 0));
        wrap.setOpaque(false);
        wrap.add(txtRuc, BorderLayout.CENTER);
        wrap.add(btn, BorderLayout.EAST);
        return wrap;
    }

    /** Consulta SUNAT en segundo plano y rellena la razón social. */
    private void autocompletarRuc(JButton btn) {
        String ruc = txtRuc.getText().trim();
        if (!ruc.matches("\\d{11}")) {
            Componentes.mensaje(hintRuc, "x", "Ingresa un RUC de 11 dígitos.", GalaxTheme.ACCION_PRIMARIA);
            return;
        }
        btn.setEnabled(false);
        Componentes.mensaje(hintRuc, null, "Consultando SUNAT…", GalaxTheme.TEXTO_SECUNDARIO);
        new SwingWorker<galax.erp.controlador.ConsultaIdentidadController.Resultado, Void>() {
            @Override protected galax.erp.controlador.ConsultaIdentidadController.Resultado doInBackground() {
                return galax.erp.controlador.ConsultaIdentidadController.consultarRuc(token, ruc);
            }
            @Override protected void done() {
                btn.setEnabled(true);
                try {
                    var r = get();
                    if (r.ok) {
                        txtRazon.setText(r.razonSocial);
                        String extra = r.estado.isBlank() ? "" : " · " + r.estado;
                        Componentes.mensaje(hintRuc, "check", "Datos traídos de SUNAT" + extra, GalaxTheme.EXITO);
                    } else {
                        Componentes.mensaje(hintRuc, "x", r.mensaje, GalaxTheme.ACCION_PRIMARIA);
                    }
                } catch (Exception ex) {
                    Componentes.mensaje(hintRuc, "x", "No se pudo consultar SUNAT.", GalaxTheme.ACCION_PRIMARIA);
                }
            }
        }.execute();
    }

    // ── Validación en vivo ───────────────────────────────────────────────────

    private void validarRucEnVivo() {
        String ruc = txtRuc.getText().trim();
        if (!ruc.matches("^[0-9]{11}$")) {
            Componentes.mensaje(hintRuc, null, "11 dígitos", GalaxTheme.TEXTO_SECUNDARIO);
            return;
        }
        boolean duplicado = proveedor == null && ComprasController.existeProveedorConRuc(token, ruc);
        if (duplicado) {
            Componentes.mensaje(hintRuc, "x", "Ya existe un proveedor con ese RUC", GalaxTheme.ACCION_PRIMARIA);
        } else {
            Componentes.mensaje(hintRuc, "check", "11 dígitos · RUC único verificado", GalaxTheme.EXITO);
        }
    }

    private void validarTelefonoEnVivo() {
        String tel = txtTelefono.getText().trim();
        if (tel.isEmpty() || tel.matches("^[0-9]{9}$")) {
            Componentes.mensaje(hintTelefono, tel.isEmpty() ? null : "check", "9 dígitos",
                tel.isEmpty() ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.EXITO);
        } else {
            Componentes.mensaje(hintTelefono, "x", "Debe tener 9 dígitos", GalaxTheme.ACCION_PRIMARIA);
        }
    }

    // ── Acciones ─────────────────────────────────────────────────────────────

    private void guardar() {
        String razon    = txtRazon.getText().trim();
        String contacto = txtContacto.getText().trim();
        String telefono = txtTelefono.getText().trim();
        String cond     = "Crédito".equals(togglePago.getSeleccion())
                        ? Proveedor.COND_CREDITO : Proveedor.COND_CONTADO;

        // Validación completa en la vista (el controlador la repite como regla de negocio).
        if (razon.isEmpty())    { labelError.setText("La razón social es obligatoria."); return; }
        if (proveedor == null && !txtRuc.getText().trim().matches("^[0-9]{11}$")) {
            labelError.setText("El RUC debe tener exactamente 11 dígitos."); return;
        }
        if (contacto.isEmpty()) { labelError.setText("La persona de contacto es obligatoria."); return; }
        if (!telefono.matches("^[0-9]{9}$")) {
            labelError.setText("El teléfono debe tener exactamente 9 dígitos."); return;
        }

        ResultadoCompras res = (proveedor == null)
            ? ComprasController.crearProveedor(token, txtRuc.getText().trim(), razon, contacto, telefono, cond)
            : ComprasController.actualizarProveedor(token, proveedor.getId(), razon, contacto, telefono,
                                                    cond, proveedor.getEstado());
        if (res.fueExitoso()) {
            // Los cambios de la lista de productos recién se persisten aquí (no al editarla en pantalla).
            if (proveedor != null) {
                String err = persistirCambiosProductos();
                if (err != null) { labelError.setText(err); return; }
            }
            guardado = true;
            dispose();
        } else {
            labelError.setText(res.getMensaje());
        }
    }

    /** Aplica en BD las altas/bajas de productos hechas en memoria. Devuelve null si todo salió bien. */
    private String persistirCambiosProductos() {
        // Bajas: estaban en el snapshot original y ya no están en la lista actual.
        for (ProductoProveedor orig : vinculosOriginales) {
            boolean sigue = vinculos.stream().anyMatch(v -> v.getIdProducto() == orig.getIdProducto());
            if (!sigue) {
                ResultadoCompras r = ComprasController.desvincularProductoProveedor(
                    token, orig.getIdProducto(), proveedor.getId());
                if (!r.fueExitoso()) return r.getMensaje();
            }
        }
        // Altas o cambios de costo: nuevas, o mismas con costo distinto (vincular hace upsert).
        for (ProductoProveedor v : vinculos) {
            ProductoProveedor orig = vinculosOriginales.stream()
                .filter(o -> o.getIdProducto() == v.getIdProducto()).findFirst().orElse(null);
            if (orig == null || orig.getPrecioCostoRef().compareTo(v.getPrecioCostoRef()) != 0) {
                ResultadoCompras r = ComprasController.vincularProductoProveedor(
                    token, v.getIdProducto(), proveedor.getId(), v.getPrecioCostoRef());
                if (!r.fueExitoso()) return r.getMensaje();
            }
        }
        return null;
    }

    private void cargarProductosDeProveedor() {
        if (productosPorId.isEmpty())
            for (Producto p : InventarioController.listarProductos(token))
                productosPorId.put(p.getId(), p);
        vinculos.clear();
        vinculos.addAll(ComprasController.listarProductosDeProveedor(token, proveedor.getId()));
        // Copia profunda del estado inicial para diferir la persistencia hasta "Guardar".
        vinculosOriginales.clear();
        for (ProductoProveedor pp : vinculos) vinculosOriginales.add(copiar(pp));
        refrescarTablaProductos();
    }

    /** Reconstruye la tabla desde la lista en memoria (sin tocar la BD). */
    private void refrescarTablaProductos() {
        modeloProductos.setRowCount(0);
        for (ProductoProveedor pp : vinculos) {
            Producto p = productosPorId.get(pp.getIdProducto());
            modeloProductos.addRow(new Object[]{
                p != null ? p.getNombre() : "Producto " + pp.getIdProducto(),
                pp.getPrecioCostoRef().setScale(2, RoundingMode.HALF_UP),
                ""
            });
        }
    }

    private static ProductoProveedor copiar(ProductoProveedor o) {
        ProductoProveedor c = new ProductoProveedor();
        c.setIdProducto(o.getIdProducto());
        c.setIdProveedor(o.getIdProveedor());
        c.setPrecioCostoRef(o.getPrecioCostoRef());
        return c;
    }

    /** Vincula un producto del catálogo con su costo de referencia (mini diálogo). */
    private void agregarProducto() {
        List<Producto> disponibles = new ArrayList<>();
        for (Producto p : productosPorId.values()) {
            if (!"ACTIVO".equals(p.getEstado())) continue;
            boolean yaVinculado = vinculos.stream().anyMatch(v -> v.getIdProducto() == p.getId());
            if (!yaVinculado) disponibles.add(p);
        }
        if (disponibles.isEmpty()) {
            labelError.setText("No hay productos activos por vincular.");
            return;
        }
        disponibles.sort((a, b) -> a.getNombre().compareToIgnoreCase(b.getNombre()));

        JComboBox<Producto> cbo = new JComboBox<>(disponibles.toArray(new Producto[0]));
        cbo.setFont(GalaxTheme.FUENTE_BODY);
        cbo.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                super.getListCellRendererComponent(l, v, i, s, f);
                if (v instanceof Producto) setText(((Producto) v).getNombre());
                return this;
            }
        });
        JTextField txtCosto = campoTexto();
        Runnable prefill = () -> {
            Producto sel = (Producto) cbo.getSelectedItem();
            if (sel != null) txtCosto.setText(sel.getCostoPromedio().setScale(2, RoundingMode.HALF_UP).toPlainString());
        };
        cbo.addActionListener(e -> prefill.run());
        prefill.run();

        JPanel form = new JPanel(new GridLayout(0, 1, 0, 6));
        form.setBackground(GalaxTheme.FONDO_PANEL);
        JLabel l1 = new JLabel("Producto"); l1.setFont(GalaxTheme.FUENTE_CAPTION); l1.setForeground(LABEL);
        JLabel l2 = new JLabel("Costo de referencia (S/)"); l2.setFont(GalaxTheme.FUENTE_CAPTION); l2.setForeground(LABEL);
        form.add(l1); form.add(cbo); form.add(l2); form.add(txtCosto);

        int op = JOptionPane.showConfirmDialog(this, form, "Agregar producto",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (op != JOptionPane.OK_OPTION) return;
        Producto sel = (Producto) cbo.getSelectedItem();
        try {
            BigDecimal costo = new BigDecimal(txtCosto.getText().trim());
            if (costo.signum() < 0) {
                labelError.setText("El costo de referencia no puede ser negativo."); return;
            }
            // Solo en memoria: se persiste al Guardar.
            ProductoProveedor pp = new ProductoProveedor();
            pp.setIdProducto(sel.getId());
            pp.setIdProveedor(proveedor.getId());
            pp.setPrecioCostoRef(costo);
            vinculos.add(pp);
            labelError.setText(" ");
            refrescarTablaProductos();
        } catch (NumberFormatException ex) {
            labelError.setText("El costo de referencia debe ser un número (ej: 18.50).");
        }
    }

    private void quitarProducto(int fila) {
        if (fila < 0 || fila >= vinculos.size()) return;
        // Solo en memoria: si el usuario Cancela, el vínculo sigue en la BD.
        vinculos.remove(fila);
        labelError.setText(" ");
        refrescarTablaProductos();
    }

    // ── Helpers de construcción ──────────────────────────────────────────────

    private JTextField campoTexto() {
        JTextField tf = new JTextField();
        GalaxTheme.estilizarCampo(tf);
        return tf;
    }

    private JLabel caption(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel hint(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        return l;
    }

    /** Etiqueta 11.5px encima del campo; hint opcional debajo. */
    private JPanel campoConEtiqueta(String etiqueta, JComponent campo, JLabel hint) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel l = new JLabel(etiqueta);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(LABEL);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.add(Box.createRigidArea(new Dimension(0, 4)));
        campo.setAlignmentX(Component.LEFT_ALIGNMENT);
        campo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        p.add(campo);
        if (hint != null) {
            hint.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.add(Box.createRigidArea(new Dimension(0, 3)));
            p.add(hint);
        }
        return p;
    }

    /** Fila de dos campos: el izquierdo flexible y el derecho de ancho fijo. */
    private JPanel fila(JPanel izquierda, JPanel derecha, int anchoDerecha) {
        JPanel p = new JPanel(new BorderLayout(10, 0));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        derecha.setPreferredSize(new Dimension(anchoDerecha, derecha.getPreferredSize().height));
        p.add(izquierda, BorderLayout.CENTER);
        p.add(derecha, BorderLayout.EAST);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(
            izquierda.getPreferredSize().height, derecha.getPreferredSize().height)));
        return p;
    }

    private Component espacio(int alto) {
        return Box.createRigidArea(new Dimension(0, alto));
    }

    private JComponent avisoAmbar(String texto) {
        JPanel p = new JPanel(new BorderLayout(7, 0));
        p.setBackground(AMBAR_BG);
        p.setBorder(new EmptyBorder(8, 10, 8, 10));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(AMBAR_FG);
        p.add(l, BorderLayout.CENTER);
        return p;
    }

    public boolean fueGuardado() { return guardado; }

    /** DocumentListener compacto que delega en un Runnable. */
    private static class SimpleDoc implements DocumentListener {
        private final Runnable accion;
        SimpleDoc(Runnable accion) { this.accion = accion; }
        public void insertUpdate(DocumentEvent e)  { accion.run(); }
        public void removeUpdate(DocumentEvent e)  { accion.run(); }
        public void changedUpdate(DocumentEvent e) { accion.run(); }
    }
}

package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.dominio.Proveedor;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * ProveedoresView — maestro de proveedores (RF-COM-01).
 * Administrador: CRUD + cambiar estado. Gerente: solo consulta.
 * Atajos: F3 buscar, F4 nuevo, F2 editar, Esc cerrar.
 */
public class ProveedoresView extends JFrame {

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoBusqueda;
    private List<Proveedor> proveedoresCargados;

    public ProveedoresView(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

        setTitle("GALAX ERP — Proveedores");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(900, 580);
        setMinimumSize(new Dimension(780, 460));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirBarra(), BorderLayout.NORTH);
        cuerpo.add(construirTabla(), BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        JLabel status = GalaxTheme.crearStatusBar(esAdmin
            ? "  F3 Buscar  ·  F4 Nuevo  ·  F2 Editar"
            : "  F3 Buscar  (solo consulta)");
        add(status, BorderLayout.SOUTH);

        registrarAtajos();
        cargarTabla(null);
        setVisible(true);
    }

    private JPanel construirEncabezado() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 24, 14, 24)));

        JLabel titulo = new JLabel("Proveedores");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JLabel acento = new JLabel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setOpaque(true);
        acento.setPreferredSize(new Dimension(0, 3));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(titulo, BorderLayout.WEST);
        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("+ Nuevo proveedor");
            btnNuevo.addActionListener(e -> abrirDialog(null));
            header.add(btnNuevo, BorderLayout.EAST);
        }

        p.add(acento, BorderLayout.NORTH);
        p.add(header, BorderLayout.CENTER);
        return p;
    }

    private JPanel construirBarra() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        barra.setOpaque(false);
        barra.setBorder(new EmptyBorder(0, 0, 12, 0));

        campoBusqueda = new JTextField(24);
        campoBusqueda.setFont(GalaxTheme.FUENTE_BODY);
        campoBusqueda.setToolTipText("Buscar por razón social (F3)");
        campoBusqueda.addActionListener(e -> cargarTabla(campoBusqueda.getText()));

        JButton btnBuscar = GalaxTheme.botonSecundario("Buscar");
        btnBuscar.addActionListener(e -> cargarTabla(campoBusqueda.getText()));
        JButton btnTodos = GalaxTheme.botonGhost("Ver todos");
        btnTodos.addActionListener(e -> { campoBusqueda.setText(""); cargarTabla(null); });

        barra.add(new JLabel("Buscar:"));
        barra.add(campoBusqueda);
        barra.add(btnBuscar);
        barra.add(btnTodos);
        return barra;
    }

    private JScrollPane construirTabla() {
        String[] columnas = {"ID", "RUC", "Razón social", "Contacto", "Teléfono", "Cond. pago", "Estado"};
        modeloTabla = new DefaultTableModel(columnas, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(26);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getColumnModel().getColumn(0).setPreferredWidth(40);
        tabla.getColumnModel().getColumn(1).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(2).setPreferredWidth(220);
        tabla.getColumnModel().getColumn(3).setPreferredWidth(120);
        tabla.getColumnModel().getColumn(4).setPreferredWidth(90);
        tabla.getColumnModel().getColumn(5).setPreferredWidth(80);
        tabla.getColumnModel().getColumn(6).setPreferredWidth(70);
        if (esAdmin) {
            tabla.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                    if (e.getClickCount() == 2) editarSeleccionado();
                }
            });
        }
        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE));
        return scroll;
    }

    private void registrarAtajos() {
        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(e -> {
            if (!isActive() || e.getID() != java.awt.event.KeyEvent.KEY_PRESSED) return false;
            switch (e.getKeyCode()) {
                case java.awt.event.KeyEvent.VK_F3: campoBusqueda.requestFocus(); return true;
                case java.awt.event.KeyEvent.VK_F4: if (esAdmin) abrirDialog(null); return true;
                case java.awt.event.KeyEvent.VK_F2: if (esAdmin) editarSeleccionado(); return true;
                case java.awt.event.KeyEvent.VK_ESCAPE: dispose(); return true;
            }
            return false;
        });
    }

    private void cargarTabla(String filtro) {
        modeloTabla.setRowCount(0);
        proveedoresCargados = (filtro == null || filtro.isBlank())
            ? ComprasController.listarProveedores(token)
            : ComprasController.buscarProveedores(token, filtro);
        for (Proveedor p : proveedoresCargados) {
            modeloTabla.addRow(new Object[]{
                p.getId(), p.getRuc(), p.getRazonSocial(),
                p.getContacto() != null ? p.getContacto() : "—",
                p.getTelefono() != null ? p.getTelefono() : "—",
                p.getCondicionPago(), p.getEstado()
            });
        }
    }

    private void editarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { JOptionPane.showMessageDialog(this, "Seleccione un proveedor."); return; }
        abrirDialog(proveedoresCargados.get(fila));
    }

    private void abrirDialog(Proveedor proveedor) {
        ProveedorDialogEdicion dlg = new ProveedorDialogEdicion(this, token, proveedor);
        dlg.setVisible(true);
        if (dlg.fueGuardado()) cargarTabla(campoBusqueda.getText());
    }

    // ── Dialog de creación / edición ──────────────────────────────────────────

    static class ProveedorDialogEdicion extends JDialog {

        private final String token;
        private final Proveedor proveedor; // null = nuevo
        private boolean guardado = false;

        private JTextField txtRuc, txtRazon, txtContacto, txtTelefono;
        private JComboBox<String> cboCond, cboEstado;

        ProveedorDialogEdicion(JFrame padre, String token, Proveedor proveedor) {
            super(padre, proveedor == null ? "Nuevo proveedor" : "Editar proveedor", true);
            this.token      = token;
            this.proveedor  = proveedor;
            setSize(480, 370);
            setResizable(false);
            setLocationRelativeTo(padre);
            getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
            setLayout(new BorderLayout());
            add(construirFormulario(), BorderLayout.CENTER);
            add(construirBotones(), BorderLayout.SOUTH);
        }

        private JPanel construirFormulario() {
            JPanel p = new JPanel(new GridBagLayout());
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(new EmptyBorder(20, 24, 10, 24));
            GridBagConstraints g = new GridBagConstraints();
            g.fill = GridBagConstraints.HORIZONTAL;
            g.insets = new Insets(5, 4, 5, 4);

            txtRuc      = campo(11);
            txtRazon    = campo(40);
            txtContacto = campo(40);
            txtTelefono = campo(20);
            cboCond     = new JComboBox<>(new String[]{Proveedor.COND_CONTADO, Proveedor.COND_CREDITO});
            cboEstado   = new JComboBox<>(new String[]{Proveedor.ESTADO_ACTIVO, Proveedor.ESTADO_INACTIVO});

            if (proveedor != null) {
                txtRuc.setText(proveedor.getRuc());
                txtRuc.setEditable(false); // RUC no se cambia
                txtRazon.setText(proveedor.getRazonSocial());
                txtContacto.setText(proveedor.getContacto() != null ? proveedor.getContacto() : "");
                txtTelefono.setText(proveedor.getTelefono() != null ? proveedor.getTelefono() : "");
                cboCond.setSelectedItem(proveedor.getCondicionPago());
                cboEstado.setSelectedItem(proveedor.getEstado());
            }

            int fila = 0;
            agregar(p, g, "RUC (11 dígitos)", txtRuc, fila++);
            agregar(p, g, "Razón social *", txtRazon, fila++);
            agregar(p, g, "Contacto", txtContacto, fila++);
            agregar(p, g, "Teléfono", txtTelefono, fila++);
            agregar(p, g, "Condición de pago", cboCond, fila++);
            if (proveedor != null) agregar(p, g, "Estado", cboEstado, fila++);
            return p;
        }

        private void agregar(JPanel p, GridBagConstraints g, String etiqueta, JComponent campo, int fila) {
            g.gridx = 0; g.gridy = fila; g.weightx = 0.3;
            JLabel lbl = new JLabel(etiqueta);
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            p.add(lbl, g);
            g.gridx = 1; g.weightx = 0.7;
            campo.setFont(GalaxTheme.FUENTE_BODY);
            p.add(campo, g);
        }

        private JPanel construirBotones() {
            JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
            p.setBackground(GalaxTheme.FONDO_PANEL);
            p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
            JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
            btnCancelar.addActionListener(e -> dispose());
            JButton btnGuardar = GalaxTheme.botonPrimario("Guardar");
            btnGuardar.addActionListener(e -> guardar());
            p.add(btnCancelar);
            p.add(btnGuardar);
            return p;
        }

        private void guardar() {
            ResultadoCompras res;
            if (proveedor == null) {
                res = ComprasController.crearProveedor(token,
                    txtRuc.getText(), txtRazon.getText(),
                    txtContacto.getText(), txtTelefono.getText(),
                    (String) cboCond.getSelectedItem());
            } else {
                res = ComprasController.actualizarProveedor(token, proveedor.getId(),
                    txtRazon.getText(), txtContacto.getText(), txtTelefono.getText(),
                    (String) cboCond.getSelectedItem(), (String) cboEstado.getSelectedItem());
            }
            if (res.fueExitoso()) {
                guardado = true;
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Listo", JOptionPane.INFORMATION_MESSAGE);
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        private JTextField campo(int cols) {
            JTextField tf = new JTextField(cols);
            tf.setFont(GalaxTheme.FUENTE_BODY);
            return tf;
        }

        boolean fueGuardado() { return guardado; }
    }
}

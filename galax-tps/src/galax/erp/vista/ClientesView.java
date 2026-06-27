package galax.erp.vista;

import galax.erp.controlador.ClienteController;
import galax.erp.dominio.Cliente;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.util.List;

/**
 * ClientesView (ERP) — lista de clientes + ficha CRM (RF-VEN-01/03).
 * Accesible desde el módulo de Ventas en el MainShell (ADMIN y GERENTE).
 * Cajero: solo puede ver (el alta la hace desde el POS al asociar cliente).
 *
 * Atajos: F3 refrescar, F4 nueva ficha, F2 editar ficha seleccionada, Esc cerrar.
 */
public class ClientesView extends JFrame {

    private final String token;
    private final boolean esAdmin;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JTextField campoFiltro;
    private JLabel labelMensaje;

    // Ficha CRM al lado derecho
    private JLabel lblNombre;
    private JLabel lblDni;
    private JLabel lblSegmento;
    private JLabel lblPuntos;

    public ClientesView(String token) {
        this.token   = token;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);

        setTitle("GALAX ERP — Clientes CRM");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(960, 580));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            construirPanelLista(), construirPanelFicha());
        split.setResizeWeight(0.65);
        split.setDividerSize(1);
        split.setBorder(null);
        split.setOpaque(false);
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(split, BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F3 Refrescar  ·  F4 Nuevo cliente  ·  F2 Editar");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargarClientes();
    }

    // ── Paneles ──────────────────────────────────────────────────────────────
    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Clientes CRM");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        acciones.setOpaque(false);
        if (esAdmin) {
            JButton btnNuevo = GalaxTheme.botonPrimario("F4  Nuevo cliente");
            btnNuevo.addActionListener(e -> abrirFormularioNuevo());
            acciones.add(btnNuevo);
        }
        JButton btnVolver = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnVolver.addActionListener(e -> dispose());
        acciones.add(btnVolver);

        enc.add(titulo, BorderLayout.WEST);
        enc.add(acciones, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelLista() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        // Filtro de búsqueda
        JPanel filaBusq = new JPanel(new BorderLayout(8, 0));
        filaBusq.setOpaque(false);
        campoFiltro = new JTextField();
        GalaxTheme.estilizarCampo(campoFiltro);
        campoFiltro.setToolTipText("Buscar por nombre o DNI");
        campoFiltro.addActionListener(e -> cargarClientes());
        JButton btnBuscar = GalaxTheme.botonSecundario("F3  Buscar");
        btnBuscar.addActionListener(e -> cargarClientes());
        filaBusq.add(campoFiltro, BorderLayout.CENTER);
        filaBusq.add(btnBuscar, BorderLayout.EAST);
        p.add(filaBusq, BorderLayout.NORTH);

        // Tabla
        modeloTabla = new DefaultTableModel(
            new Object[]{"ID", "DNI", "Nombre / Apellidos", "Segmento", "Puntos"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(32);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tabla.setSelectionBackground(new Color(0xEDE7F6));
        tabla.setGridColor(GalaxTheme.BORDE_SUTIL);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        tabla.getTableHeader().setReorderingAllowed(false);
        int[] anchos = {45, 90, 220, 100, 70};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) mostrarFicha();
        });

        p.add(new JScrollPane(tabla), BorderLayout.CENTER);
        return p;
    }

    private JPanel construirPanelFicha() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(20, 22, 20, 22)));

        JLabel tit = new JLabel("Ficha del cliente");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tit.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(tit);
        p.add(Box.createRigidArea(new Dimension(0, 18)));

        lblNombre   = fichaValor("—");
        lblDni      = fichaValor("—");
        lblSegmento = fichaValor("—");
        lblPuntos   = fichaValor("—");

        p.add(fichaFila("Nombre:", lblNombre));
        p.add(Box.createRigidArea(new Dimension(0, 10)));
        p.add(fichaFila("DNI:", lblDni));
        p.add(Box.createRigidArea(new Dimension(0, 10)));
        p.add(fichaFila("Segmento:", lblSegmento));
        p.add(Box.createRigidArea(new Dimension(0, 10)));
        p.add(fichaFila("Puntos:", lblPuntos));

        p.add(Box.createRigidArea(new Dimension(0, 24)));

        if (esAdmin) {
            JButton btnEditar = GalaxTheme.botonPrimario("F2  Editar cliente");
            btnEditar.setAlignmentX(Component.LEFT_ALIGNMENT);
            btnEditar.addActionListener(e -> abrirFormularioEdicion());
            p.add(btnEditar);
        }
        return p;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargarClientes() {
        String filtro = campoFiltro.getText().trim();
        modeloTabla.setRowCount(0);
        List<Cliente> lista = ClienteController.listar(token);
        for (Cliente c : lista) {
            String nombre = c.getNombresApellidos();
            String dni    = c.getDni() != null ? c.getDni() : "—";
            if (!filtro.isEmpty() &&
                !nombre.toLowerCase().contains(filtro.toLowerCase()) &&
                !dni.contains(filtro)) continue;
            modeloTabla.addRow(new Object[]{
                c.getId(), dni, nombre, c.getSegmento(), c.getSaldoPuntos()
            });
        }
        limpiarFicha();
        mostrarExito("Clientes cargados: " + modeloTabla.getRowCount());
    }

    private void mostrarFicha() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { limpiarFicha(); return; }
        lblNombre.setText((String) modeloTabla.getValueAt(fila, 2));
        lblDni.setText((String) modeloTabla.getValueAt(fila, 1));
        lblSegmento.setText((String) modeloTabla.getValueAt(fila, 3));
        lblPuntos.setText(String.valueOf(modeloTabla.getValueAt(fila, 4)));
    }

    private void limpiarFicha() {
        for (JLabel l : new JLabel[]{lblNombre, lblDni, lblSegmento, lblPuntos})
            if (l != null) l.setText("—");
    }

    private void abrirFormularioNuevo() {
        JTextField fDni    = new JTextField();
        JTextField fNombre = new JTextField();
        GalaxTheme.estilizarCampo(fDni);
        GalaxTheme.estilizarCampo(fNombre);
        JPanel form = new JPanel(new GridLayout(4, 1, 6, 6));
        form.add(new JLabel("DNI (8 dígitos):"));
        form.add(fDni);
        form.add(new JLabel("Nombre completo:"));
        form.add(fNombre);
        int res = JOptionPane.showConfirmDialog(this, form, "Nuevo cliente",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;
        ClienteController.ResultadoCliente r = ClienteController.crear(
            token, fDni.getText().trim(), fNombre.getText().trim());
        if (r.fueExitoso()) {
            mostrarExito(r.getMensaje());
            cargarClientes();
        } else {
            mostrarError(r.getMensaje());
        }
    }

    private void abrirFormularioEdicion() {
        int fila = tabla.getSelectedRow();
        if (fila < 0) { mostrarError("Seleccione un cliente primero."); return; }
        int id = (int) modeloTabla.getValueAt(fila, 0);

        JTextField fDni    = new JTextField((String) modeloTabla.getValueAt(fila, 1));
        JTextField fNombre = new JTextField((String) modeloTabla.getValueAt(fila, 2));
        String[] segmentos = {Cliente.SEG_NUEVO, Cliente.SEG_RECURRENTE, Cliente.SEG_PREFERENTE};
        JComboBox<String> cbSeg = new JComboBox<>(segmentos);
        cbSeg.setSelectedItem(modeloTabla.getValueAt(fila, 3));
        GalaxTheme.estilizarCampo(fDni);
        GalaxTheme.estilizarCampo(fNombre);

        JPanel form = new JPanel(new GridLayout(6, 1, 6, 6));
        form.add(new JLabel("DNI:")); form.add(fDni);
        form.add(new JLabel("Nombre:")); form.add(fNombre);
        form.add(new JLabel("Segmento:")); form.add(cbSeg);
        int res = JOptionPane.showConfirmDialog(this, form, "Editar cliente",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        ClienteController.ResultadoCliente r = ClienteController.actualizar(
            token, id, fDni.getText().trim(), fNombre.getText().trim(),
            (String) cbSeg.getSelectedItem());
        if (r.fueExitoso()) {
            mostrarExito(r.getMensaje());
            cargarClientes();
        } else {
            mostrarError(r.getMensaje());
        }
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0), "refrescar");
        am.put("refrescar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarClientes(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0), "nuevo");
        am.put("nuevo", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (esAdmin) abrirFormularioNuevo(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "editar");
        am.put("editar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                if (esAdmin) abrirFormularioEdicion(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────
    private JPanel fichaFila(String etiqueta, JLabel valor) {
        JPanel row = new JPanel(new GridLayout(2, 1, 0, 2));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        row.add(lbl);
        row.add(valor);
        return row;
    }

    private JLabel fichaValor(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return l;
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

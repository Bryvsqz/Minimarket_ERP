package galax.erp.vista;

import galax.erp.controlador.ClienteController;
import galax.erp.dominio.Cliente;
import galax.erp.dominio.Usuario;
import galax.erp.persistencia.dao.ClienteDAO.FilaClienteCRM;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * ClientesTabPanel — pestaña "Clientes" del módulo Ventas (RF-VEN-03).
 * Espejo de galax_clientes_lista.html (dentro de la shell, no en ventana aparte):
 * buscador + filtro por segmento, y la tabla con las columnas del mockup más el ID.
 * Doble clic en una fila abre su ficha CRM en una ventana nueva.
 *
 * Administrador y Gerente solo CONSULTAN clientes; el alta la hace el cajero en el
 * POS al asociar un cliente a la venta. El Gerente además configura los segmentos.
 */
public class ClientesTabPanel extends JPanel {

    private static final DateTimeFormatter F_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final String token;
    private final boolean esGerente;

    private JTextField campoBuscar;
    private JComboBox<String> comboSegmento;
    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel lblPie;

    private List<FilaClienteCRM> todos = new ArrayList<>();
    private List<FilaClienteCRM> visibles = new ArrayList<>();

    public ClientesTabPanel(String token) {
        this.token = token;
        this.esGerente = GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirControles(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirControles() {
        JPanel barra = new JPanel(new BorderLayout(8, 0));
        barra.setOpaque(false);

        campoBuscar = new JTextField();
        GalaxTheme.estilizarCampo(campoBuscar);
        campoBuscar.putClientProperty("JTextField.placeholderText", "Buscar por nombre o DNI…");
        campoBuscar.getDocument().addDocumentListener(new SimpleDoc(this::filtrar));

        comboSegmento = new JComboBox<>(new String[]{"Todos", "Nuevo", "Recurrente", "Preferente"});
        comboSegmento.setFont(GalaxTheme.FUENTE_BODY);
        comboSegmento.addActionListener(e -> filtrar());

        JPanel derecha = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        derecha.setOpaque(false);
        JLabel lblSeg = new JLabel("Segmento:");
        lblSeg.setFont(GalaxTheme.FUENTE_CAPTION);
        lblSeg.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        derecha.add(lblSeg);
        derecha.add(comboSegmento);
        if (esGerente) {
            JButton btnSeg = GalaxTheme.botonSecundario("Configurar segmentos");
            btnSeg.addActionListener(e -> abrirSegmentos());
            derecha.add(btnSeg);
        }

        barra.add(campoBuscar, BorderLayout.CENTER);
        barra.add(derecha, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"ID", "Cliente", "DNI", "Puntos", "Segmento", "Última compra", "Total acumulado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);

        int[] anchos = {44, 210, 85, 70, 110, 105, 125};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(6).setCellRenderer(der);
        tabla.getColumnModel().getColumn(4).setCellRenderer(new SegmentoRenderer());

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) abrirFicha();
            }
        });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    private JComponent construirPie() {
        lblPie = new JLabel(" ");
        lblPie.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        return lblPie;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        todos = ClienteController.listarConMetricas(token);
        filtrar();
    }

    private void filtrar() {
        String q = campoBuscar.getText().trim().toLowerCase();
        String seg = (String) comboSegmento.getSelectedItem();
        modelo.setRowCount(0);
        visibles = new ArrayList<>();
        for (FilaClienteCRM f : todos) {
            Cliente c = f.cliente;
            String dni = c.getDni() == null ? "" : c.getDni();
            if (!q.isEmpty() && !c.getNombresApellidos().toLowerCase().contains(q) && !dni.contains(q)) continue;
            if (seg != null && !"Todos".equals(seg) && !seg.equalsIgnoreCase(ClienteFichaDialog.capital(c.getSegmento()))) continue;
            visibles.add(f);
            modelo.addRow(new Object[]{
                c.getId(),
                c.getNombresApellidos(),
                dni.isEmpty() ? "—" : dni,
                Fmt.entero(c.getSaldoPuntos()),
                c.getSegmento(),
                f.ultimaCompra == null ? "—" : f.ultimaCompra.format(F_FECHA),
                f.totalAcumulado.signum() == 0 ? "—" : Fmt.solesMiles(f.totalAcumulado)
            });
        }
        lblPie.setText(visibles.size() + " de " + todos.size()
            + " clientes  ·  doble clic en una fila abre su ficha CRM");
    }

    private void abrirFicha() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= visibles.size()) return;
        int idCliente = visibles.get(fila).cliente.getId();
        Window owner = SwingUtilities.getWindowAncestor(this);
        new ClienteFichaDialog(owner, token, idCliente, this::cargar).setVisible(true);
    }

    private void abrirSegmentos() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        new SegmentosConfigDialog(owner, token, this::cargar).setVisible(true);
    }

    // ── Renderer del badge de segmento ───────────────────────────────────────
    private static class SegmentoRenderer extends JLabel implements javax.swing.table.TableCellRenderer {
        SegmentoRenderer() {
            setOpaque(false);
            setHorizontalAlignment(LEFT);
            setBorder(new EmptyBorder(0, 4, 0, 4));
        }
        private Color bg = GalaxTheme.FONDO_PANEL;
        private Color fondoCelda = GalaxTheme.FONDO_PANEL;
        @Override public Component getTableCellRendererComponent(JTable t, Object val, boolean sel,
                                                                 boolean foco, int row, int col) {
            String seg = String.valueOf(val);
            Color[] cols = ClienteFichaDialog.coloresSegmento(seg);
            setText(ClienteFichaDialog.capital(seg));
            setFont(new Font("Segoe UI", Font.PLAIN, 11));
            setForeground(cols[0]);
            this.bg = cols[1];
            // El fondo de la celda acompaña a la selección de la fila (igual que el resto).
            this.fondoCelda = sel ? t.getSelectionBackground() : t.getBackground();
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(fondoCelda);
            g2.fillRect(0, 0, getWidth(), getHeight());
            FontMetrics fm = g2.getFontMetrics(getFont());
            int tw = fm.stringWidth(getText()) + 20;
            int th = fm.getHeight() + 2;
            int y = (getHeight() - th) / 2;
            g2.setColor(bg);
            g2.fillRoundRect(4, y, Math.min(tw, getWidth() - 8), th, th, th);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /** DocumentListener mínimo que dispara un Runnable en cualquier cambio. */
    private static class SimpleDoc implements javax.swing.event.DocumentListener {
        private final Runnable r;
        SimpleDoc(Runnable r) { this.r = r; }
        public void insertUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
        public void removeUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
        public void changedUpdate(javax.swing.event.DocumentEvent e) { r.run(); }
    }
}

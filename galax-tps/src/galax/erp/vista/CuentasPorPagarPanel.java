package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.dominio.CuentaPorPagar;
import galax.erp.dominio.Pago;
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
 * CuentasPorPagarPanel — pestaña "Cuentas por pagar" del módulo Compras
 * (Could RF-COM-04), espejo de galax_cuentas_pagar_lista.html. Panel in-shell:
 * reemplaza al antiguo JFrame CuentasPorPagarView. Admin y Gerente registran
 * pagos totales o parciales (diálogo modal {@link PagoCxPDialog}); cada pago
 * descuenta el saldo y recalcula el estado (PENDIENTE / PARCIAL / PAGADA).
 */
public class CuentasPorPagarPanel extends JPanel {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int COL_ESTADO = 6;

    private final String token;

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;

    private List<CuentaPorPagar> cxpsCargadas = List.of();

    public CuentasPorPagarPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);
        add(construirPie(),   BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Cuentas por pagar");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar");
        btnRefrescar.addActionListener(e -> cargar());
        JButton btnPagos = GalaxTheme.botonSecundario("Ver pagos");
        btnPagos.addActionListener(e -> verPagos());
        JButton btnPagar = GalaxTheme.botonPrimario("Registrar pago");
        btnPagar.addActionListener(e -> abrirPago());
        der.add(btnRefrescar);
        der.add(btnPagos);
        der.add(btnPagar);

        barra.add(titulo, BorderLayout.WEST);
        barra.add(der,    BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"ID CxP", "OC", "Monto (S/)", "Saldo (S/)", "Emisión", "Vencimiento", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] anchos = {55, 60, 100, 100, 95, 95, 85};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        // Color del texto según estado de la cuenta (un solo canal visual).
        tabla.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v,
                    boolean sel, boolean foc, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, v, sel, foc, r, c);
                if (!sel) {
                    String estado = (String) t.getValueAt(r, COL_ESTADO);
                    if (CuentaPorPagar.PAGADA.equals(estado)) comp.setForeground(GalaxTheme.EXITO);
                    else if (CuentaPorPagar.PARCIAL.equals(estado)) comp.setForeground(GalaxTheme.ADVERTENCIA);
                    else comp.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
                    comp.setBackground(t.getBackground());
                }
                return comp;
            }
        });

        tabla.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) verPagos();
            }
        });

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
        cxpsCargadas = ComprasController.listarCxP(token);
        for (CuentaPorPagar c : cxpsCargadas) {
            modeloTabla.addRow(new Object[]{
                c.getId(),
                "OC-" + c.getIdOrden(),
                Fmt.dec(c.getMonto()),
                Fmt.dec(c.getSaldo()),
                c.getFechaEmision() != null ? c.getFechaEmision().format(FMT) : "—",
                c.getFechaVencimiento() != null ? c.getFechaVencimiento().format(FMT) : "—",
                c.getEstado()
            });
        }
        labelMensaje.setText(cxpsCargadas.size() + " cuenta(s)  ·  doble clic para ver pagos");
    }

    private CuentaPorPagar seleccionada() {
        int fila = tabla.getSelectedRow();
        if (fila < 0 || fila >= cxpsCargadas.size()) return null;
        return cxpsCargadas.get(fila);
    }

    private void verPagos() {
        CuentaPorPagar cxp = seleccionada();
        if (cxp == null) { labelMensaje.setText("Seleccione una cuenta primero."); return; }
        List<Pago> pagos = ComprasController.listarPagosDeCxP(token, cxp.getId());

        if (pagos.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Esta cuenta aún no tiene pagos registrados.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Pagos de CxP-").append(cxp.getId())
          .append("  (OC-").append(cxp.getIdOrden()).append(")\n")
          .append("Monto: S/ ").append(cxp.getMonto().setScale(2))
          .append("  Saldo: S/ ").append(cxp.getSaldo().setScale(2)).append("\n\n");
        for (Pago pg : pagos) {
            sb.append("  - ").append(pg.getFecha().format(FMT))
              .append("  S/ ").append(pg.getMonto().setScale(2))
              .append("  ").append(pg.getMetodo()).append("\n");
        }
        JTextArea ta = new JTextArea(sb.toString());
        ta.setFont(GalaxTheme.FUENTE_MONO);
        ta.setEditable(false);
        ta.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JScrollPane sp = new JScrollPane(ta);
        sp.setPreferredSize(new Dimension(460, 200));
        JOptionPane.showMessageDialog(this, sp, "Pagos realizados", JOptionPane.PLAIN_MESSAGE);
    }

    private void abrirPago() {
        CuentaPorPagar cxp = seleccionada();
        if (cxp == null) { labelMensaje.setText("Seleccione una cuenta primero."); return; }
        if (cxp.getEstado().equals(CuentaPorPagar.PAGADA)) {
            JOptionPane.showMessageDialog(this, "Esta cuenta ya está completamente pagada.",
                "Sin saldo", JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        Window owner = SwingUtilities.getWindowAncestor(this);
        PagoCxPDialog dlg = new PagoCxPDialog(owner, token, cxp);
        dlg.setVisible(true);
        if (dlg.fueRegistrado()) cargar();
    }
}

package galax.view.admin;

import galax.controller.InventarioController;
import galax.model.entities.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.util.List;

/**
 * AlertasStockDialog - Panel de alertas automáticas de stock (HU-GALAX-11).
 *
 * Muestra dos secciones:
 *   1. Alertas reales: productos con stock ≤ umbral configurado
 *   2. Sin umbral configurado: productos sin stockMinimo > 0 (esc.2)
 *      >> permite configurar el umbral directamente desde la lista
 *
 * Si el sistema falla al cargar las alertas (esc.3), se muestra mensaje
 * de error sin bloquear la operación general del minimarket.
 */
public class AlertasStockDialog extends JDialog {

    private final String token;

    @SuppressWarnings("unchecked")
    public AlertasStockDialog(JFrame parent, String token) {
        super(parent, "Alertas de stock", true);
        this.token = token;

        setSize(820, 560);
        setLocationRelativeTo(parent);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        // Cargar datos del controlador
        InventarioController.ResultadoInventario r = InventarioController.obtenerAlertas(token);
        if (!r.fueExitoso()) {
            // HU-11 esc.3: error de sistema
            JLabel error = new JLabel("<html><div style='padding:40px; color:#C8131A;'>"
                + r.getMensaje() + "</div></html>");
            error.setHorizontalAlignment(SwingConstants.CENTER);
            add(error, BorderLayout.CENTER);
            return;
        }

        Object[] datos = (Object[]) r.getDato();
        List<Producto> alertas = (List<Producto>) datos[0];
        // Nota: la lista "sinUmbral" se sigue devolviendo por el controller
        // pero ya no se muestra en pantalla. Como el stock mínimo es ahora
        // un atributo obligatorio del producto, en condiciones normales esta
        // lista debe estar vacía y la sección que la mostraba quedaba ociosa.

        // ---- Encabezado ----
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(GalaxTheme.ACCION_PRIMARIA);
        header.setBorder(new EmptyBorder(12, 25, 12, 25));
        JLabel tit = new JLabel("[!] Alertas de inventario");
        tit.setFont(new Font("Segoe UI", Font.BOLD, 18));
        tit.setForeground(GalaxTheme.TEXTO_INVERSO);
        JLabel sub = new JLabel(r.getMensaje());
        sub.setFont(GalaxTheme.FUENTE_BODY);
        sub.setForeground(new Color(255, 220, 200)); // crema cálido sobre rojo
        header.add(tit, BorderLayout.WEST);
        header.add(sub, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        // ---- Cuerpo: única sección con las alertas reales ----
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(15, 20, 15, 20));
        cuerpo.add(construirSeccionAlertas(alertas), BorderLayout.CENTER);
        add(cuerpo, BorderLayout.CENTER);

        // ---- Botón cerrar ----
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 10));
        bot.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JButton btn = GalaxTheme.botonPrimario("Cerrar");
        btn.addActionListener(e -> dispose());
        bot.add(btn);
        add(bot, BorderLayout.SOUTH);
    }

    /**
     * Construye la sección de alertas reales: productos con stock ≤ umbral.
     */
    private JPanel construirSeccionAlertas(List<Producto> alertas) {
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JLabel titulo = new JLabel("STOCK BAJO - Considerar reabastecer  (" + alertas.size() + ")");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.ADVERTENCIA);
        panel.add(titulo, BorderLayout.NORTH);

        if (alertas.isEmpty()) {
            JLabel ok = new JLabel("<html><div style='color:rgb(20,140,80); padding:20px;'>"
                + "[OK] Ningún producto con stock bajo el mínimo configurado.</div></html>");
            ok.setBackground(GalaxTheme.FONDO_PANEL);
            ok.setOpaque(true);
            panel.add(ok, BorderLayout.CENTER);
            return panel;
        }

        DefaultTableModel m = new DefaultTableModel(
            new Object[]{"Producto", "Categoría", "Stock actual", "Umbral mín."}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        for (Producto p : alertas) {
            m.addRow(new Object[]{p.getNombre(), p.getCategoria(), p.getStock(), p.getStockMinimo()});
        }
        JTable t = construirTablaEstilizada(m);

        JScrollPane scroll = new JScrollPane(t);
        scroll.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1));
        panel.add(scroll, BorderLayout.CENTER);
        return panel;
    }

    private JTable construirTablaEstilizada(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setFont(GalaxTheme.FUENTE_BODY);
        t.setRowHeight(26);
        t.setShowGrid(false);
        t.setBackground(GalaxTheme.FONDO_PANEL);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JTableHeader header = t.getTableHeader();
        header.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        header.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        header.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return t;
    }
}

package galax.erp.vista;

import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.FilaReposicion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ReposicionPanel — pestaña "Reposición" del módulo Inventario (RF-INV-04, Could).
 * Espejo de galax_reposicion_sugerencia.html: por cada producto con rotación calcula
 * el consumo promedio en una ventana, los días de cobertura del stock actual y una
 * cantidad sugerida para cubrir un horizonte. El usuario selecciona productos y el
 * botón "Generar OC" lo lleva al módulo Compras (RF-COM-02) para crear la orden.
 */
public class ReposicionPanel extends JPanel {

    private final String token;
    private final Runnable irACompras;
    private final ReposicionConfig config;

    // Ventanas configurables (semanas): consumo histórico y horizonte a cubrir.
    private final Integer[] OPC_CONSUMO = {2, 4, 8, 12};
    private final Integer[] OPC_CUBRIR  = {1, 2, 4};
    private JComboBox<String> cbConsumo;
    private JComboBox<String> cbCubrir;
    private JButton btnGenerar;

    private DefaultTableModel modelo;
    private JTable tabla;
    private JLabel lblPie;
    private final List<FilaReposicion> filas = new ArrayList<>();

    public ReposicionPanel(String token, Runnable irACompras, ReposicionConfig config) {
        this.token = token;
        this.irACompras = irACompras;
        this.config = config;

        setLayout(new BorderLayout(0, 11));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirControles(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        lblPie = new JLabel(" ");
        lblPie.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(lblPie, BorderLayout.SOUTH);

        cargar();
    }

    private JComponent construirControles() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JPanel izq = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        izq.setOpaque(false);
        cbConsumo = new JComboBox<>(new String[]{"Consumo: últimas 2 semanas",
            "Consumo: últimas 4 semanas", "Consumo: últimas 8 semanas", "Consumo: últimas 12 semanas"});
        cbConsumo.setSelectedIndex(indiceDe(OPC_CONSUMO, config.semanasConsumo)); // desde la config compartida
        cbConsumo.setFont(GalaxTheme.FUENTE_BODY);
        cbConsumo.addActionListener(e -> cargar());
        cbCubrir = new JComboBox<>(new String[]{"Cubrir: 1 semana", "Cubrir: 2 semanas", "Cubrir: 4 semanas"});
        cbCubrir.setSelectedIndex(indiceDe(OPC_CUBRIR, config.semanasCubrir));
        cbCubrir.setFont(GalaxTheme.FUENTE_BODY);
        cbCubrir.addActionListener(e -> cargar());
        izq.add(cbConsumo);
        izq.add(cbCubrir);

        btnGenerar = GalaxTheme.botonPrimario("Generar OC");
        btnGenerar.addActionListener(e -> generarOC());
        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        der.setOpaque(false);
        der.add(btnGenerar);

        barra.add(izq, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    private JComponent construirTabla() {
        modelo = new DefaultTableModel(
            new Object[]{"", "Producto", "Consumo", "Stock", "Cobertura", "Sugerido"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return c == 0; }
            @Override public Class<?> getColumnClass(int c) { return c == 0 ? Boolean.class : Object.class; }
        };
        tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {32, 240, 100, 70, 110, 90};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        DefaultTableCellRenderer der = new DefaultTableCellRenderer();
        der.setHorizontalAlignment(SwingConstants.RIGHT);
        tabla.getColumnModel().getColumn(2).setCellRenderer(der);
        tabla.getColumnModel().getColumn(3).setCellRenderer(der);
        tabla.getColumnModel().getColumn(4).setCellRenderer(new CoberturaRenderer());
        tabla.getColumnModel().getColumn(5).setCellRenderer(der);
        // Recalcula el contador del botón al marcar/desmarcar.
        modelo.addTableModelListener(e -> { if (e.getColumn() == 0) actualizarContador(); });

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void cargar() {
        int semCons = OPC_CONSUMO[cbConsumo.getSelectedIndex()];
        int semCubrir = OPC_CUBRIR[cbCubrir.getSelectedIndex()];
        // Publica la selección a la config COMPARTIDA para que el dashboard use el mismo criterio.
        config.semanasConsumo = semCons;
        config.semanasCubrir = semCubrir;
        modelo.setRowCount(0);
        filas.clear();
        filas.addAll(InventarioConsultaController.sugerenciasReposicion(token, semCons, semCubrir));

        int conSugerencia = 0;
        for (FilaReposicion f : filas) {
            boolean requiere = f.sugerido > 0;
            if (requiere) conSugerencia++;
            modelo.addRow(new Object[]{
                requiere,                                   // marcado por defecto si requiere reposición
                f.nombre,
                fmtConsumo(f.consumoSemana) + "/sem",
                f.stock,
                f.coberturaDias + " días",
                requiere ? String.valueOf(f.sugerido) : "—"
            });
        }
        lblPie.setText(filas.isEmpty()
            ? "Sin productos con rotación en la ventana seleccionada."
            : conSugerencia + " de " + filas.size() + " producto(s) por debajo del horizonte · "
              + "el resto tiene cobertura suficiente");
        actualizarContador();
    }

    private void actualizarContador() {
        int n = 0;
        for (int r = 0; r < modelo.getRowCount(); r++)
            if (Boolean.TRUE.equals(modelo.getValueAt(r, 0)) && filas.get(r).sugerido > 0) n++;
        btnGenerar.setText("Generar OC (" + n + ")");
        btnGenerar.setEnabled(n > 0);
    }

    private void generarOC() {
        List<String> seleccion = new ArrayList<>();
        for (int r = 0; r < modelo.getRowCount(); r++)
            if (Boolean.TRUE.equals(modelo.getValueAt(r, 0)) && filas.get(r).sugerido > 0)
                seleccion.add(filas.get(r).nombre + " (" + filas.get(r).sugerido + " u.)");
        if (seleccion.isEmpty()) {
            mostrarInfo("Marque al menos un producto con sugerencia para generar la orden.");
            return;
        }
        String detalle = String.join("\n  · ", seleccion);
        int op = JOptionPane.showConfirmDialog(this,
            "Se sugieren " + seleccion.size() + " producto(s) para reposición:\n\n  · " + detalle
            + "\n\nLa orden de compra se crea en el módulo Compras. ¿Ir a Compras ahora?",
            "Generar orden de compra", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (op == JOptionPane.YES_OPTION && irACompras != null) irACompras.run();
    }

    /** Consumo semanal: entero si es alto, con un decimal si es de baja rotación (evita "0/sem"). */
    /** Índice del valor en las opciones (para preseleccionar el combo desde la config). */
    private static int indiceDe(Integer[] opciones, int valor) {
        for (int i = 0; i < opciones.length; i++) if (opciones[i] == valor) return i;
        return 1;   // 4 semanas / 2 semanas por defecto
    }

    private static String fmtConsumo(double v) {
        if (v >= 10) return String.valueOf(Math.round(v));
        double r = Math.round(v * 10) / 10.0;
        return (r == Math.floor(r)) ? String.valueOf((long) r) : String.valueOf(r);
    }

    private void mostrarInfo(String msg) {
        lblPie.setText(msg);
        lblPie.setForeground(GalaxTheme.TEXTO_TERCIARIO);
    }

    /** Colorea la cobertura: rojo si ≤ 3 días, ámbar si ≤ 7, verde si holgada. */
    private class CoberturaRenderer extends DefaultTableCellRenderer {
        @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean sel,
                                                                 boolean foco, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, value, sel, foco, row, col);
            setHorizontalAlignment(SwingConstants.RIGHT);
            if (!sel && row >= 0 && row < filas.size()) {
                int dias = filas.get(row).coberturaDias;
                if (dias <= 3)      c.setForeground(GalaxTheme.ACCION_CRITICA);
                else if (dias <= 7) c.setForeground(new Color(0x9A, 0x6A, 0x1B));
                else                c.setForeground(GalaxTheme.EXITO);
            } else if (!sel) {
                c.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            }
            return c;
        }
    }
}

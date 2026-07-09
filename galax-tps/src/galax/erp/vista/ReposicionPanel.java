package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.InventarioConsultaController;
import galax.erp.controlador.InventarioConsultaController.FilaReposicion;
import galax.erp.dominio.Proveedor;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    /**
     * INV-04 c3: toma las sugerencias marcadas como base de una orden de compra. Como una OC
     * es de un solo proveedor, agrupa los productos por su proveedor preferido (el más barato)
     * y abre una OC borrador precargada por cada proveedor. Los productos sin proveedor asignado
     * se informan y se omiten.
     */
    private void generarOC() {
        // 1) Recoger la selección (idProducto → cantidad sugerida) y el nombre para los avisos.
        Map<Integer, Integer> seleccion = new LinkedHashMap<>();
        Map<Integer, String> nombrePorId = new LinkedHashMap<>();
        for (int r = 0; r < modelo.getRowCount(); r++) {
            FilaReposicion f = filas.get(r);
            if (Boolean.TRUE.equals(modelo.getValueAt(r, 0)) && f.sugerido > 0) {
                seleccion.put(f.idProducto, f.sugerido);
                nombrePorId.put(f.idProducto, f.nombre);
            }
        }
        if (seleccion.isEmpty()) {
            mostrarInfo("Marque al menos un producto con sugerencia para generar la orden.");
            return;
        }

        // 2) Agrupar por proveedor preferido; separar los que no tienen proveedor.
        Map<Integer, Map<Integer, Integer>> porProveedor = new LinkedHashMap<>();
        List<String> sinProveedor = new ArrayList<>();
        for (Map.Entry<Integer, Integer> e : seleccion.entrySet()) {
            Integer prov = ComprasController.proveedorPreferido(token, e.getKey());
            if (prov == null) sinProveedor.add(nombrePorId.get(e.getKey()));
            else porProveedor.computeIfAbsent(prov, k -> new LinkedHashMap<>()).put(e.getKey(), e.getValue());
        }
        if (porProveedor.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Ninguno de los productos seleccionados tiene un proveedor asignado.\n"
                + "Asígnalo en Compras › Proveedores antes de generar la orden.",
                "Sin proveedor", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        // 3) Abrir una OC precargada por proveedor (modal, secuencial).
        List<Proveedor> proveedores = ComprasController.listarProveedores(token);
        Window owner = SwingUtilities.getWindowAncestor(this);
        int abiertas = 0, guardadas = 0;
        for (Map.Entry<Integer, Map<Integer, Integer>> grupo : porProveedor.entrySet()) {
            OrdenCompraEditorDialog dlg = new OrdenCompraEditorDialog(owner, token, proveedores);
            dlg.precargar(grupo.getKey(), grupo.getValue());
            dlg.setVisible(true);
            abiertas++;
            if (dlg.fueGuardado()) guardadas++;
        }

        StringBuilder msg = new StringBuilder();
        msg.append(guardadas).append(" de ").append(abiertas).append(" orden(es) guardada(s)");
        if (!sinProveedor.isEmpty())
            msg.append("  ·  sin proveedor (omitidos): ").append(String.join(", ", sinProveedor));
        mostrarInfo(msg.toString());
        cargar();
        if (irACompras != null) irACompras.run();   // aterriza en "Órdenes de compra"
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

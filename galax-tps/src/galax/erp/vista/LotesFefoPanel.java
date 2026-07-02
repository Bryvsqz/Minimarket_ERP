package galax.erp.vista;

import galax.erp.controlador.InventarioController;
import galax.erp.dominio.Lote;
import galax.erp.dominio.Producto;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * LotesFefoPanel — pestaña "Lotes / FEFO" del módulo Inventario (RF-INV-01, Must).
 * Espejo de galax_control_lotes_fefo.html. Muestra los lotes ordenados por
 * fecha de vencimiento (FEFO: primero en vencer, primero en salir), resaltando en
 * ámbar los que vencen en ≤ 30 días y en rojo los ya vencidos.
 *
 * Coherente con el bloqueo FEFO del POS: la venta sólo despacha lotes vendibles
 * (LoteDAO.listarVendiblesFEFO), por lo que aquí los lotes en rojo son justo los que
 * el POS rechaza. Desde aquí el Administrador/Gerente abre el ingreso de mercadería
 * (diálogo modal) que crea nuevos lotes.
 */
public class LotesFefoPanel extends JPanel {

    private final String token;
    private final boolean puedeIngresar;
    private static final int DIAS_ALERTA = 30;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private DefaultTableModel modeloTabla;
    private JTable tabla;
    private JLabel labelMensaje;
    private JLabel kpiTotal, kpiAlerta, kpiVencidos;
    private JCheckBox chkSoloAlertas;

    public LotesFefoPanel(String token) {
        this.token = token;
        this.puedeIngresar = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)
                          || GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);

        setLayout(new BorderLayout(0, 13));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        JPanel norte = new JPanel(new BorderLayout(0, 13));
        norte.setOpaque(false);
        norte.add(construirBarra(), BorderLayout.NORTH);
        norte.add(construirPanelKpis(), BorderLayout.CENTER);
        add(norte, BorderLayout.NORTH);

        add(construirPanelTabla(), BorderLayout.CENTER);

        labelMensaje = new JLabel(" ");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        add(labelMensaje, BorderLayout.SOUTH);

        cargarLotes(false);
    }

    // ── Construcción ─────────────────────────────────────────────────────────

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout(10, 0));
        barra.setOpaque(false);

        JLabel titulo = new JLabel("Control de lotes — FEFO");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titulo, BorderLayout.WEST);

        JPanel acciones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        acciones.setOpaque(false);
        chkSoloAlertas = new JCheckBox("Solo alertas ≤ 30 días");
        chkSoloAlertas.setFont(GalaxTheme.FUENTE_BODY);
        chkSoloAlertas.setOpaque(false);
        chkSoloAlertas.addActionListener(e -> cargarLotes(chkSoloAlertas.isSelected()));
        JButton btnRef = GalaxTheme.botonSecundario("Refrescar");
        btnRef.addActionListener(e -> cargarLotes(chkSoloAlertas.isSelected()));
        acciones.add(chkSoloAlertas);
        acciones.add(btnRef);
        if (puedeIngresar) {
            JButton btnIngreso = GalaxTheme.botonPrimario("Ingreso directo");
            btnIngreso.setToolTipText("Entrada sin orden de compra; si viene de una OC, use Compras › Recepción");
            btnIngreso.addActionListener(e -> abrirIngreso());
            acciones.add(btnIngreso);
        }
        barra.add(acciones, BorderLayout.EAST);
        return barra;
    }

    private JPanel construirPanelKpis() {
        JPanel panel = new JPanel(new GridLayout(1, 3, 12, 0));
        panel.setOpaque(false);
        kpiTotal    = new JLabel("—");
        kpiAlerta   = new JLabel("—");
        kpiVencidos = new JLabel("—");
        panel.add(kpiCard("Lotes activos", kpiTotal,    Tono.NEUTRO));
        panel.add(kpiCard("Alertas ≤ 30d", kpiAlerta,   Tono.ADVERTENCIA));
        panel.add(kpiCard("Vencidos",      kpiVencidos, Tono.CRITICO));
        return panel;
    }

    /** KPI compacto con barra lateral de color (mismo lenguaje que Componentes.kpiCard). */
    private JPanel kpiCard(String titulo, JLabel valorLbl, Tono tono) {
        final Color color;
        switch (tono) {
            case ADVERTENCIA: color = GalaxTheme.ADVERTENCIA; break;
            case CRITICO:     color = GalaxTheme.ACCION_CRITICA; break;
            default:          color = GalaxTheme.TEXTO_TERCIARIO;
        }
        JPanel card = new JPanel(new BorderLayout(0, 4)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(GalaxTheme.BORDE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(color);
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(12, 18, 12, 18));
        JLabel tit = new JLabel(titulo);
        tit.setFont(GalaxTheme.FUENTE_CAPTION);
        tit.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        valorLbl.setFont(new Font("Segoe UI", Font.BOLD, 26));
        valorLbl.setForeground(tono == Tono.CRITICO ? GalaxTheme.ACCION_CRITICA : GalaxTheme.TEXTO_PRINCIPAL);
        card.add(tit, BorderLayout.NORTH);
        card.add(valorLbl, BorderLayout.CENTER);
        return card;
    }

    private JComponent construirPanelTabla() {
        modeloTabla = new DefaultTableModel(
            new Object[]{"ID Lote", "Producto", "N.° Lote", "Vencimiento", "Stock", "Costo/u.", "Estado", "Alerta"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        tabla = new JTable(modeloTabla);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {55, 200, 130, 100, 55, 85, 80, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);

        // Colorea la fila según la alerta (rojo = vencido, ámbar = próximo).
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable t, Object value, boolean selected, boolean focused, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, value, selected, focused, row, col);
                if (!selected) {
                    String alerta = (String) modeloTabla.getValueAt(row, 7);
                    if ("VENCIDO".equals(alerta))      c.setBackground(new Color(0xFBEDED));
                    else if ("PRÓXIMO".equals(alerta)) c.setBackground(new Color(0xFBF1DF));
                    else                               c.setBackground(GalaxTheme.FONDO_PANEL);
                }
                return c;
            }
        };
        for (int i = 0; i < modeloTabla.getColumnCount(); i++)
            tabla.getColumnModel().getColumn(i).setCellRenderer(renderer);

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────

    private void cargarLotes(boolean soloAlertas) {
        modeloTabla.setRowCount(0);
        // Mapa id_producto → nombre para mostrar el producto de cada lote (el POJO Lote
        // solo trae id_producto; el nombre se resuelve del catálogo en una sola consulta).
        Map<Integer, String> nombres = new HashMap<>();
        for (Producto p : InventarioController.listarProductos(token))
            nombres.put(p.getId(), p.getNombre());

        List<Lote> lotes = soloAlertas
            ? InventarioController.listarLotesProximosVencer(token, DIAS_ALERTA)
            : InventarioController.listarTodosLotes(token);

        LocalDate hoy = LocalDate.now();
        int cTotal = 0, cAlerta = 0, cVencidos = 0;
        for (Lote l : lotes) {
            String alerta = "";
            long dias = hoy.until(l.getFechaVencimiento(), ChronoUnit.DAYS);
            if (dias < 0)                 { alerta = "VENCIDO"; cVencidos++; }
            else if (dias <= DIAS_ALERTA) { alerta = "PRÓXIMO"; cAlerta++;  }
            cTotal++;
            modeloTabla.addRow(new Object[]{
                l.getId(),
                nombres.getOrDefault(l.getIdProducto(), "Producto " + l.getIdProducto()),
                l.getNumeroLote(),
                l.getFechaVencimiento().format(FMT),
                l.getStockLote(), Fmt.soles(l.getCostoUnitario()),
                l.getEstado(), alerta
            });
        }
        kpiTotal.setText(String.valueOf(cTotal));
        kpiAlerta.setText(String.valueOf(cAlerta));
        kpiVencidos.setText(String.valueOf(cVencidos));

        if (cVencidos > 0 || cAlerta > 0)
            mostrarAdvertencia(cVencidos + " vencido(s) · " + cAlerta + " próximo(s) a vencer");
        else
            mostrarInfo("Lotes cargados: " + cTotal);
    }

    private void abrirIngreso() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        IngresoMercaderiaDialog dlg = new IngresoMercaderiaDialog(owner, token);
        dlg.setVisible(true);          // modal: bloquea hasta cerrarse
        cargarLotes(chkSoloAlertas.isSelected());  // refleja los lotes recién creados
    }

    private void mostrarInfo(String msg) {
        labelMensaje.setText(msg);
        labelMensaje.setForeground(GalaxTheme.TEXTO_TERCIARIO);
    }
    private void mostrarAdvertencia(String msg) {
        labelMensaje.setText("⚠  " + msg);
        labelMensaje.setForeground(new Color(0x9A6A1B));
    }
}

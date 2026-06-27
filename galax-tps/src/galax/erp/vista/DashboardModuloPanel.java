package galax.erp.vista;

import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * DashboardModuloPanel — Nivel 2 de la navegación RBAC: el dashboard de un módulo.
 *
 * Patrón común de los 5 módulos (Ventas, Inventario, Compras, Finanzas, RR. HH.):
 * encabezado + sub-pestañas ("Resumen" + pantallas operativas) + KPI cards + zona de
 * gráfico. En M0 las pestañas operativas son placeholders navegables; sus pantallas
 * reales (lista + diálogo) se construyen en M1-M5.
 */
public class DashboardModuloPanel extends JPanel {

    /**
     * @param titulo      nombre del módulo
     * @param subtitulo   descripción corta
     * @param kpis        fila de KPI cards (construida con {@link Componentes#filaKpis})
     * @param chartTitulo título de la zona de gráfico placeholder
     * @param pestanas    nombres de las pantallas operativas (pestañas placeholder)
     * @param acciones    componente opcional de acciones (p. ej. botón de gestión); puede ser null
     */
    public DashboardModuloPanel(String titulo, String subtitulo, JPanel kpis,
                                String chartTitulo, String[] pestanas, JComponent acciones) {
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(28, 32, 28, 32));

        // Encabezado
        JPanel norte = new JPanel(new BorderLayout());
        norte.setOpaque(false);
        norte.add(Componentes.encabezadoSeccion(titulo, subtitulo), BorderLayout.WEST);
        if (acciones != null) norte.add(acciones, BorderLayout.EAST);
        norte.setBorder(new EmptyBorder(0, 0, 18, 0));
        add(norte, BorderLayout.NORTH);

        // Pestañas: Resumen + operativas
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tabs.addTab("Resumen", construirResumen(kpis, chartTitulo));
        if (pestanas != null) {
            for (String p : pestanas) tabs.addTab(p, placeholderPantalla(p));
        }
        add(tabs, BorderLayout.CENTER);
    }

    private JComponent construirResumen(JPanel kpis, String chartTitulo) {
        JPanel raiz = new JPanel();
        raiz.setLayout(new BoxLayout(raiz, BoxLayout.Y_AXIS));
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(18, 4, 4, 4));

        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        raiz.add(kpis);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        JPanel grafico = Componentes.zonaGrafico(chartTitulo, "Métrica del período");
        grafico.setAlignmentX(Component.LEFT_ALIGNMENT);
        raiz.add(grafico);

        JScrollPane sp = new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    private JComponent placeholderPantalla(String nombre) {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        JLabel l = new JLabel("<html><center><span style='color:rgb(108,117,125);'>"
            + "Pantalla <b>" + nombre + "</b><br>Se construye en su módulo (lista + diálogo contra la BD).</span></center></html>");
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setHorizontalAlignment(SwingConstants.CENTER);
        p.add(l);
        return p;
    }
}

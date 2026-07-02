package galax.erp.vista;

import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.Componentes;
import galax.erp.vista.componentes.Componentes.Tono;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * DashboardGeneralPanel — Nivel 1 de la navegación RBAC: el dashboard general.
 *
 * Adapta su contenido al rol (mismo marco, distinta lectura):
 *   - ADMINISTRADOR → vista "operativa": KPIs del día + "Requiere tu atención".
 *   - GERENTE       → "torre de control": KPIs del mes + "La ruta del negocio".
 *
 * En M0 es un placeholder NAVEGABLE: la estructura RBAC y las KPI cards están
 * rotuladas, pero los valores reales se cablean al construir cada módulo (M1-M5).
 */
public class DashboardGeneralPanel extends JPanel {

    public DashboardGeneralPanel(Usuario usuario) {
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        boolean gerente = usuario.esGerente();
        String nombreCap = capitalizar(usuario.getUsuario());

        JPanel raiz = new JPanel();
        raiz.setLayout(new BoxLayout(raiz, BoxLayout.Y_AXIS));
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        raiz.setBorder(new EmptyBorder(28, 32, 28, 32));

        // Encabezado / saludo
        String subtitulo = gerente
            ? "Torre de control · visión del negocio del mes"
            : "Resumen operativo del día";
        JPanel enc = Componentes.encabezadoSeccion("Hola, " + nombreCap, subtitulo);
        enc.setAlignmentX(Component.LEFT_ALIGNMENT);
        raiz.add(enc);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        // KPIs (rotuladas, valor placeholder "—")
        JPanel kpis = gerente ? kpisGerente() : kpisAdministrador();
        kpis.setAlignmentX(Component.LEFT_ALIGNMENT);
        kpis.setMaximumSize(new Dimension(Integer.MAX_VALUE, 120));
        raiz.add(kpis);
        raiz.add(Box.createRigidArea(new Dimension(0, 20)));

        // Sección central
        JPanel central = gerente ? rutaDelNegocio() : requiereAtencion();
        central.setAlignmentX(Component.LEFT_ALIGNMENT);
        raiz.add(central);

        add(new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER) {{
                setBorder(null);
                getVerticalScrollBar().setUnitIncrement(16);
            }}, BorderLayout.CENTER);
    }

    // ---------- KPIs por rol (espejo de los mockups) ----------

    private JPanel kpisAdministrador() {
        return Componentes.filaKpis(
            Componentes.kpiCard("Ventas de hoy", "—", "Total cobrado en el día", Tono.NEUTRO),
            Componentes.kpiCard("Tickets hoy", "—", "Comprobantes emitidos", Tono.NEUTRO),
            Componentes.kpiCard("Stock bajo", "—", "Productos bajo el mínimo", Tono.ADVERTENCIA),
            Componentes.kpiCard("Lotes ≤ 30 días", "—", "Por vencer pronto", Tono.ADVERTENCIA)
        );
    }

    private JPanel kpisGerente() {
        return Componentes.filaKpis(
            Componentes.kpiCard("Ventas del mes", "—", "Avance vs. meta", Tono.NEUTRO),
            Componentes.kpiCard("Margen bruto", "—", "Resultado del mes", Tono.EXITO),
            Componentes.kpiCard("Por aprobar", "—", "Órdenes sobre el umbral", Tono.ADVERTENCIA),
            Componentes.kpiCard("Caja del día", "—", "Efectivo y digital", Tono.NEUTRO)
        );
    }

    // ---------- Secciones centrales ----------

    /** Admin: lista de pendientes "Requiere tu atención" (placeholder navegable). */
    private JPanel requiereAtencion() {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 20, 18, 20)));

        JLabel t = new JLabel("Requiere tu atención");
        t.setFont(GalaxTheme.FUENTE_SUBTITULO);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(t, BorderLayout.NORTH);

        JPanel lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        lista.add(itemPendiente("Productos con stock bajo", "Revisar reposición en Inventario"));
        lista.add(itemPendiente("Lotes próximos a vencer", "Control FEFO en Inventario"));
        lista.add(itemPendiente("Órdenes de compra en borrador", "Completar y enviar en Compras"));
        lista.add(itemPendiente("Comprobantes del día", "Cierre y arqueo en Ventas"));
        card.add(lista, BorderLayout.CENTER);
        return card;
    }

    /** Gerente: "La ruta del negocio" (5 pasos encadenados) + zona de gráfico. */
    private JPanel rutaDelNegocio() {
        JPanel cont = new JPanel();
        cont.setLayout(new BoxLayout(cont, BoxLayout.Y_AXIS));
        cont.setOpaque(false);

        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(18, 20, 18, 20)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t = new JLabel("La ruta del negocio");
        t.setFont(GalaxTheme.FUENTE_SUBTITULO);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(t, BorderLayout.NORTH);

        JPanel pasos = new JPanel(new GridLayout(1, 5, 12, 0));
        pasos.setOpaque(false);
        pasos.add(pasoRuta("Compras", "Aprobaciones pendientes"));
        pasos.add(pasoRuta("Inventario", "Alertas de stock"));
        pasos.add(pasoRuta("Ventas", "Avance de meta"));
        pasos.add(pasoRuta("Finanzas", "Margen del mes"));
        pasos.add(pasoRuta("RR. HH.", "Evaluaciones"));
        card.add(pasos, BorderLayout.CENTER);

        cont.add(card);
        cont.add(Box.createRigidArea(new Dimension(0, 20)));
        JPanel grafico = Componentes.zonaGrafico("Ventas de los últimos 6 meses", "Tendencia mensual");
        grafico.setAlignmentX(Component.LEFT_ALIGNMENT);
        cont.add(grafico);
        return cont;
    }

    // ---------- piezas pequeñas ----------

    private JPanel itemPendiente(String titulo, String accion) {
        JPanel fila = new JPanel(new BorderLayout());
        fila.setOpaque(false);
        fila.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(10, 2, 10, 2)));

        JLabel l = new JLabel("•  " + titulo);
        l.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);

        JLabel a = new JLabel(accion);
        a.setFont(GalaxTheme.FUENTE_CAPTION);
        a.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        a.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo

        fila.add(l, BorderLayout.WEST);
        fila.add(a, BorderLayout.EAST);
        return fila;
    }

    private JPanel pasoRuta(String titulo, String detalle) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true),
            new EmptyBorder(12, 12, 12, 12)));

        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        t.setForeground(GalaxTheme.ACCION_PRIMARIA);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel d = new JLabel("<html><span style='color:rgb(108,117,125);'>" + detalle + "</span></html>");
        d.setFont(GalaxTheme.FUENTE_CAPTION);
        d.setAlignmentX(Component.LEFT_ALIGNMENT);

        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        p.add(d);
        return p;
    }

    private static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return "Usuario";
        return Character.toUpperCase(s.charAt(0)) + (s.length() > 1 ? s.substring(1) : "");
    }
}

package galax.erp.vista.componentes;

import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Componentes — fábrica de piezas visuales reutilizables del ERP (sobre GalaxTheme).
 *
 * Centraliza los bloques que se repiten en los dashboards y pantallas de todos los
 * módulos (KPI card, zona de gráfico placeholder, encabezado de sección), para que
 * M1-M5 los reutilicen y la UI mantenga una identidad consistente. Es el equivalente
 * "de módulo" a lo que GalaxTheme es "de marca": si cambia el look de una KPI card,
 * se cambia aquí una sola vez.
 */
public final class Componentes {

    private Componentes() { /* utilidad estática */ }

    /** Tono de la barra de estado/acento de una KPI card. */
    public enum Tono { NEUTRO, EXITO, ADVERTENCIA, CRITICO }

    private static Color colorDe(Tono t) {
        switch (t) {
            case EXITO:       return GalaxTheme.EXITO;
            case ADVERTENCIA: return GalaxTheme.ADVERTENCIA;
            case CRITICO:     return GalaxTheme.ACCION_CRITICA;
            default:          return GalaxTheme.TEXTO_TERCIARIO;
        }
    }

    /**
     * Tarjeta de indicador (KPI): barra vertical de color a la izquierda, título en
     * caption, métrica grande y subtítulo descriptivo. Mismo lenguaje visual que el
     * dashboard del TPS (un solo canal de color: la barra lateral).
     */
    public static JPanel kpiCard(String titulo, String metrica, String subtitulo, Tono tono) {
        final Color colorEstado = colorDe(tono);

        JPanel card = new JPanel() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(GalaxTheme.BORDE);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.setColor(colorEstado);
                g2.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
                g2.dispose();
            }
        };
        card.setLayout(new BorderLayout());
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(16, 20, 16, 20));

        JLabel lblTitulo = new JLabel(titulo.toUpperCase());
        lblTitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblTitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblTitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblMetrica = new JLabel(metrica);
        lblMetrica.setFont(new Font("Segoe UI", Font.BOLD, 22));
        lblMetrica.setForeground(tono == Tono.CRITICO ? GalaxTheme.ACCION_CRITICA : GalaxTheme.TEXTO_PRINCIPAL);
        lblMetrica.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblMetrica.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo

        JLabel lblSubtitulo = new JLabel(subtitulo);
        lblSubtitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblSubtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblSubtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblSubtitulo.setBorder(new EmptyBorder(0, 0, 0, 3));

        JPanel contenido = new JPanel();
        contenido.setLayout(new BoxLayout(contenido, BoxLayout.Y_AXIS));
        contenido.setOpaque(false);
        contenido.add(lblTitulo);
        contenido.add(Box.createRigidArea(new Dimension(0, 10)));
        contenido.add(lblMetrica);
        contenido.add(Box.createRigidArea(new Dimension(0, 4)));
        contenido.add(lblSubtitulo);

        card.add(contenido, BorderLayout.CENTER);
        return card;
    }

    /**
     * Zona de gráfico placeholder: card con título y un recuadro de borde punteado
     * que indica dónde irá el gráfico real (se cablea al construir cada módulo, M1-M5).
     */
    public static JPanel zonaGrafico(String titulo, String descripcion) {
        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)
        ));

        JLabel lblTitulo = new JLabel(titulo);
        lblTitulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        lblTitulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        card.add(lblTitulo, BorderLayout.NORTH);

        JPanel marcador = new JPanel(new GridBagLayout()) {
            @Override protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.BORDE);
                g2.setStroke(new BasicStroke(1.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND,
                    1f, new float[]{6f, 6f}, 0f));
                g2.drawRoundRect(2, 2, getWidth() - 5, getHeight() - 5, 10, 10);
                g2.dispose();
            }
        };
        marcador.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        marcador.setPreferredSize(new Dimension(0, 180));

        JLabel txt = new JLabel("<html><center><span style='color:rgb(150,158,167);'>"
            + "📊 " + descripcion + "<br>Se cablea con datos reales al construir el módulo.</span></center></html>");
        txt.setFont(GalaxTheme.FUENTE_BODY);
        txt.setHorizontalAlignment(SwingConstants.CENTER);
        marcador.add(txt);

        card.add(marcador, BorderLayout.CENTER);
        return card;
    }

    /** Encabezado de sección: título grande + subtítulo en caption. */
    public static JPanel encabezadoSeccion(String titulo, String subtitulo) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setOpaque(false);

        JLabel t = new JLabel(titulo);
        t.setFont(new Font("Segoe UI", Font.BOLD, 24));
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        t.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo

        JLabel s = new JLabel(subtitulo);
        s.setFont(GalaxTheme.FUENTE_BODY);
        s.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        s.setBorder(new EmptyBorder(0, 0, 0, 3));

        p.add(t);
        p.add(Box.createRigidArea(new Dimension(0, 4)));
        p.add(s);
        return p;
    }

    /** Grilla responsiva de KPI cards (4 por fila por defecto). */
    public static JPanel filaKpis(JPanel... cards) {
        JPanel fila = new JPanel(new GridLayout(1, cards.length, 16, 16));
        fila.setOpaque(false);
        for (JPanel c : cards) fila.add(c);
        return fila;
    }

    // ====================================================================
    //   Piezas espejo de los mockups (pill, barra, KPI plano)
    // ====================================================================

    /**
     * KPI plano estilo mockup: tarjeta blanca con borde, título pequeño en gris y
     * una métrica grande. Sin barra lateral de color (se usa en el Resumen de módulo).
     */
    public static JPanel kpiPlano(String titulo, String metrica) {
        return kpiPlano(titulo, metrica, GalaxTheme.TEXTO_PRINCIPAL);
    }

    /**
     * Variante con color de métrica, para los KPIs que el mockup destaca
     * (p. ej. "OC por aprobar" en burgundy, "Resultado del mes" en verde).
     */
    public static JPanel kpiPlano(String titulo, String metrica, Color colorMetrica) {
        JPanel card = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(GalaxTheme.FONDO_PANEL);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.setColor(GalaxTheme.BORDE);
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 10, 10);
                g2.dispose();
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(11, 14, 12, 14));

        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.setBorder(new EmptyBorder(0, 0, 0, 3)); // evita recorte del último glifo

        JLabel m = new JLabel(metrica);
        m.setFont(new Font("Segoe UI", Font.BOLD, 18));
        m.setForeground(colorMetrica);
        m.setBorder(new EmptyBorder(0, 0, 0, 3));

        card.add(t, BorderLayout.NORTH);
        card.add(m, BorderLayout.SOUTH);
        return card;
    }

    /** Etiqueta tipo "pill" redondeada (badge de estado/segmento). */
    public static JLabel pill(String texto, Color fg, Color bg) {
        JLabel l = new JLabel(texto) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setFont(new Font("Segoe UI", Font.PLAIN, 11));
        l.setForeground(fg);
        l.setBorder(new EmptyBorder(2, 10, 2, 10));
        l.setOpaque(false);
        return l;
    }

    /**
     * Viste un label de estado con ícono Feather + texto. Reemplaza los prefijos
     * de texto "✓ / ✗ / ⚠": esos glifos no existen en la fuente de la UI y se
     * pintaban como rectángulos grises (tofu).
     */
    public static void mensaje(JLabel l, String icono, String texto, Color color) {
        l.setIcon(icono == null ? null : Iconos.icono(icono, 13, color));
        l.setIconTextGap(6);
        l.setText(texto);
        l.setForeground(color);
    }

    /**
     * Celda de tabla con un pill de estado: la burbuja conserva su tamaño natural
     * (texto centrado dentro) en vez de estirarse por toda la celda.
     */
    public static JComponent celdaPill(JTable t, boolean sel, String texto, Color fg, Color bg) {
        JPanel wrap = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
        wrap.setBackground(sel ? t.getSelectionBackground() : t.getBackground());
        wrap.add(pill(texto, fg, bg));
        return wrap;
    }

    /** Aplica el estilo estándar del ERP a una tabla de listado (fila alta, header plano). */
    public static void estilizarTabla(JTable t) {
        t.setFont(GalaxTheme.FUENTE_BODY);
        t.setRowHeight(34);
        t.setBackground(GalaxTheme.FONDO_PANEL);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        t.setSelectionBackground(new Color(248, 230, 230));
        t.setSelectionForeground(GalaxTheme.TEXTO_PRINCIPAL);
        t.setGridColor(GalaxTheme.BORDE_SUTIL);
        t.setShowVerticalLines(false);
        t.setFillsViewportHeight(true);
        t.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        t.getTableHeader().setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        t.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        t.getTableHeader().setReorderingAllowed(false);
    }

    /** Barra de progreso fina (pista gris + relleno) para metas y avances. */
    public static JComponent barra(double pct, Color fill) {
        final double p = Math.max(0, Math.min(100, pct));
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int h = getHeight();
                g2.setColor(new Color(0xF1, 0xF2, 0xF4));
                g2.fillRoundRect(0, 0, getWidth(), h, h, h);
                if (p > 0) {
                    int w = (int) Math.round(getWidth() * p / 100.0);
                    g2.setColor(fill);
                    g2.fillRoundRect(0, 0, Math.max(w, h), h, h, h);
                }
                g2.dispose();
            }
        };
        c.setPreferredSize(new Dimension(10, 9));
        return c;
    }
}

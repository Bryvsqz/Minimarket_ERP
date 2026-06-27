package galax.erp.vista.componentes;

import galax.util.GalaxTheme;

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

        JLabel lblSubtitulo = new JLabel(subtitulo);
        lblSubtitulo.setFont(GalaxTheme.FUENTE_CAPTION);
        lblSubtitulo.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lblSubtitulo.setAlignmentX(Component.LEFT_ALIGNMENT);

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

        JLabel s = new JLabel(subtitulo);
        s.setFont(GalaxTheme.FUENTE_BODY);
        s.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        s.setAlignmentX(Component.LEFT_ALIGNMENT);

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
}

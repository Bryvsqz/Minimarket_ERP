package galax.erp.vista.componentes;

import javax.swing.*;
import java.awt.*;

/**
 * PanelColumna — JPanel con BoxLayout vertical que, dentro de un JScrollPane, AJUSTA
 * su ancho al del viewport ({@code getScrollableTracksViewportWidth() == true}).
 *
 * Sin esto, un JPanel normal se dibuja a su ancho PREFERIDO; si ese ancho supera al
 * del viewport y el scroll horizontal está desactivado, el contenido se RECORTA por la
 * derecha (bug típico de los dashboards con selector de rango). Con este panel las
 * tarjetas (maxWidth = MAX_VALUE) se estiran al ancho disponible y nada se corta.
 */
public class PanelColumna extends JPanel implements Scrollable {

    public PanelColumna() {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int orient, int dir) { return 16; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int orient, int dir) { return 120; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}

package galax.erp.vista.componentes;

import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * ToggleSegmentado — selector segmentado estilo mockup: una fila de opciones
 * pegadas dentro de un borde común; la activa se pinta en burdeos con texto
 * blanco (p. ej. "Contado | Crédito", "Efectivo | Transferencia" o las
 * categorías de gasto). Reemplaza a los JComboBox donde el mockup usa toggles.
 */
public class ToggleSegmentado extends JPanel {

    private final String[] opciones;
    private final JLabel[] segmentos;
    private int activo = 0;
    private Runnable onChange;

    public ToggleSegmentado(String... opciones) {
        this.opciones  = opciones;
        this.segmentos = new JLabel[opciones.length];

        setLayout(new GridLayout(1, opciones.length));
        setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        setBackground(GalaxTheme.FONDO_PANEL);

        for (int i = 0; i < opciones.length; i++) {
            final int idx = i;
            JLabel seg = new JLabel(opciones[i], SwingConstants.CENTER);
            seg.setFont(GalaxTheme.FUENTE_CAPTION);
            seg.setOpaque(true);
            seg.setBorder(new EmptyBorder(7, 8, 7, 8));
            seg.setCursor(new Cursor(Cursor.HAND_CURSOR));
            seg.addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { seleccionar(idx); }
            });
            segmentos[i] = seg;
            add(seg);
        }
        pintar();
    }

    private void seleccionar(int idx) {
        if (idx == activo) return;
        activo = idx;
        pintar();
        if (onChange != null) onChange.run();
    }

    private void pintar() {
        for (int i = 0; i < segmentos.length; i++) {
            boolean act = (i == activo);
            segmentos[i].setBackground(act ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.FONDO_PANEL);
            segmentos[i].setForeground(act ? Color.WHITE : GalaxTheme.TEXTO_SECUNDARIO);
        }
    }

    /** Texto de la opción activa. */
    public String getSeleccion() { return opciones[activo]; }

    /** Selecciona por texto (sin disparar onChange); ignora valores desconocidos. */
    public void setSeleccion(String opcion) {
        for (int i = 0; i < opciones.length; i++)
            if (opciones[i].equalsIgnoreCase(opcion)) { activo = i; pintar(); return; }
    }

    /** Callback opcional al cambiar de opción (p. ej. recalcular un preview). */
    public void setOnChange(Runnable onChange) { this.onChange = onChange; }
}

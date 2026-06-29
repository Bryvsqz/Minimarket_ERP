package galax.erp.vista.componentes;

import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * PestanasModulo — tira de sub-pestañas estilo mockup (texto gris; la activa en
 * burgundy con subrayado de 2 px) con una línea inferior continua. Es la navegación
 * de segundo nivel DENTRO de un módulo: al hacer clic NO se abre ninguna ventana,
 * solo se notifica el índice para que el contenedor cambie la tarjeta visible.
 *
 * Componente transversal: lo estrena el módulo de Ventas y lo reutilizarán los demás.
 */
public class PestanasModulo extends JPanel {

    /** Callback al seleccionar una pestaña. */
    public interface OnSelect { void seleccion(int indice, String nombre); }

    private final List<Pestana> pestanas = new ArrayList<>();
    private final OnSelect callback;
    private int activo = 0;

    public PestanasModulo(String[] nombres, OnSelect callback) {
        this.callback = callback;
        setLayout(new FlowLayout(FlowLayout.LEFT, 18, 0));
        setOpaque(false);
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE));
        for (int i = 0; i < nombres.length; i++) {
            Pestana p = new Pestana(nombres[i], i);
            pestanas.add(p);
            add(p);
        }
        if (!pestanas.isEmpty()) pestanas.get(0).setActivo(true);
    }

    /** Selecciona programáticamente (sin disparar el callback). */
    public void marcar(int indice) {
        if (indice < 0 || indice >= pestanas.size()) return;
        activo = indice;
        for (int i = 0; i < pestanas.size(); i++) pestanas.get(i).setActivo(i == indice);
    }

    private void seleccionar(int indice) {
        if (indice == activo) return;
        marcar(indice);
        if (callback != null) callback.seleccion(indice, pestanas.get(indice).texto);
    }

    /** Una pestaña: label con subrayado de 2 px cuando está activa. */
    private class Pestana extends JLabel {
        private final String texto;
        private final int indice;

        Pestana(String texto, int indice) {
            super(texto);
            this.texto = texto;
            this.indice = indice;
            setFont(new Font("Segoe UI", Font.BOLD, 12));
            setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            aplicarBorde(false);
            addMouseListener(new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) { seleccionar(indice); }
                @Override public void mouseEntered(MouseEvent e) {
                    if (indice != activo) setForeground(GalaxTheme.ACCION_PRIMARIA);
                }
                @Override public void mouseExited(MouseEvent e) {
                    if (indice != activo) setForeground(GalaxTheme.TEXTO_SECUNDARIO);
                }
            });
        }

        void setActivo(boolean act) {
            setForeground(act ? GalaxTheme.ACCION_PRIMARIA : GalaxTheme.TEXTO_SECUNDARIO);
            aplicarBorde(act);
        }

        /** Mantiene la altura constante: activa = subrayado 2 px; inactiva = 2 px vacíos. */
        private void aplicarBorde(boolean act) {
            if (act) {
                setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 0, GalaxTheme.ACCION_PRIMARIA),
                    new EmptyBorder(2, 0, 6, 0)));
            } else {
                setBorder(new EmptyBorder(2, 0, 8, 0));
            }
        }
    }
}

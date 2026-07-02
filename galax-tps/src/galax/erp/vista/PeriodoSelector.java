package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.util.GalaxTheme;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/**
 * PeriodoSelector — "Período: [YYYY-MM ▾]" compartido por las pestañas de Finanzas
 * que trabajan por mes contable (Estado de resultados, Gastos, Flujo, Presupuesto,
 * Libros, Fiscal). Cada pestaña tiene el suyo: así cada pantalla es autónoma, como
 * el resto de paneles in-shell.
 */
class PeriodoSelector extends JPanel {

    private final JComboBox<String> combo;

    /** @param alCambiar recibe el período 'YYYY-MM' elegido (también al construirse no dispara). */
    PeriodoSelector(Consumer<String> alCambiar) {
        super(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        setOpaque(false);

        JLabel lbl = new JLabel("Período:");
        lbl.setFont(GalaxTheme.FUENTE_BODY);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);

        combo = new JComboBox<>();
        combo.setFont(GalaxTheme.FUENTE_BODY);
        combo.setPreferredSize(new Dimension(120, 28));
        for (String per : FinanzasController.periodosRecientes(18)) combo.addItem(per);
        combo.setSelectedItem(FinanzasController.periodoActual());
        combo.addActionListener(e -> {
            if (combo.getSelectedItem() != null && alCambiar != null)
                alCambiar.accept((String) combo.getSelectedItem());
        });

        add(lbl);
        add(combo);
    }

    String periodo() {
        Object sel = combo.getSelectedItem();
        return sel != null ? sel.toString() : FinanzasController.periodoActual();
    }
}

package galax.erp.vista;

import galax.erp.dominio.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.util.List;
import java.util.function.Consumer;

/**
 * ProductoAutocompletar — campo de búsqueda de producto con coincidencias EN VIVO.
 *
 * Envuelve un JTextField y muestra, mientras se escribe, un menú flotante con los
 * productos que coinciden por nombre o código (igual que Clientes/Promociones filtran
 * su tabla). Al elegir uno se fija el nombre en el campo y se notifica vía callback.
 * El popup NO es enfocable, así que el foco de escritura nunca sale del campo.
 *
 * Se filtra en memoria sobre la lista que se le pasa (una sola carga del catálogo).
 */
public class ProductoAutocompletar {

    private final JTextField campo = new JTextField();
    private final JPopupMenu popup = new JPopupMenu();
    private final List<Producto> todos;
    private final Consumer<Producto> onSelect;
    private boolean bloqueado = false;   // evita re-filtrar cuando fijamos el texto elegido

    public ProductoAutocompletar(List<Producto> todos, Consumer<Producto> onSelect) {
        this.todos = todos;
        this.onSelect = onSelect;

        GalaxTheme.estilizarCampo(campo);
        campo.putClientProperty("JTextField.placeholderText", "Buscar por nombre o código de barras…");
        popup.setFocusable(false);

        campo.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { programar(); }
            @Override public void removeUpdate(DocumentEvent e) { programar(); }
            @Override public void changedUpdate(DocumentEvent e) { programar(); }
        });
    }

    public JTextField getCampo() { return campo; }

    /** Limpia el campo sin disparar el filtro (p. ej. al reabrir el diálogo). */
    public void limpiar() {
        bloqueado = true;
        campo.setText("");
        bloqueado = false;
        popup.setVisible(false);
    }

    // Se programa en el EDT para no mutar el popup dentro del evento del documento.
    private void programar() {
        if (bloqueado) return;
        SwingUtilities.invokeLater(this::actualizar);
    }

    private void actualizar() {
        if (bloqueado) return;
        String q = campo.getText().trim().toLowerCase();
        popup.setVisible(false);
        popup.removeAll();
        if (q.isEmpty() || !campo.isShowing()) return;

        int n = 0;
        for (Producto p : todos) {
            String nom = p.getNombre().toLowerCase();
            String cod = p.getCodigoBarras() == null ? "" : p.getCodigoBarras().toLowerCase();
            if (!nom.contains(q) && !cod.contains(q)) continue;
            popup.add(itemDe(p));
            if (++n >= 8) break;
        }
        if (n == 0) return;
        popup.setPopupSize(Math.max(campo.getWidth(), 260), n * 30 + 6);
        popup.show(campo, 0, campo.getHeight());
        campo.requestFocusInWindow();   // el foco vuelve al campo para seguir escribiendo
    }

    private JMenuItem itemDe(Producto p) {
        JMenuItem it = new JMenuItem("<html>" + escape(p.getNombre())
            + " &nbsp;<span style='color:#6C757D;'>" + escape(p.getCodigoBarras())
            + " · stock " + p.getStock() + "</span></html>");
        it.setFont(GalaxTheme.FUENTE_BODY);
        it.addActionListener(e -> elegir(p));
        return it;
    }

    private void elegir(Producto p) {
        bloqueado = true;
        campo.setText(p.getNombre());
        bloqueado = false;
        popup.setVisible(false);
        onSelect.accept(p);
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}

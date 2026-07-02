package galax.erp.vista;

import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.PestanasModulo;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;

/**
 * InventarioModuloView — vista del módulo Inventario / Almacén DENTRO de la shell
 * (no abre ventanas para navegar). Mismo patrón que VentasModuloView: breadcrumb
 * ("Dashboard › Inventario / Almacén › …") + tira de pestañas y, debajo, la pantalla
 * activa en la MISMA ventana (CardLayout).
 *
 * Pestañas: Resumen · Catálogo · Lotes / FEFO · Valorización · Bajas · Reposición
 * (espejo de los mockups de inventario; cubre RF-INV-01..04 + Núcleo + el dashboard).
 * El ingreso de mercadería NO es pestaña: es un diálogo modal que se abre desde la
 * pestaña Lotes / FEFO. El botón "Generar OC" de Reposición navega al módulo Compras.
 */
public class InventarioModuloView extends JPanel {

    private static final String[] NOMBRES = {"Resumen", "Catálogo", "Lotes", "Valorización", "Bajas", "Reposición"};
    private static final String[] CLAVES  = {"resumen", "catalogo", "lotes", "valorizacion", "bajas", "reposicion"};

    private final JPanel contenido = new JPanel(new CardLayout());
    private JLabel breadcrumbResto;
    private PestanasModulo pestanas;
    /** Referencia al dashboard para refrescar su reposición al volver a la pestaña. */
    private ResumenInventarioPanel resumenPanel;

    public InventarioModuloView(String token, Usuario usuario, Runnable irADashboard, Runnable irACompras) {
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(14, 20, 16, 20));

        add(construirNorte(irADashboard), BorderLayout.NORTH);

        // Config compartida: la pestaña Reposición fija los rangos y el dashboard los usa.
        ReposicionConfig reposConfig = new ReposicionConfig();

        contenido.setOpaque(false);
        try {
            resumenPanel = new ResumenInventarioPanel(token, irACompras, reposConfig);
            contenido.add(resumenPanel, CLAVES[0]);
        } catch (Exception e) {
            System.err.println("[InventarioModuloView] resumen: " + e.getMessage());
            contenido.add(panelError(), CLAVES[0]);
        }
        contenido.add(envolver(() -> new CatalogoPanel(token)),                   CLAVES[1]);
        contenido.add(envolver(() -> new LotesFefoPanel(token)),                  CLAVES[2]);
        contenido.add(envolver(() -> new ValorizacionPanel(token)),               CLAVES[3]);
        contenido.add(envolver(() -> new BajasPanel(token)),                      CLAVES[4]);
        contenido.add(envolver(() -> new ReposicionPanel(token, irACompras, reposConfig)), CLAVES[5]);
        add(contenido, BorderLayout.CENTER);

        mostrar(0);
    }

    private JComponent construirNorte(Runnable irADashboard) {
        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.setOpaque(false);

        JPanel bc = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        bc.setOpaque(false);
        bc.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel dash = new JLabel("Dashboard");
        dash.setFont(GalaxTheme.FUENTE_CAPTION);
        dash.setForeground(GalaxTheme.ACCION_PRIMARIA);
        dash.setBorder(new EmptyBorder(0, 0, 0, 2));
        dash.setCursor(new Cursor(Cursor.HAND_CURSOR));
        dash.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (irADashboard != null) irADashboard.run(); }
        });
        breadcrumbResto = new JLabel("  ›  Inventario / Almacén  ›  Resumen");
        breadcrumbResto.setFont(GalaxTheme.FUENTE_CAPTION);
        breadcrumbResto.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        bc.add(dash);
        bc.add(breadcrumbResto);
        norte.add(bc);
        norte.add(Box.createRigidArea(new Dimension(0, 8)));

        pestanas = new PestanasModulo(NOMBRES, (i, nombre) -> mostrar(i));
        pestanas.setAlignmentX(Component.LEFT_ALIGNMENT);
        norte.add(pestanas);
        norte.add(Box.createRigidArea(new Dimension(0, 13)));
        return norte;
    }

    private void mostrar(int indice) {
        ((CardLayout) contenido.getLayout()).show(contenido, CLAVES[indice]);
        if (breadcrumbResto != null)
            breadcrumbResto.setText("  ›  Inventario / Almacén  ›  " + NOMBRES[indice]);
        // Al volver al dashboard, recalcula la reposición con la config vigente (puede
        // haber cambiado en la pestaña Reposición): así ambas vistas siempre coinciden.
        if (indice == 0 && resumenPanel != null) resumenPanel.refrescarReposicion();
    }

    /** Navegación programática (desde el dashboard general u otro módulo). */
    public void irAPestana(int indice) {
        pestanas.marcar(indice);
        mostrar(indice);
    }

    /** Construye un panel de pestaña aislando fallos: si uno revienta, no tumba el módulo. */
    private JComponent envolver(Supplier<JComponent> fabrica) {
        try {
            return fabrica.get();
        } catch (Exception e) {
            System.err.println("[InventarioModuloView] error al construir pestaña: " + e.getMessage());
            return panelError();
        }
    }

    private JComponent panelError() {
        JLabel l = new JLabel("<html><center>No se pudo cargar esta pantalla.<br>"
            + "Revise la conexión a la base de datos.</center></html>", SwingConstants.CENTER);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JPanel p = new JPanel(new GridBagLayout());
        p.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        p.add(l);
        return p;
    }
}

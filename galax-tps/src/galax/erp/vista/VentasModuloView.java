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
 * VentasModuloView — vista del módulo Ventas / CRM DENTRO de la shell (no abre
 * ventanas nuevas). Espejo de galax_dashboard_modulo_ventas.html y hermanos:
 * breadcrumb ("Dashboard › Ventas / CRM › …") + tira de pestañas y, debajo, la
 * pantalla activa en la MISMA ventana (CardLayout).
 *
 * Pestañas: Resumen · Ventas · Clientes · Promociones · Fidelización · Metas.
 * La única ventana nueva del módulo es la ficha CRM (al doble clic en un cliente).
 */
public class VentasModuloView extends JPanel {

    private static final String[] NOMBRES = {"Resumen", "Ventas", "Clientes", "Promociones", "Fidelización", "Metas"};
    private static final String[] CLAVES  = {"resumen", "ventas", "clientes", "promociones", "fidelizacion", "metas"};

    private final JPanel contenido = new JPanel(new CardLayout());
    private JLabel breadcrumbResto;
    private PestanasModulo pestanas;
    private final String token;
    private JComponent resumenActual;

    public VentasModuloView(String token, Usuario usuario, Runnable irADashboard) {
        this.token = token;
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(14, 20, 16, 20));

        add(construirNorte(irADashboard), BorderLayout.NORTH);

        contenido.setOpaque(false);
        reconstruirResumen();
        contenido.add(envolver(() -> new VentasListaPanel(token)),     CLAVES[1]);
        contenido.add(envolver(() -> new ClientesTabPanel(token)),     CLAVES[2]);
        contenido.add(envolver(() -> new PromocionesPanel(token)),     CLAVES[3]);
        contenido.add(envolver(() -> new FidelizacionPanel(token)),    CLAVES[4]);
        contenido.add(envolver(() -> new MetasPanel(token)),           CLAVES[5]);
        add(contenido, BorderLayout.CENTER);

        mostrar(0);
    }

    /** Reconstruye el Resumen con datos frescos (en tiempo real, sin relogin). */
    private void reconstruirResumen() {
        if (resumenActual != null) contenido.remove(resumenActual);
        resumenActual = envolver(() -> new ResumenVentasPanel(token));
        contenido.add(resumenActual, CLAVES[0]);
        contenido.revalidate();
    }

    private JComponent construirNorte(Runnable irADashboard) {
        JPanel norte = new JPanel();
        norte.setLayout(new BoxLayout(norte, BoxLayout.Y_AXIS));
        norte.setOpaque(false);

        // Breadcrumb: "Dashboard › Ventas / CRM › <pestaña>"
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
        breadcrumbResto = new JLabel("  ›  Ventas / CRM  ›  Resumen");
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
        if (indice == 0) reconstruirResumen();   // KPIs frescos cada vez que se entra al dashboard
        ((CardLayout) contenido.getLayout()).show(contenido, CLAVES[indice]);
        if (breadcrumbResto != null)
            breadcrumbResto.setText("  ›  Ventas / CRM  ›  " + NOMBRES[indice]);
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
            System.err.println("[VentasModuloView] error al construir pestaña: " + e.getMessage());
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
}

package galax.erp.vista;

import galax.erp.dominio.Usuario;
import galax.erp.vista.componentes.PestanasModulo;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * RrhhModuloView — vista del módulo Recursos Humanos DENTRO de la shell (no abre
 * ventanas para navegar). Mismo patrón que Ventas/Inventario/Compras/Finanzas:
 * breadcrumb ("Dashboard › Recursos Humanos › …") + tira de pestañas y, debajo,
 * la pantalla activa en la MISMA ventana (CardLayout).
 *
 * Pestañas: Resumen · Empleados · Asistencia · Planilla · Evaluación
 * (+ Usuarios, solo Administrador). Reemplaza al antiguo JFrame RrhhView y a
 * UsuariosView; conserva sus diálogos de edición y su lógica de negocio intacta.
 */
public class RrhhModuloView extends JPanel {

    private static final int IDX_EVALUACION = 4;

    private final List<String> nombres = new ArrayList<>();
    private final List<String> claves  = new ArrayList<>();
    private final JPanel contenido = new JPanel(new CardLayout());
    private JLabel breadcrumbResto;
    private PestanasModulo pestanas;
    private String token;
    private JComponent resumenActual;

    private EmpleadosPanel empleadosPanel;
    private AsistenciaPanel asistenciaPanel;
    private PlanillaPanel planillaPanel;
    private EvaluacionPanel evaluacionPanel;
    private UsuariosPanel usuariosPanel;

    public RrhhModuloView(String token, Usuario usuario, Runnable irADashboard) {
        this.token = token;
        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(14, 20, 16, 20));

        nombres.add("Resumen");    claves.add("resumen");
        nombres.add("Empleados");  claves.add("empleados");
        nombres.add("Asistencia"); claves.add("asistencia");
        nombres.add("Planilla");   claves.add("planilla");
        nombres.add("Evaluación"); claves.add("evaluacion");
        boolean esAdmin = usuario.tieneCapacidadAdmin();
        if (esAdmin) { nombres.add("Usuarios"); claves.add("usuarios"); }

        add(construirNorte(irADashboard), BorderLayout.NORTH);

        contenido.setOpaque(false);
        reconstruirResumen();
        contenido.add(envolver(() -> empleadosPanel = new EmpleadosPanel(token)),  claves.get(1));
        contenido.add(envolver(() -> asistenciaPanel = new AsistenciaPanel(token)), claves.get(2));
        contenido.add(envolver(() -> planillaPanel = new PlanillaPanel(token)),    claves.get(3));
        contenido.add(envolver(() -> evaluacionPanel = new EvaluacionPanel(token)), claves.get(4));
        if (esAdmin) contenido.add(envolver(() -> usuariosPanel = new UsuariosPanel(token)), claves.get(5));
        add(contenido, BorderLayout.CENTER);

        mostrar(0);
    }

    /** Reconstruye el Resumen con datos frescos (en tiempo real, sin relogin). */
    private void reconstruirResumen() {
        if (resumenActual != null) contenido.remove(resumenActual);
        resumenActual = envolver(() -> new ResumenRrhhPanel(token, () -> irAPestana(IDX_EVALUACION)));
        contenido.add(resumenActual, claves.get(0));
        contenido.revalidate();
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
        breadcrumbResto = new JLabel("  ›  Recursos Humanos  ›  Resumen");
        breadcrumbResto.setFont(GalaxTheme.FUENTE_CAPTION);
        breadcrumbResto.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        bc.add(dash);
        bc.add(breadcrumbResto);
        norte.add(bc);
        norte.add(Box.createRigidArea(new Dimension(0, 8)));

        pestanas = new PestanasModulo(nombres.toArray(new String[0]), (i, nombre) -> mostrar(i));
        pestanas.setAlignmentX(Component.LEFT_ALIGNMENT);
        norte.add(pestanas);
        norte.add(Box.createRigidArea(new Dimension(0, 13)));
        return norte;
    }

    private void mostrar(int indice) {
        if (indice == 0) reconstruirResumen();   // KPIs frescos cada vez que se entra al dashboard
        ((CardLayout) contenido.getLayout()).show(contenido, claves.get(indice));
        if (breadcrumbResto != null)
            breadcrumbResto.setText("  ›  Recursos Humanos  ›  " + nombres.get(indice));
        // Recarga la pestaña al volver a ella: asistencia y evaluaciones cambian seguido.
        if (indice == 1 && empleadosPanel != null)  empleadosPanel.refrescar();
        if (indice == 2 && asistenciaPanel != null) asistenciaPanel.refrescar();
        if (indice == 3 && planillaPanel != null)   planillaPanel.refrescar();
        if (indice == 4 && evaluacionPanel != null) evaluacionPanel.refrescar();
        if (indice == 5 && usuariosPanel != null)   usuariosPanel.refrescar();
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
            System.err.println("[RrhhModuloView] error al construir pestaña: " + e.getMessage());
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

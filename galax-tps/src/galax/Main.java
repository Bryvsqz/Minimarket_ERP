package galax;

import com.formdev.flatlaf.FlatLightLaf;
import galax.erp.persistencia.ConnectionManager;
import galax.erp.vista.LoginView;
import galax.model.dao.ProductoDAO;
import galax.util.FileManager;
import galax.util.GalaxTheme;

import javax.swing.*;
import java.sql.Connection;

/**
 * Main - Punto de entrada del sistema Galax (TPS que crece hacia el ERP, Camino A).
 *
 * Responsabilidades:
 *   1. Aplicar el Look & Feel de la marca (GalaxTheme + FlatLaf).
 *   2. Verificar la conexión a la base de datos del ERP (la autenticación y la
 *      mayoría de módulos ya viven en PostgreSQL). Si la BD no responde, se avisa
 *      con un mensaje claro en vez de fallar de forma opaca al primer login.
 *   3. Preparar los datos de archivo que aún usa el flujo del cajero (POSView del
 *      TPS) hasta que M1 reconecte el módulo de Ventas.
 *   4. Lanzar la pantalla de login del ERP en el Event Dispatch Thread de Swing.
 *
 * Para ejecutar (requiere la BD levantada con `docker compose up -d`):
 *   javac -encoding UTF-8 -cp "galax-tps/lib/*" -d galax-tps/out \
 *         -sourcepath galax-tps/src galax-tps/src/galax/Main.java
 *   java -cp "galax-tps/out;galax-tps/lib/*" galax.Main
 */
public class Main {

    public static void main(String[] args) {
        // 1) Look & Feel: defaults de la marca ANTES de crear ventanas.
        try {
            GalaxTheme.aplicarDefaults();
            FlatLightLaf.setup();
        } catch (Exception e) {
            System.err.println("[Main] No se pudo aplicar FlatLaf: " + e.getMessage()
                + " — usando L&F del sistema.");
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { /* L&F por defecto */ }
        }

        // 2) Datos de archivo que aún consume el flujo del cajero (TPS) hasta M1.
        //    El login YA NO usa usuarios.txt: la fuente de verdad de auth es la BD.
        FileManager.asegurarCarpetaDatos();
        ProductoDAO.inicializar();
        FileManager.asegurarEncabezadoEnArchivos();

        // 3) Verificar conectividad con la BD del ERP (mensaje claro si Docker no está).
        if (!baseDatosDisponible()) {
            JOptionPane.showMessageDialog(null,
                "No se pudo conectar a la base de datos del ERP en\n"
                + ConnectionManager.url() + "\n\n"
                + "Verifique que el contenedor esté levantado:\n"
                + "    docker compose up -d\n\n"
                + "y que el driver postgresql-*.jar esté en galax-tps/lib/.",
                "Galax ERP - Base de datos no disponible",
                JOptionPane.ERROR_MESSAGE);
            return;
        }

        // 4) Lanzar el login del ERP en el EDT (regla de oro de Swing).
        SwingUtilities.invokeLater(() -> new LoginView().setVisible(true));
    }

    /** Prueba abrir y cerrar una conexión; true si la BD del ERP responde. */
    private static boolean baseDatosDisponible() {
        try (Connection conn = ConnectionManager.obtener()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            System.err.println("[Main] BD del ERP no disponible: " + e.getMessage());
            return false;
        }
    }
}

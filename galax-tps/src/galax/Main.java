package galax;

import com.formdev.flatlaf.FlatLightLaf;
import galax.model.dao.ProductoDAO;
import galax.model.dao.UsuarioDAO;
import galax.util.FileManager;
import galax.util.GalaxTheme;
import galax.view.cajero.LoginView;

import javax.swing.*;

/**
 * Main - Punto de entrada del sistema TPS Galax.
 *
 * Responsabilidades:
 *   1. Garantizar que existe la carpeta /data
 *   2. Inicializar los DAOs (crear archivos semilla si no existen)
 *   3. Aplicar el Look & Feel del sistema operativo (verse nativo en Windows)
 *   4. Lanzar la pantalla de login en el Event Dispatch Thread de Swing
 *
 * Para ejecutar:
 *   javac -d out -sourcepath src src/galax/Main.java
 *   java  -cp out galax.Main
 */
public class Main {

    public static void main(String[] args) {
        // 1) Carpeta de datos lista
        FileManager.asegurarCarpetaDatos();

        // 2) Inicialización de DAOs (semillas si los archivos están vacíos)
        UsuarioDAO.inicializar();
        ProductoDAO.inicializar();

        // 3) Agregar encabezados descriptivos a archivos de datos existentes
        //    que aún no los tengan (operación idempotente y no destructiva)
        FileManager.asegurarEncabezadoEnArchivos();

        // 4) Look & Feel: FlatLaf con personalizaciones de la marca Galax.
        //    Activamos defaults globales (esquinas redondeadas sutiles, foco de
        //    marca, header de tablas plano) ANTES de crear ventanas para que
        //    todas las pantallas hereden el estilo. Si FlatLaf falla por algún
        //    motivo (jar ausente, ClassLoader raro), caemos al L&F del sistema.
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

        // 5) Lanzar la pantalla de login en el EDT (regla de oro de Swing)
        SwingUtilities.invokeLater(() -> {
            LoginView login = new LoginView();
            login.setVisible(true);
        });
    }
}

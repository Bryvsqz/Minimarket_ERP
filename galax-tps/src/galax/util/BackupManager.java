package galax.util;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * BackupManager - Copia de seguridad automática de los archivos de datos.
 *
 * El backup se realiza copiando toda la carpeta /data en una subcarpeta
 * /data/backups/YYYY-MM-DD_HH-mm/ con el timestamp del cierre de caja.
 *
 * Se llama desde CajaController justo después de un cierre exitoso.
 * Si el backup falla, se registra en consola pero no se revierte el cierre:
 * el backup es complementario, no bloqueante.
 *
 * Los backups antiguos se retienen sin borrar automáticamente; el
 * administrador puede limpiarlos manualmente si el disco se llena.
 * Para un minimarket con ~100 ventas diarias, cada backup pesa < 1 MB.
 */
public class BackupManager {

    /** Subcarpeta dentro de /data donde se guardan los backups. */
    private static final String CARPETA_BACKUPS = "data" + File.separator + "backups";

    private static final DateTimeFormatter FMT_CARPETA =
        DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm");

    /**
     * Realiza una copia de seguridad de todos los archivos .txt de /data
     * en una subcarpeta con timestamp.
     *
     * @return ruta de la carpeta de backup creada, o null si falló
     */
    public static String realizarBackup() {
        try {
            String timestamp = LocalDateTime.now().format(FMT_CARPETA);
            File destino = new File(CARPETA_BACKUPS + File.separator + timestamp);
            destino.mkdirs();

            File fuente = new File(FileManager.CARPETA_DATA);
            File[] archivos = fuente.listFiles(
                (dir, nombre) -> nombre.endsWith(".txt") && !nombre.endsWith(".tmp")
            );
            if (archivos == null || archivos.length == 0) {
                System.err.println("[BackupManager] No se encontraron archivos para respaldar.");
                return null;
            }

            for (File archivo : archivos) {
                copiarArchivo(archivo, new File(destino, archivo.getName()));
            }

            System.out.println("[BackupManager] Backup creado en: " + destino.getAbsolutePath());
            return destino.getAbsolutePath();

        } catch (Exception e) {
            System.err.println("[BackupManager] Error al crear backup: " + e.getMessage());
            return null;
        }
    }

    /**
     * Devuelve cuántos backups existen actualmente.
     * Útil para mostrar en la UI del admin.
     */
    public static int contarBackups() {
        File carpeta = new File(CARPETA_BACKUPS);
        if (!carpeta.exists()) return 0;
        File[] dirs = carpeta.listFiles(File::isDirectory);
        return dirs == null ? 0 : dirs.length;
    }

    /**
     * Retorna el timestamp del backup más reciente, o null si no hay ninguno.
     */
    public static String ultimoBackup() {
        File carpeta = new File(CARPETA_BACKUPS);
        if (!carpeta.exists()) return null;
        File[] dirs = carpeta.listFiles(File::isDirectory);
        if (dirs == null || dirs.length == 0) return null;
        // El más reciente tiene el nombre con mayor valor lexicográfico
        // (yyyy-MM-dd_HH-mm ordena correctamente de forma lexicográfica)
        String ultimo = null;
        for (File d : dirs) {
            if (ultimo == null || d.getName().compareTo(ultimo) > 0) {
                ultimo = d.getName();
            }
        }
        return ultimo;
    }

    // ====================================================================
    //   Privado
    // ====================================================================

    private static void copiarArchivo(File origen, File destino) throws IOException {
        try (InputStream in  = new FileInputStream(origen);
             OutputStream out = new FileOutputStream(destino)) {
            byte[] buffer = new byte[8192];
            int leidos;
            while ((leidos = in.read(buffer)) != -1) {
                out.write(buffer, 0, leidos);
            }
        }
    }
}

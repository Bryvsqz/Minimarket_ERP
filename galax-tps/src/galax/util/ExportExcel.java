package galax.util;

import javax.swing.table.DefaultTableModel;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;

/**
 * ExportExcel - Exportador de reportes a CSV compatible con Excel.
 *
 * Por qué CSV y no XLSX nativo: el proyecto prohíbe librerías externas
 * (Apache POI sería la opción típica pero no se permite). Excel abre
 * CSV con BOM UTF-8 directamente como hoja de cálculo: cada coma o
 * punto y coma se convierte en columna y las filas en filas reales.
 *
 * Detalles técnicos:
 *   - BOM (3 bytes EF BB BF) al inicio para que Excel detecte UTF-8 y
 *     muestre tildes y la "S/" del Perú correctamente.
 *   - Separador ';' (punto y coma) porque en locales hispanos Excel
 *     usa este por defecto y los importes con coma decimal no se rompen.
 *   - Comillas dobles si el valor contiene ;, comillas o saltos de línea.
 *   - Dos hojas conceptuales: primero el historial, luego el ranking,
 *     separadas por una fila en blanco con etiqueta.
 */
public class ExportExcel {

    /**
     * Genera el CSV y devuelve el {@link File} realmente escrito (con la
     * extensión .csv garantizada), para que el llamador pueda abrirlo.
     */
    public static File exportar(File destino,
                                 DefaultTableModel modeloHistorial,
                                 DefaultTableModel modeloRanking,
                                 String fechaDesde, String fechaHasta) throws Exception {
        // Garantizar extensión .csv
        if (!destino.getName().toLowerCase().endsWith(".csv")) {
            destino = new File(destino.getAbsolutePath() + ".csv");
        }
        try (FileOutputStream fos = new FileOutputStream(destino);
             OutputStreamWriter osw = new OutputStreamWriter(fos, StandardCharsets.UTF_8);
             PrintWriter pw = new PrintWriter(osw)) {

            // BOM UTF-8 para que Excel detecte la codificación
            fos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            // Encabezado del reporte
            pw.println("GALAX - REPORTE DE VENTAS");
            pw.println("Rango: " + fechaDesde + " al " + fechaHasta);
            pw.println("Generado: " + java.time.LocalDateTime.now());
            pw.println();

            // Sección 1: historial de ventas
            pw.println("== HISTORIAL DE VENTAS ==");
            escribirTabla(pw, modeloHistorial);
            pw.println();

            // Sección 2: productos más vendidos
            pw.println("== PRODUCTOS MAS VENDIDOS ==");
            escribirTabla(pw, modeloRanking);
        }
        return destino;
    }

    /**
     * Escribe el contenido de un DefaultTableModel en formato CSV.
     */
    private static void escribirTabla(PrintWriter pw, DefaultTableModel modelo) {
        int cols = modelo.getColumnCount();
        // Cabecera
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < cols; c++) {
            if (c > 0) sb.append(';');
            sb.append(escapar(modelo.getColumnName(c)));
        }
        pw.println(sb);
        // Filas
        for (int r = 0; r < modelo.getRowCount(); r++) {
            sb = new StringBuilder();
            for (int c = 0; c < cols; c++) {
                if (c > 0) sb.append(';');
                Object v = modelo.getValueAt(r, c);
                sb.append(escapar(v == null ? "" : v.toString()));
            }
            pw.println(sb);
        }
    }

    /**
     * Escapa un valor según las reglas de CSV: comillas dobles si el
     * texto contiene el separador, comillas dobles o saltos de línea.
     */
    private static String escapar(String s) {
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }
}

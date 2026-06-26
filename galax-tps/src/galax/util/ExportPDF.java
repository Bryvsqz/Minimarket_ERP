package galax.util;

import javax.swing.table.DefaultTableModel;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * ExportPDF - Generador de PDF nativo sin librerías externas.
 *
 * Implementa la mínima sintaxis PDF 1.4 necesaria para producir un
 * documento legible: un catálogo de páginas, un recurso de fuente
 * estándar Helvetica (que existe en todo lector PDF sin necesidad
 * de embeber TTFs), y operadores de texto BT/ET con Tf/Td/Tj para
 * dibujar líneas.
 *
 * Por qué no usamos una librería:
 *   - La regla del profesor prohíbe dependencias externas.
 *   - El PDF resultante es válido y se abre en cualquier lector:
 *     Adobe Reader, navegadores, vista previa de Windows/macOS.
 *
 * Limitaciones conscientes (suficientes para un reporte de tablas):
 *   - Solo fuente Helvetica integrada (sin tildes Unicode complejas).
 *     Para Galax basta porque sustituimos tildes problemáticas.
 *   - Sin tablas dibujadas: simulamos columnas alineando con espacios
 *     monoespaciados (Courier) en las filas de datos.
 *   - Paginación automática cada 50 líneas de contenido.
 */
public class ExportPDF {

    private static final int MARGEN_IZQ = 50;
    private static final int LINEA_ALTURA = 14;
    private static final int PAGINA_ALTO = 792;   // Letter en puntos
    private static final int PAGINA_ANCHO = 612;
    private static final int LINEAS_POR_PAGINA = 48;

    /**
     * Genera el PDF y devuelve el {@link File} realmente escrito (con la
     * extensión .pdf garantizada), para que el llamador pueda abrirlo.
     */
    public static File exportar(File destino,
                                 DefaultTableModel modeloHistorial,
                                 DefaultTableModel modeloRanking,
                                 String fechaDesde, String fechaHasta) throws Exception {
        if (!destino.getName().toLowerCase().endsWith(".pdf")) {
            destino = new File(destino.getAbsolutePath() + ".pdf");
        }

        // 1) Construir el contenido del documento como lista de líneas de texto.
        //    Cada elemento de "lineas" es lo que se imprimirá en una fila del PDF.
        List<String> lineas = new ArrayList<>();
        lineas.add("GALAX - REPORTE DE VENTAS");
        lineas.add("Rango: " + fechaDesde + " al " + fechaHasta);
        lineas.add("Generado: " + java.time.LocalDateTime.now());
        lineas.add("");
        lineas.add("--- HISTORIAL DE VENTAS ---");
        agregarTabla(lineas, modeloHistorial);
        lineas.add("");
        lineas.add("--- PRODUCTOS MAS VENDIDOS ---");
        agregarTabla(lineas, modeloRanking);

        // 2) Dividir en páginas
        List<List<String>> paginas = new ArrayList<>();
        for (int i = 0; i < lineas.size(); i += LINEAS_POR_PAGINA) {
            paginas.add(lineas.subList(i, Math.min(i + LINEAS_POR_PAGINA, lineas.size())));
        }
        if (paginas.isEmpty()) paginas.add(new ArrayList<>());

        // 3) Construir el PDF
        try (FileOutputStream fos = new FileOutputStream(destino)) {
            byte[] pdf = construirPDF(paginas);
            fos.write(pdf);
        }
        return destino;
    }

    /**
     * Convierte el contenido de un DefaultTableModel en una lista de líneas
     * de texto. Cada celda ocupa un ancho fijo para que se vea como tabla
     * en una fuente monoespaciada.
     */
    private static void agregarTabla(List<String> lineas, DefaultTableModel modelo) {
        int cols = modelo.getColumnCount();
        // Calcular ancho por columna en chars; mínimo 8, máximo 22.
        int[] anchos = new int[cols];
        for (int c = 0; c < cols; c++) {
            anchos[c] = Math.max(8, Math.min(22, modelo.getColumnName(c).length() + 2));
            for (int r = 0; r < modelo.getRowCount(); r++) {
                Object v = modelo.getValueAt(r, c);
                if (v != null) {
                    anchos[c] = Math.max(anchos[c], Math.min(22, v.toString().length() + 2));
                }
            }
        }
        // Cabecera
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < cols; c++) sb.append(padded(modelo.getColumnName(c), anchos[c]));
        lineas.add(sanitizar(sb.toString()));
        // Separador
        StringBuilder sep = new StringBuilder();
        for (int c = 0; c < cols; c++) for (int i = 0; i < anchos[c]; i++) sep.append('-');
        lineas.add(sep.toString());
        // Filas
        for (int r = 0; r < modelo.getRowCount(); r++) {
            sb = new StringBuilder();
            for (int c = 0; c < cols; c++) {
                Object v = modelo.getValueAt(r, c);
                sb.append(padded(v == null ? "" : v.toString(), anchos[c]));
            }
            lineas.add(sanitizar(sb.toString()));
        }
    }

    /** Trunca o rellena con espacios un string a un ancho fijo. */
    private static String padded(String s, int ancho) {
        if (s.length() >= ancho - 1) return s.substring(0, ancho - 1) + " ";
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < ancho) sb.append(' ');
        return sb.toString();
    }

    /**
     * Sanitiza la cadena para fuente Helvetica básica del PDF: reemplaza
     * tildes y caracteres especiales que no están en WinAnsiEncoding por
     * equivalentes ASCII. El usuario final ve "S/" y todo legible.
     */
    private static String sanitizar(String s) {
        return s
            .replace('á','a').replace('é','e').replace('í','i').replace('ó','o').replace('ú','u')
            .replace('Á','A').replace('É','E').replace('Í','I').replace('Ó','O').replace('Ú','U')
            .replace('ñ','n').replace('Ñ','N')
            .replace('ü','u').replace('Ü','U')
            // escapar paréntesis y backslash (sintaxis PDF)
            .replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    /**
     * Construye los bytes del archivo PDF según la especificación 1.4.
     * Estructura:
     *   - Objeto 1: Catalog (root)
     *   - Objeto 2: Pages (kids)
     *   - Objeto 3: Font (Helvetica)
     *   - Objetos 4..N: una página por cada bloque de líneas
     *   - Objetos N+1..M: stream de contenido por cada página
     *   - xref + trailer
     */
    private static byte[] construirPDF(List<List<String>> paginas) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>(); // offset de cada objeto

        // Header
        escribir(bos, "%PDF-1.4\n%\u00E2\u00E3\u00CF\u00D3\n");

        int totalPaginas = paginas.size();
        int objCatalog = 1;
        int objPages = 2;
        int objFont = 3;
        int objPagina0 = 4;
        int objContenido0 = objPagina0 + totalPaginas;

        // -- Objeto 1: Catalog --
        offsets.add(bos.size());
        escribir(bos, objCatalog + " 0 obj\n<< /Type /Catalog /Pages "
            + objPages + " 0 R >>\nendobj\n");

        // -- Objeto 2: Pages --
        offsets.add(bos.size());
        StringBuilder kids = new StringBuilder("[");
        for (int i = 0; i < totalPaginas; i++) {
            kids.append(objPagina0 + i).append(" 0 R ");
        }
        kids.append("]");
        escribir(bos, objPages + " 0 obj\n<< /Type /Pages /Count "
            + totalPaginas + " /Kids " + kids + " >>\nendobj\n");

        // -- Objeto 3: Font Helvetica --
        offsets.add(bos.size());
        escribir(bos, objFont + " 0 obj\n<< /Type /Font /Subtype /Type1 "
            + "/BaseFont /Courier /Encoding /WinAnsiEncoding >>\nendobj\n");

        // -- Páginas (objs 4..4+N-1) --
        for (int i = 0; i < totalPaginas; i++) {
            offsets.add(bos.size());
            int objContenido = objContenido0 + i;
            escribir(bos, (objPagina0 + i) + " 0 obj\n"
                + "<< /Type /Page /Parent " + objPages + " 0 R "
                + "/MediaBox [0 0 " + PAGINA_ANCHO + " " + PAGINA_ALTO + "] "
                + "/Contents " + objContenido + " 0 R "
                + "/Resources << /Font << /F1 " + objFont + " 0 R >> >> "
                + ">>\nendobj\n");
        }

        // -- Streams de contenido --
        for (int i = 0; i < totalPaginas; i++) {
            offsets.add(bos.size());
            int objContenido = objContenido0 + i;

            StringBuilder stream = new StringBuilder();
            stream.append("BT /F1 9 Tf ");
            // Posición inicial del cursor (parte superior izquierda)
            stream.append(MARGEN_IZQ).append(" ").append(PAGINA_ALTO - 50).append(" Td\n");
            boolean primera = true;
            for (String linea : paginas.get(i)) {
                if (!primera) {
                    stream.append("0 -").append(LINEA_ALTURA).append(" Td\n");
                }
                primera = false;
                stream.append("(").append(linea).append(") Tj\n");
            }
            stream.append("ET");

            byte[] contBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);
            escribir(bos, objContenido + " 0 obj\n<< /Length " + contBytes.length + " >>\nstream\n");
            bos.write(contBytes);
            escribir(bos, "\nendstream\nendobj\n");
        }

        // -- xref --
        int xrefOffset = bos.size();
        int totalObjetos = 3 + totalPaginas * 2;
        escribir(bos, "xref\n0 " + (totalObjetos + 1) + "\n");
        escribir(bos, "0000000000 65535 f \n");
        for (int off : offsets) {
            escribir(bos, String.format("%010d 00000 n \n", off));
        }

        // -- trailer --
        escribir(bos, "trailer\n<< /Size " + (totalObjetos + 1)
            + " /Root " + objCatalog + " 0 R >>\nstartxref\n"
            + xrefOffset + "\n%%EOF\n");

        return bos.toByteArray();
    }

    private static void escribir(ByteArrayOutputStream bos, String s) throws Exception {
        bos.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }
}

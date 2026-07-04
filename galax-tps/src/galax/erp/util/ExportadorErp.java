package galax.erp.util;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ExportadorErp — documentación que genera el ERP (reemplaza a la del TPS,
 * que quedó desfasada al no conocer BigDecimal/BD). Un {@link Doc} describe
 * un documento genérico (título, metadatos, secciones de pares clave-valor y
 * tablas) que se puede volcar a CSV o a PDF nativo, sin librerías externas:
 *
 *   - CSV: BOM UTF-8 + separador ';' (convención regional, abre bien en Excel
 *     en español con tildes correctas).
 *   - PDF: PDF 1.4 mínimo (Catalog/Pages/Font Courier + streams BT/Td/Tj/ET),
 *     con paginación automática — misma técnica que el antiguo
 *     galax.util.ExportPDF del TPS, aquí generalizada para cualquier Doc.
 *
 * Lo usan los botones "Exportar" de Finanzas, el "Cierre mensual" y los
 * documentos operativos (orden de compra, planilla).
 */
public final class ExportadorErp {

    private static final DateTimeFormatter FMT_GEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final int MARGEN_IZQ = 50;
    private static final int LINEA_ALTURA = 14;
    private static final int PAGINA_ALTO = 792;   // Letter en puntos
    private static final int PAGINA_ANCHO = 612;
    private static final int LINEAS_POR_PAGINA = 48;

    private ExportadorErp() { /* utilidad estática */ }

    // ── Modelo del documento ─────────────────────────────────────────────────

    /** Bloque de una sección: par clave-valor, tabla, o encabezado de sección. */
    private static abstract class Bloque { }
    private static final class BloqueTitulo extends Bloque { final String texto; BloqueTitulo(String t) { texto = t; } }
    private static final class BloquePar extends Bloque {
        final String clave, valor;
        BloquePar(String k, String v) { clave = k; valor = v; }
    }
    private static final class BloqueTabla extends Bloque {
        final String[] cabeceras; final List<String[]> filas;
        BloqueTabla(String[] c, List<String[]> f) { cabeceras = c; filas = f; }
    }

    /** Builder de un documento genérico (fluido). */
    public static final class Doc {
        final String titulo;
        final Map<String, String> metadatos = new LinkedHashMap<>();
        final List<Bloque> bloques = new ArrayList<>();

        public Doc(String titulo) { this.titulo = titulo; }

        public Doc meta(String clave, String valor) { metadatos.put(clave, valor); return this; }
        public Doc seccion(String titulo) { bloques.add(new BloqueTitulo(titulo)); return this; }
        public Doc par(String clave, String valor) { bloques.add(new BloquePar(clave, valor)); return this; }
        public Doc tabla(String[] cabeceras, List<String[]> filas) {
            bloques.add(new BloqueTabla(cabeceras, filas));
            return this;
        }
    }

    // ── CSV ──────────────────────────────────────────────────────────────────

    /** BOM UTF-8 + separador ';' + comillas si la celda las necesita. */
    public static File exportarCsv(Doc doc, File destino) throws Exception {
        if (!destino.getName().toLowerCase().endsWith(".csv"))
            destino = new File(destino.getAbsolutePath() + ".csv");

        try (Writer w = new OutputStreamWriter(new FileOutputStream(destino), StandardCharsets.UTF_8)) {
            w.write('﻿'); // BOM: Excel reconoce UTF-8 con tildes
            w.write(csv(doc.titulo) + "\n");
            for (Map.Entry<String, String> m : doc.metadatos.entrySet())
                w.write(csv(m.getKey()) + ";" + csv(m.getValue()) + "\n");
            w.write("\n");
            for (Bloque b : doc.bloques) {
                if (b instanceof BloqueTitulo) {
                    w.write("\n" + csv(((BloqueTitulo) b).texto) + "\n");
                } else if (b instanceof BloquePar) {
                    BloquePar p = (BloquePar) b;
                    w.write(csv(p.clave) + ";" + csv(p.valor) + "\n");
                } else if (b instanceof BloqueTabla) {
                    BloqueTabla t = (BloqueTabla) b;
                    w.write(String.join(";", mapear(t.cabeceras, ExportadorErp::csv)) + "\n");
                    for (String[] fila : t.filas)
                        w.write(String.join(";", mapear(fila, ExportadorErp::csv)) + "\n");
                }
            }
        }
        return destino;
    }

    private static String csv(String s) {
        if (s == null) return "";
        boolean necesitaComillas = s.contains(";") || s.contains("\"") || s.contains("\n");
        String v = s.replace("\"", "\"\"");
        return necesitaComillas ? "\"" + v + "\"" : v;
    }

    private static String[] mapear(String[] in, java.util.function.UnaryOperator<String> f) {
        String[] out = new String[in.length];
        for (int i = 0; i < in.length; i++) out[i] = f.apply(in[i]);
        return out;
    }

    // ── PDF nativo (sin librerías) ───────────────────────────────────────────

    public static File exportarPdf(Doc doc, File destino) throws Exception {
        if (!destino.getName().toLowerCase().endsWith(".pdf"))
            destino = new File(destino.getAbsolutePath() + ".pdf");

        List<String> lineas = renderizarLineas(doc);
        List<List<String>> paginas = new ArrayList<>();
        for (int i = 0; i < lineas.size(); i += LINEAS_POR_PAGINA)
            paginas.add(lineas.subList(i, Math.min(i + LINEAS_POR_PAGINA, lineas.size())));
        if (paginas.isEmpty()) paginas.add(new ArrayList<>());

        try (FileOutputStream fos = new FileOutputStream(destino)) {
            fos.write(construirPdf(paginas));
        }
        return destino;
    }

    /** Aplana el Doc en líneas de texto monoespaciado (Courier), tablas alineadas con padding. */
    private static List<String> renderizarLineas(Doc doc) {
        List<String> lineas = new ArrayList<>();
        lineas.add(sanitizar("GALAX ERP — " + doc.titulo.toUpperCase()));
        lineas.add(sanitizar("Minimarket · Trujillo, Perú"));
        if (!doc.metadatos.containsKey("Generado"))
            doc.meta("Generado", LocalDateTime.now().format(FMT_GEN));
        for (Map.Entry<String, String> m : doc.metadatos.entrySet())
            lineas.add(sanitizar(m.getKey() + ": " + m.getValue()));
        lineas.add("");
        for (Bloque b : doc.bloques) {
            if (b instanceof BloqueTitulo) {
                lineas.add("");
                lineas.add(sanitizar("--- " + ((BloqueTitulo) b).texto.toUpperCase() + " ---"));
            } else if (b instanceof BloquePar) {
                BloquePar p = (BloquePar) b;
                lineas.add(sanitizar(padded(p.clave, 34) + p.valor));
            } else if (b instanceof BloqueTabla) {
                agregarTabla(lineas, (BloqueTabla) b);
            }
        }
        return lineas;
    }

    private static void agregarTabla(List<String> lineas, BloqueTabla t) {
        int cols = t.cabeceras.length;
        int[] anchos = new int[cols];
        for (int c = 0; c < cols; c++) {
            anchos[c] = Math.max(8, Math.min(24, t.cabeceras[c].length() + 2));
            for (String[] fila : t.filas)
                if (c < fila.length && fila[c] != null)
                    anchos[c] = Math.max(anchos[c], Math.min(24, fila[c].length() + 2));
        }
        StringBuilder sb = new StringBuilder();
        for (int c = 0; c < cols; c++) sb.append(padded(t.cabeceras[c], anchos[c]));
        lineas.add(sanitizar(sb.toString()));
        StringBuilder sep = new StringBuilder();
        for (int c = 0; c < cols; c++) for (int i = 0; i < anchos[c]; i++) sep.append('-');
        lineas.add(sep.toString());
        for (String[] fila : t.filas) {
            sb = new StringBuilder();
            for (int c = 0; c < cols; c++) sb.append(padded(c < fila.length ? fila[c] : "", anchos[c]));
            lineas.add(sanitizar(sb.toString()));
        }
    }

    private static String padded(String s, int ancho) {
        if (s == null) s = "";
        if (s.length() >= ancho - 1) return s.substring(0, ancho - 1) + " ";
        StringBuilder sb = new StringBuilder(s);
        while (sb.length() < ancho) sb.append(' ');
        return sb.toString();
    }

    /** Sustituye tildes/ñ (fuera de WinAnsi básico) y escapa la sintaxis PDF. */
    private static String sanitizar(String s) {
        return s
            .replace('á', 'a').replace('é', 'e').replace('í', 'i').replace('ó', 'o').replace('ú', 'u')
            .replace('Á', 'A').replace('É', 'E').replace('Í', 'I').replace('Ó', 'O').replace('Ú', 'U')
            .replace('ñ', 'n').replace('Ñ', 'N')
            .replace('ü', 'u').replace('Ü', 'U')
            .replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)");
    }

    /** PDF 1.4 mínimo: Catalog + Pages + Font Courier + una página/stream por bloque. */
    private static byte[] construirPdf(List<List<String>> paginas) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        List<Integer> offsets = new ArrayList<>();

        escribir(bos, "%PDF-1.4\n%âãÏÓ\n");

        int totalPaginas = paginas.size();
        int objCatalog = 1, objPages = 2, objFont = 3;
        int objPagina0 = 4;
        int objContenido0 = objPagina0 + totalPaginas;

        offsets.add(bos.size());
        escribir(bos, objCatalog + " 0 obj\n<< /Type /Catalog /Pages " + objPages + " 0 R >>\nendobj\n");

        offsets.add(bos.size());
        StringBuilder kids = new StringBuilder("[");
        for (int i = 0; i < totalPaginas; i++) kids.append(objPagina0 + i).append(" 0 R ");
        kids.append("]");
        escribir(bos, objPages + " 0 obj\n<< /Type /Pages /Count " + totalPaginas + " /Kids " + kids + " >>\nendobj\n");

        offsets.add(bos.size());
        escribir(bos, objFont + " 0 obj\n<< /Type /Font /Subtype /Type1 "
            + "/BaseFont /Courier /Encoding /WinAnsiEncoding >>\nendobj\n");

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

        for (int i = 0; i < totalPaginas; i++) {
            offsets.add(bos.size());
            int objContenido = objContenido0 + i;
            StringBuilder stream = new StringBuilder();
            stream.append("BT /F1 9 Tf ");
            stream.append(MARGEN_IZQ).append(" ").append(PAGINA_ALTO - 50).append(" Td\n");
            boolean primera = true;
            for (String linea : paginas.get(i)) {
                if (!primera) stream.append("0 -").append(LINEA_ALTURA).append(" Td\n");
                primera = false;
                stream.append("(").append(linea).append(") Tj\n");
            }
            stream.append("ET");
            byte[] contBytes = stream.toString().getBytes(StandardCharsets.ISO_8859_1);
            escribir(bos, objContenido + " 0 obj\n<< /Length " + contBytes.length + " >>\nstream\n");
            bos.write(contBytes);
            escribir(bos, "\nendstream\nendobj\n");
        }

        int xrefOffset = bos.size();
        int totalObjetos = 3 + totalPaginas * 2;
        escribir(bos, "xref\n0 " + (totalObjetos + 1) + "\n");
        escribir(bos, "0000000000 65535 f \n");
        for (int off : offsets) escribir(bos, String.format("%010d 00000 n \n", off));

        escribir(bos, "trailer\n<< /Size " + (totalObjetos + 1) + " /Root " + objCatalog + " 0 R >>\n"
            + "startxref\n" + xrefOffset + "\n%%EOF\n");

        return bos.toByteArray();
    }

    private static void escribir(ByteArrayOutputStream bos, String s) throws Exception {
        bos.write(s.getBytes(StandardCharsets.ISO_8859_1));
    }

    // ── Diálogo de exportación (JFileChooser + apertura) ─────────────────────

    /**
     * Pide destino y formato (CSV/PDF) con un JFileChooser, exporta y ofrece
     * abrir el archivo. Punto de entrada usado por todos los botones "Exportar".
     *
     * @return true si el documento se generó (false si el usuario canceló o falló)
     */
    public static boolean exportarDesde(java.awt.Component padre, String nombreBase, Doc doc) {
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
        chooser.setDialogTitle("Exportar " + doc.titulo);
        chooser.setSelectedFile(new File(nombreBase + ".pdf"));
        javax.swing.filechooser.FileNameExtensionFilter fPdf =
            new javax.swing.filechooser.FileNameExtensionFilter("PDF (*.pdf)", "pdf");
        javax.swing.filechooser.FileNameExtensionFilter fCsv =
            new javax.swing.filechooser.FileNameExtensionFilter("CSV (*.csv)", "csv");
        chooser.addChoosableFileFilter(fCsv);
        chooser.setFileFilter(fPdf);

        int op = chooser.showSaveDialog(padre);
        if (op != javax.swing.JFileChooser.APPROVE_OPTION) return false;

        boolean comoPdf = chooser.getFileFilter() == fPdf;
        try {
            File destino = comoPdf ? exportarPdf(doc, chooser.getSelectedFile())
                                    : exportarCsv(doc, chooser.getSelectedFile());
            int abrir = javax.swing.JOptionPane.showConfirmDialog(padre,
                "Documento generado: " + destino.getName() + "\n¿Abrirlo ahora?",
                "Exportación completa", javax.swing.JOptionPane.YES_NO_OPTION,
                javax.swing.JOptionPane.INFORMATION_MESSAGE);
            if (abrir == javax.swing.JOptionPane.YES_OPTION) java.awt.Desktop.getDesktop().open(destino);
            return true;
        } catch (Exception e) {
            javax.swing.JOptionPane.showMessageDialog(padre,
                "No se pudo generar el documento: " + e.getMessage(),
                "Error", javax.swing.JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
}

package galax.erp.util;

import galax.util.GalaxTheme;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.awt.Color;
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
 * ExportadorErp — documentación que genera el ERP. Un {@link Doc} describe un
 * documento genérico (título, metadatos, secciones de pares clave-valor y tablas)
 * que se vuelca a:
 *
 *   - PDF: con OpenPDF (com.lowagie.text.*): banda de marca burdeos, tablas con
 *     cabecera sombreada, zebra, bordes y montos alineados a la derecha.
 *   - Excel (.xlsx): con Apache POI (XSSF): mismos estilos, montos como número
 *     real (Excel los suma), cabecera congelada y columnas autoajustadas.
 *   - CSV: BOM UTF-8 + separador ';' (intercambio de datos, no presentable).
 *
 * El modelo {@link Doc} es la fuente única: los botones "Exportar" de Finanzas,
 * el "Cierre mensual" y los documentos operativos (OC, planilla) arman un Doc y
 * eligen formato aquí. Cambiar el look de los reportes = tocar solo este archivo.
 */
public final class ExportadorErp {

    private static final DateTimeFormatter FMT_GEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    // Paleta de marca (reusa GalaxTheme para no divergir del look de la app).
    private static final Color BURDEOS = GalaxTheme.ACCION_PRIMARIA;
    private static final Color TEXTO   = GalaxTheme.TEXTO_PRINCIPAL;
    private static final Color TEXTO2  = GalaxTheme.TEXTO_SECUNDARIO;
    private static final Color BORDE   = GalaxTheme.BORDE;
    private static final Color ZEBRA   = new Color(0xF5, 0xF6, 0xF8);
    private static final Color BLANCO  = Color.WHITE;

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

    // ── Heurística de columnas numéricas (montos) ────────────────────────────

    /** Valor numérico de una celda de monto ("S/ 1,234.50" → 1234.50), o null si no lo es. */
    private static Double montoDe(String s) {
        if (s == null) return null;
        String t = s.replace("S/", "").replace(" ", "").replace(",", "").trim();
        if (t.isEmpty() || !t.matches("[-+]?\\d+(\\.\\d+)?")) return null;
        try { return Double.parseDouble(t); } catch (NumberFormatException e) { return null; }
    }

    /** Una columna es numérica si TODAS sus celdas no vacías son montos (para alinear a la derecha). */
    private static boolean[] columnasNumericas(BloqueTabla t) {
        boolean[] num = new boolean[t.cabeceras.length];
        for (int c = 0; c < num.length; c++) {
            boolean alguna = false, todas = true;
            for (String[] fila : t.filas) {
                String v = c < fila.length ? fila[c] : "";
                if (v == null || v.isBlank() || v.equals("—")) continue;
                alguna = true;
                if (montoDe(v) == null) { todas = false; break; }
            }
            num[c] = alguna && todas;
        }
        return num;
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
                    w.write(String.join(";", mapear(t.cabeceras)) + "\n");
                    for (String[] fila : t.filas)
                        w.write(String.join(";", mapear(fila)) + "\n");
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

    private static String[] mapear(String[] in) {
        String[] out = new String[in.length];
        for (int i = 0; i < in.length; i++) out[i] = csv(in[i]);
        return out;
    }

    // ── PDF con OpenPDF ──────────────────────────────────────────────────────

    public static File exportarPdf(Doc doc, File destino) throws Exception {
        destino = conExtension(destino, ".pdf");
        if (!doc.metadatos.containsKey("Generado"))
            doc.meta("Generado", LocalDateTime.now().format(FMT_GEN));

        Document pdf = new Document(PageSize.A4, 48, 48, 60, 54);
        try (FileOutputStream fos = new FileOutputStream(destino)) {
            PdfWriter writer = PdfWriter.getInstance(pdf, fos);
            writer.setPageEvent(new PieDePagina(doc.metadatos.getOrDefault("Generado", "")));
            pdf.open();

            pdf.add(bandaMarca(doc.titulo));

            Paragraph tit = new Paragraph(doc.titulo, font(16, Font.BOLD, TEXTO));
            tit.setSpacingBefore(10);
            tit.setSpacingAfter(4);
            pdf.add(tit);

            for (Map.Entry<String, String> m : doc.metadatos.entrySet()) {
                Paragraph p = new Paragraph();
                p.add(new Chunk(m.getKey() + ":  ", font(9, Font.NORMAL, TEXTO2)));
                p.add(new Chunk(m.getValue(), font(9, Font.BOLD, TEXTO2)));
                p.setLeading(12);
                pdf.add(p);
            }

            for (Bloque b : doc.bloques) {
                if (b instanceof BloqueTitulo) {
                    Paragraph s = new Paragraph(((BloqueTitulo) b).texto, font(11, Font.BOLD, BURDEOS));
                    s.setSpacingBefore(14);
                    s.setSpacingAfter(3);
                    pdf.add(s);
                    LineSeparator rule = new LineSeparator(0.6f, 100, BORDE, Element.ALIGN_CENTER, -3);
                    pdf.add(new Chunk(rule));
                } else if (b instanceof BloquePar) {
                    BloquePar par = (BloquePar) b;
                    Paragraph p = new Paragraph();
                    p.add(new Chunk(par.clave + ":  ", font(10, Font.NORMAL, TEXTO2)));
                    p.add(new Chunk(par.valor, font(10, Font.BOLD, TEXTO)));
                    p.setSpacingBefore(3);
                    p.setLeading(14);
                    pdf.add(p);
                } else if (b instanceof BloqueTabla) {
                    pdf.add(tablaPdf((BloqueTabla) b));
                }
            }
            pdf.close();
        }
        return destino;
    }

    /** Banda superior burdeos con la marca y el subtítulo del negocio. */
    private static PdfPTable bandaMarca(String titulo) throws Exception {
        PdfPTable band = new PdfPTable(1);
        band.setWidthPercentage(100);
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(BURDEOS);
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(11);
        Paragraph marca = new Paragraph("GALAX ERP", font(17, Font.BOLD, BLANCO));
        marca.setLeading(18);
        Paragraph sub = new Paragraph("Minimarket · Trujillo, Perú", font(9, Font.NORMAL, new Color(0xF2, 0xD9, 0xD9)));
        c.addElement(marca);
        c.addElement(sub);
        band.addCell(c);
        return band;
    }

    /** Tabla con cabecera burdeos, zebra, bordes y montos a la derecha. */
    private static PdfPTable tablaPdf(BloqueTabla t) throws Exception {
        int cols = t.cabeceras.length;
        boolean[] num = columnasNumericas(t);

        PdfPTable tabla = new PdfPTable(cols);
        tabla.setWidthPercentage(100);
        tabla.setWidths(anchosRelativos(t));
        tabla.setSpacingBefore(6);
        tabla.setSpacingAfter(12);
        tabla.setHeaderRows(1);

        for (int c = 0; c < cols; c++) {
            PdfPCell cell = new PdfPCell(new Phrase(t.cabeceras[c], font(9, Font.BOLD, BLANCO)));
            cell.setBackgroundColor(BURDEOS);
            cell.setBorderColor(BURDEOS);
            cell.setPadding(5);
            cell.setHorizontalAlignment(num[c] ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            tabla.addCell(cell);
        }

        for (int r = 0; r < t.filas.size(); r++) {
            String[] fila = t.filas.get(r);
            Color bg = (r % 2 == 0) ? BLANCO : ZEBRA;
            for (int c = 0; c < cols; c++) {
                String v = c < fila.length ? (fila[c] == null ? "" : fila[c]) : "";
                PdfPCell cell = new PdfPCell(new Phrase(v, font(9, Font.NORMAL, TEXTO)));
                cell.setBackgroundColor(bg);
                cell.setBorderColor(BORDE);
                cell.setPadding(4);
                cell.setHorizontalAlignment(num[c] ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                tabla.addCell(cell);
            }
        }
        return tabla;
    }

    /** Ancho relativo por columna a partir del largo máximo de su contenido (acotado). */
    private static float[] anchosRelativos(BloqueTabla t) {
        float[] w = new float[t.cabeceras.length];
        for (int c = 0; c < w.length; c++) {
            int max = t.cabeceras[c] == null ? 0 : t.cabeceras[c].length();
            for (String[] fila : t.filas)
                if (c < fila.length && fila[c] != null) max = Math.max(max, fila[c].length());
            w[c] = Math.min(40, Math.max(6, max));   // acota para que ninguna columna acapare
        }
        return w;
    }

    private static Font font(float size, int style, Color color) {
        return FontFactory.getFont(FontFactory.HELVETICA, size, style, color);
    }

    /** Pie de página en cada hoja: origen del documento a la izquierda, número a la derecha. */
    private static final class PieDePagina extends PdfPageEventHelper {
        private final Font f = font(8, Font.NORMAL, GalaxTheme.TEXTO_TERCIARIO);
        private final String generado;
        PieDePagina(String generado) { this.generado = generado; }
        @Override public void onEndPage(PdfWriter writer, Document doc) {
            Rectangle r = doc.getPageSize();
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_LEFT,
                new Phrase("Galax ERP · " + generado, f), doc.leftMargin(), r.getBottom(32), 0);
            ColumnText.showTextAligned(writer.getDirectContent(), Element.ALIGN_RIGHT,
                new Phrase("Página " + writer.getPageNumber(), f),
                r.getWidth() - doc.rightMargin(), r.getBottom(32), 0);
        }
    }

    // ── Excel .xlsx con Apache POI ───────────────────────────────────────────

    public static File exportarXlsx(Doc doc, File destino) throws Exception {
        destino = conExtension(destino, ".xlsx");
        if (!doc.metadatos.containsKey("Generado"))
            doc.meta("Generado", LocalDateTime.now().format(FMT_GEN));

        try (XSSFWorkbook wb = new XSSFWorkbook()) {
            XSSFSheet sh = wb.createSheet(WorkbookUtil.createSafeSheetName(doc.titulo));
            Estilos e = new Estilos(wb);
            int r = 0, maxCols = 1;

            Row rTit = sh.createRow(r++);
            celda(rTit, 0, "GALAX ERP — " + doc.titulo, e.titulo);
            celda(sh.createRow(r++), 0, "Minimarket · Trujillo, Perú", e.subtitulo);

            for (Map.Entry<String, String> m : doc.metadatos.entrySet()) {
                Row row = sh.createRow(r++);
                celda(row, 0, m.getKey(), e.metaKey);
                celda(row, 1, m.getValue(), e.metaVal);
            }
            r++; // fila en blanco

            for (Bloque b : doc.bloques) {
                if (b instanceof BloqueTitulo) {
                    r++; // respiro antes de la sección
                    celda(sh.createRow(r++), 0, ((BloqueTitulo) b).texto, e.seccion);
                } else if (b instanceof BloquePar) {
                    BloquePar par = (BloquePar) b;
                    Row row = sh.createRow(r++);
                    celda(row, 0, par.clave, e.metaKey);
                    celda(row, 1, par.valor, e.metaVal);
                } else if (b instanceof BloqueTabla) {
                    BloqueTabla t = (BloqueTabla) b;
                    boolean[] num = columnasNumericas(t);
                    maxCols = Math.max(maxCols, t.cabeceras.length);

                    Row head = sh.createRow(r++);
                    for (int c = 0; c < t.cabeceras.length; c++)
                        celda(head, c, t.cabeceras[c], e.header);

                    for (int i = 0; i < t.filas.size(); i++) {
                        String[] fila = t.filas.get(i);
                        Row row = sh.createRow(r++);
                        boolean zebra = (i % 2 == 1);
                        for (int c = 0; c < t.cabeceras.length; c++) {
                            String v = c < fila.length ? fila[c] : "";
                            Double monto = num[c] ? montoDe(v) : null;
                            Cell cell = row.createCell(c);
                            if (monto != null) {
                                cell.setCellValue(monto);
                                cell.setCellStyle(zebra ? e.numZebra : e.num);
                            } else {
                                cell.setCellValue(v == null ? "" : v);
                                cell.setCellStyle(zebra ? e.celdaZebra : e.celda);
                            }
                        }
                    }
                }
            }

            if (maxCols > 1) sh.addMergedRegion(new CellRangeAddress(0, 0, 0, maxCols - 1));
            sh.createFreezePane(0, 1);
            for (int c = 0; c < maxCols; c++) {
                try { sh.autoSizeColumn(c); } catch (Exception ignore) { /* headless raro */ }
                int ancho = sh.getColumnWidth(c);
                sh.setColumnWidth(c, Math.min(60 * 256, Math.max(ancho + 512, 12 * 256)));
            }

            try (FileOutputStream fos = new FileOutputStream(destino)) { wb.write(fos); }
        }
        return destino;
    }

    private static void celda(Row row, int col, String texto, XSSFCellStyle estilo) {
        Cell c = row.createCell(col);
        c.setCellValue(texto == null ? "" : texto);
        c.setCellStyle(estilo);
    }

    /** Estilos reutilizables del libro (crearlos una sola vez es requisito de POI). */
    private static final class Estilos {
        final XSSFCellStyle titulo, subtitulo, metaKey, metaVal, seccion, header, celda, celdaZebra, num, numZebra;

        Estilos(XSSFWorkbook wb) {
            XSSFColor burdeos = color(BURDEOS);
            XSSFColor zebra   = color(ZEBRA);
            XSSFColor bordeCol = color(BORDE);

            titulo = base(wb); titulo.setFont(fuente(wb, 15, true, TEXTO));
            subtitulo = base(wb); subtitulo.setFont(fuente(wb, 10, false, TEXTO2));
            metaKey = base(wb); metaKey.setFont(fuente(wb, 10, true, TEXTO2));
            metaVal = base(wb); metaVal.setFont(fuente(wb, 10, false, TEXTO));
            seccion = base(wb); seccion.setFont(fuente(wb, 12, true, BURDEOS));

            header = base(wb);
            header.setFont(fuente(wb, 10, true, BLANCO));
            header.setFillForegroundColor(burdeos);
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            header.setVerticalAlignment(VerticalAlignment.CENTER);
            borde(header, bordeCol);

            celda = cuerpo(wb, null, bordeCol, false);
            celdaZebra = cuerpo(wb, zebra, bordeCol, false);
            num = cuerpo(wb, null, bordeCol, true);
            numZebra = cuerpo(wb, zebra, bordeCol, true);
            short fmt = wb.createDataFormat().getFormat("#,##0.00");
            num.setDataFormat(fmt);
            numZebra.setDataFormat(fmt);
        }

        private static XSSFCellStyle cuerpo(XSSFWorkbook wb, XSSFColor fill, XSSFColor bordeCol, boolean derecha) {
            XSSFCellStyle s = base(wb);
            s.setFont(fuente(wb, 10, false, TEXTO));
            if (fill != null) {
                s.setFillForegroundColor(fill);
                s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            }
            if (derecha) s.setAlignment(HorizontalAlignment.RIGHT);
            borde(s, bordeCol);
            return s;
        }

        private static XSSFCellStyle base(XSSFWorkbook wb) { return wb.createCellStyle(); }

        private static XSSFFont fuente(XSSFWorkbook wb, int size, boolean bold, Color color) {
            XSSFFont f = wb.createFont();
            f.setFontName("Calibri");
            f.setFontHeightInPoints((short) size);
            f.setBold(bold);
            f.setColor(color(color));
            return f;
        }

        private static void borde(XSSFCellStyle s, XSSFColor c) {
            s.setBorderTop(BorderStyle.THIN);    s.setTopBorderColor(c);
            s.setBorderBottom(BorderStyle.THIN); s.setBottomBorderColor(c);
            s.setBorderLeft(BorderStyle.THIN);   s.setLeftBorderColor(c);
            s.setBorderRight(BorderStyle.THIN);  s.setRightBorderColor(c);
        }

        private static XSSFColor color(Color c) {
            return new XSSFColor(new byte[]{(byte) c.getRed(), (byte) c.getGreen(), (byte) c.getBlue()}, null);
        }
    }

    // ── Diálogo de exportación (JFileChooser + apertura) ─────────────────────

    private static File conExtension(File destino, String ext) {
        String path = destino.getAbsolutePath();
        String lower = path.toLowerCase();
        for (String otra : new String[]{".pdf", ".csv", ".xlsx"})
            if (lower.endsWith(otra) && !otra.equals(ext)) path = path.substring(0, path.length() - otra.length());
        if (!path.toLowerCase().endsWith(ext)) path += ext;
        return new File(path);
    }

    /**
     * Pide destino y formato (PDF/Excel/CSV) con un JFileChooser, exporta y abre el
     * archivo directamente (sin preguntar). Punto de entrada usado por todos los
     * botones "Exportar".
     *
     * @return true si el documento se generó (false si el usuario canceló o falló)
     */
    public static boolean exportarDesde(java.awt.Component padre, String nombreBase, Doc doc) {
        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
        chooser.setDialogTitle("Exportar " + doc.titulo);
        chooser.setSelectedFile(new File(nombreBase + ".pdf"));
        javax.swing.filechooser.FileNameExtensionFilter fPdf =
            new javax.swing.filechooser.FileNameExtensionFilter("PDF (*.pdf)", "pdf");
        javax.swing.filechooser.FileNameExtensionFilter fXlsx =
            new javax.swing.filechooser.FileNameExtensionFilter("Excel (*.xlsx)", "xlsx");
        javax.swing.filechooser.FileNameExtensionFilter fCsv =
            new javax.swing.filechooser.FileNameExtensionFilter("CSV (*.csv)", "csv");
        chooser.addChoosableFileFilter(fXlsx);
        chooser.addChoosableFileFilter(fCsv);
        chooser.setFileFilter(fPdf);

        int op = chooser.showSaveDialog(padre);
        if (op != javax.swing.JFileChooser.APPROVE_OPTION) return false;

        javax.swing.filechooser.FileFilter elegido = chooser.getFileFilter();
        try {
            File destino;
            if (elegido == fXlsx)      destino = exportarXlsx(doc, chooser.getSelectedFile());
            else if (elegido == fCsv)  destino = exportarCsv(doc, chooser.getSelectedFile());
            else                       destino = exportarPdf(doc, chooser.getSelectedFile());
            java.awt.Desktop.getDesktop().open(destino);
            return true;
        } catch (Exception e) {
            javax.swing.JOptionPane.showMessageDialog(padre,
                "No se pudo generar el documento: " + e.getMessage(),
                "Error", javax.swing.JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
}

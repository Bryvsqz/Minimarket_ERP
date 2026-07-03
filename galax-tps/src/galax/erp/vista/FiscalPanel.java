package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.IndicadoresFinancieros;
import galax.erp.controlador.FinanzasController.InformeIgv;
import galax.erp.util.ExportadorErp;
import galax.erp.util.ExportadorErp.Doc;
import galax.erp.vista.componentes.PanelColumna;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * FiscalPanel — pestaña "Fiscal" del módulo Finanzas (agregado de nota): informe
 * de IGV (débito vs. crédito fiscal), renta estimada e indicadores financieros
 * (balance simplificado, utilidad neta, ROI/ROE). TODO derivado de los datos ya
 * capturados; el docente descartó libro mayor y doble partida, así que las cifras
 * son de gestión, no declarativas. Tasas en la tabla parametro (tasa_igv,
 * tasa_renta) con defaults 18 % y 29.5 %.
 */
public class FiscalPanel extends JPanel {

    private static final Color VERDE  = new Color(0x1F, 0x6B, 0x3B);
    private static final Color DORADO = new Color(0x85, 0x4F, 0x0B);

    private final String token;

    private PeriodoSelector selector;
    private final JPanel contenido = new JPanel(new BorderLayout());

    public FiscalPanel(String token) {
        this.token = token;

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirBarra(), BorderLayout.NORTH);
        contenido.setOpaque(false);
        add(contenido, BorderLayout.CENTER);

        refrescar(selector.periodo());
    }

    private JComponent construirBarra() {
        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);

        JPanel izq = new JPanel();
        izq.setLayout(new BoxLayout(izq, BoxLayout.Y_AXIS));
        izq.setOpaque(false);
        JLabel titulo = new JLabel("Informes fiscales y financieros");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel sub = new JLabel("Cifras derivadas y simplificadas con fines de gestión (sin doble partida; no declarativas).");
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setBorder(new EmptyBorder(2, 0, 0, 3));
        izq.add(titulo);
        izq.add(sub);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        JButton btnExportar = GalaxTheme.botonSecundario("Exportar");
        btnExportar.addActionListener(e -> exportar());
        der.add(selector);
        der.add(btnExportar);

        barra.add(izq, BorderLayout.WEST);
        barra.add(der, BorderLayout.EAST);
        return barra;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private InformeIgv igvActual;
    private IndicadoresFinancieros indActual;

    private void refrescar(String periodo) {
        SwingWorker<Void, Void> worker = new SwingWorker<>() {
            InformeIgv igv;
            IndicadoresFinancieros ind;
            @Override protected Void doInBackground() {
                igv = FinanzasController.informeIgv(token, periodo);
                ind = FinanzasController.indicadoresFinancieros(token, periodo);
                return null;
            }
            @Override protected void done() { igvActual = igv; indActual = ind; pintar(igv, ind); }
        };
        worker.execute();
    }

    private void pintar(InformeIgv igv, IndicadoresFinancieros ind) {
        contenido.removeAll();

        JPanel raiz = new PanelColumna();
        raiz.setBackground(GalaxTheme.FONDO_PRINCIPAL);

        raiz.add(construirCardIgv(igv));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));
        raiz.add(construirCardRenta(ind));
        raiz.add(Box.createRigidArea(new Dimension(0, 13)));
        raiz.add(construirCardBalance(ind));

        JScrollPane sp = new JScrollPane(raiz, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        contenido.add(sp, BorderLayout.CENTER);
        contenido.revalidate();
        contenido.repaint();
    }

    /** IGV del período: débito (ventas) − crédito (compras) = saldo a pagar / a favor. */
    private JComponent construirCardIgv(InformeIgv igv) {
        String tasaPct = igv != null
            ? igv.tasa.multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString() + "%"
            : "—";
        JPanel card = cardBlanca("IGV del período (tasa " + tasaPct + ", derivado del precio final)");
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 155));
        if (igv == null) {
            card.add(placeholder("Sin datos del período."), BorderLayout.CENTER);
            return card;
        }
        BigDecimal saldo = igv.saldo();
        JPanel fila = new JPanel(new GridLayout(1, 3, 11, 0));
        fila.setOpaque(false);
        fila.add(celda("Débito fiscal (IGV de ventas)", Fmt.soles(igv.debitoFiscal), GalaxTheme.TEXTO_PRINCIPAL));
        fila.add(celda("Crédito fiscal (IGV de compras)", Fmt.soles(igv.creditoFiscal), GalaxTheme.TEXTO_PRINCIPAL));
        fila.add(celda(saldo.signum() >= 0 ? "IGV a pagar" : "Saldo a favor",
            Fmt.soles(saldo.abs()),
            saldo.signum() >= 0 ? GalaxTheme.ACCION_PRIMARIA : VERDE));
        card.add(fila, BorderLayout.CENTER);
        return card;
    }

    /** Renta estimada sobre el resultado operativo del período. */
    private JComponent construirCardRenta(IndicadoresFinancieros ind) {
        String tasaPct = ind != null
            ? ind.tasaRenta.multiply(new BigDecimal("100")).stripTrailingZeros().toPlainString() + "%"
            : "—";
        JPanel card = cardBlanca("Renta estimada del período (tasa " + tasaPct + ")");
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 155));
        if (ind == null) {
            card.add(placeholder("Sin datos del período."), BorderLayout.CENTER);
            return card;
        }
        JPanel fila = new JPanel(new GridLayout(1, 3, 11, 0));
        fila.setOpaque(false);
        fila.add(celda("Resultado operativo", Fmt.soles(ind.resultadoOperativo),
            ind.resultadoOperativo.signum() >= 0 ? GalaxTheme.TEXTO_PRINCIPAL : GalaxTheme.ACCION_PRIMARIA));
        fila.add(celda("Renta estimada", Fmt.soles(ind.rentaEstimada),
            ind.rentaEstimada.signum() > 0 ? DORADO : GalaxTheme.TEXTO_PRINCIPAL));
        fila.add(celda("Utilidad neta", Fmt.soles(ind.utilidadNeta),
            ind.utilidadNeta.signum() >= 0 ? VERDE : GalaxTheme.ACCION_PRIMARIA));
        card.add(fila, BorderLayout.CENTER);

        JLabel nota = new JLabel("La renta se estima solo sobre resultados positivos.");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        card.add(nota, BorderLayout.SOUTH);
        return card;
    }

    /** Balance simplificado + ROI/ROE. */
    private JComponent construirCardBalance(IndicadoresFinancieros ind) {
        JPanel card = cardBlanca("Balance simplificado e indicadores");
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 210));
        if (ind == null) {
            card.add(placeholder("Sin datos del período."), BorderLayout.CENTER);
            return card;
        }

        JPanel filaSup = new JPanel(new GridLayout(1, 3, 11, 0));
        filaSup.setOpaque(false);
        filaSup.add(celda("Activo (inventario a costo)", Fmt.soles(ind.activoInventario), GalaxTheme.TEXTO_PRINCIPAL));
        filaSup.add(celda("Pasivo (cuentas por pagar)", Fmt.soles(ind.pasivoCxP), GalaxTheme.TEXTO_PRINCIPAL));
        filaSup.add(celda("Patrimonio (activo − pasivo)", Fmt.soles(ind.patrimonio()),
            ind.patrimonio().signum() >= 0 ? GalaxTheme.TEXTO_PRINCIPAL : GalaxTheme.ACCION_PRIMARIA));

        BigDecimal roi = ind.roi();
        BigDecimal roe = ind.roe();
        JPanel filaInf = new JPanel(new GridLayout(1, 2, 11, 0));
        filaInf.setOpaque(false);
        filaInf.add(celda("ROI (utilidad neta / activo)",
            roi != null ? roi.setScale(1, RoundingMode.HALF_UP) + "%" : "—",
            roi != null && roi.signum() >= 0 ? VERDE : GalaxTheme.TEXTO_PRINCIPAL));
        filaInf.add(celda("ROE (utilidad neta / patrimonio)",
            roe != null ? roe.setScale(1, RoundingMode.HALF_UP) + "%" : "—",
            roe != null && roe.signum() >= 0 ? VERDE : GalaxTheme.TEXTO_PRINCIPAL));

        JPanel filas = new JPanel(new GridLayout(2, 1, 0, 11));
        filas.setOpaque(false);
        filas.add(filaSup);
        filas.add(filaInf);
        card.add(filas, BorderLayout.CENTER);

        JLabel nota = new JLabel("Activo y pasivo son la foto ACTUAL; la utilidad corresponde al período elegido.");
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        card.add(nota, BorderLayout.SOUTH);
        return card;
    }

    // ── Exportar ─────────────────────────────────────────────────────────────

    private void exportar() {
        String periodo = selector.periodo();
        Doc doc = new Doc("Informes fiscales y financieros").meta("Período", periodo);
        if (igvActual != null) {
            BigDecimal saldo = igvActual.saldo();
            doc.seccion("IGV del período")
               .par("Débito fiscal (ventas)", Fmt.soles(igvActual.debitoFiscal))
               .par("Crédito fiscal (compras)", Fmt.soles(igvActual.creditoFiscal))
               .par(saldo.signum() >= 0 ? "IGV a pagar" : "Saldo a favor", Fmt.soles(saldo.abs()));
        }
        if (indActual != null) {
            doc.seccion("Renta estimada")
               .par("Resultado operativo", Fmt.soles(indActual.resultadoOperativo))
               .par("Renta estimada", Fmt.soles(indActual.rentaEstimada))
               .par("Utilidad neta", Fmt.soles(indActual.utilidadNeta))
               .seccion("Balance simplificado e indicadores")
               .par("Activo (inventario a costo)", Fmt.soles(indActual.activoInventario))
               .par("Pasivo (cuentas por pagar)", Fmt.soles(indActual.pasivoCxP))
               .par("Patrimonio", Fmt.soles(indActual.patrimonio()))
               .par("ROI", indActual.roi() != null ? indActual.roi().setScale(1, RoundingMode.HALF_UP) + "%" : "—")
               .par("ROE", indActual.roe() != null ? indActual.roe().setScale(1, RoundingMode.HALF_UP) + "%" : "—");
        }
        ExportadorErp.exportarDesde(this, "fiscal_" + periodo, doc);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private JPanel cardBlanca(String titulo) {
        JPanel card = new JPanel(new BorderLayout(0, 10));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(12, 14, 12, 14)));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        t.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        t.setBorder(new EmptyBorder(0, 0, 0, 3));
        card.add(t, BorderLayout.NORTH);
        return card;
    }

    /** Celda "etiqueta pequeña arriba, valor grande abajo" (mismo lenguaje que los KPI). */
    private JComponent celda(String etiqueta, String valor, Color colorValor) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setBackground(GalaxTheme.FONDO_ALTERNO);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE_SUTIL, 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        JLabel l = new JLabel(etiqueta);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setBorder(new EmptyBorder(0, 0, 0, 3));
        JLabel v = new JLabel(valor);
        v.setFont(new Font("Segoe UI", Font.BOLD, 17));
        v.setForeground(colorValor);
        v.setBorder(new EmptyBorder(0, 0, 0, 3));
        p.add(l, BorderLayout.NORTH);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    private JComponent placeholder(String texto) {
        JLabel l = new JLabel(texto, SwingConstants.CENTER);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        return l;
    }
}

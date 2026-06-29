package galax.erp.vista;

import galax.erp.controlador.MetaController;
import galax.erp.controlador.MetaController.FilaMeta;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * MetasPanel — pestaña "Metas" del módulo Ventas (RF-VEN-04).
 * Espejo de galax_metas_venta.html: lista de metas (Global / Cajero / Categoría) con
 * su período, barra de avance, porcentaje y estado (Cumplida / En curso / En riesgo /
 * No cumplida). El avance se deriva de las ventas. Solo el Gerente registra metas.
 */
public class MetasPanel extends JPanel {

    private static final String[] MESES = {"enero","febrero","marzo","abril","mayo","junio",
        "julio","agosto","septiembre","octubre","noviembre","diciembre"};

    private final String token;
    private final boolean esGerente;
    private JPanel lista;

    public MetasPanel(String token) {
        this.token = token;
        this.esGerente = GestorSesion.tieneRol(token, Usuario.ROL_GERENTE);

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        JPanel card = new JPanel(new BorderLayout(0, 12));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(14, 16, 14, 16)));
        card.add(construirCabecera(), BorderLayout.NORTH);

        lista = new JPanel();
        lista.setLayout(new BoxLayout(lista, BoxLayout.Y_AXIS));
        lista.setOpaque(false);
        JScrollPane sp = new JScrollPane(lista, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
            JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        card.add(sp, BorderLayout.CENTER);

        add(card, BorderLayout.CENTER);
        cargar();
    }

    private JComponent construirCabecera() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setOpaque(false);
        JLabel titulo = new JLabel("Metas de venta");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        enc.add(titulo, BorderLayout.WEST);
        if (esGerente) {
            JButton nueva = GalaxTheme.botonPrimario("+  Nueva meta");
            nueva.addActionListener(e -> abrirEditor());
            JPanel wrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            wrap.setOpaque(false);
            wrap.add(nueva);
            enc.add(wrap, BorderLayout.EAST);
        }
        return enc;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        lista.removeAll();
        List<FilaMeta> filas = MetaController.listar(token);
        if (filas.isEmpty()) {
            JLabel vacio = new JLabel("Aún no hay metas registradas.");
            vacio.setFont(GalaxTheme.FUENTE_BODY);
            vacio.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            vacio.setBorder(new EmptyBorder(12, 2, 12, 2));
            lista.add(vacio);
        } else {
            boolean divisorPuesto = false;
            for (FilaMeta f : filas) {
                if (f.cerrada && !divisorPuesto) {
                    lista.add(separador());
                    divisorPuesto = true;
                }
                lista.add(bloqueMeta(f));
                lista.add(Box.createRigidArea(new Dimension(0, 14)));
            }
        }
        lista.revalidate();
        lista.repaint();
    }

    private JComponent bloqueMeta(FilaMeta f) {
        JPanel b = new JPanel();
        b.setLayout(new BoxLayout(b, BoxLayout.Y_AXIS));
        b.setOpaque(false);
        b.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));

        JPanel filaTop = new JPanel(new BorderLayout());
        filaTop.setOpaque(false);
        filaTop.setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        String periodoTxt = periodoLegible(f.meta.getPeriodo()) + (f.cerrada ? "  (cerrada)" : "");
        JLabel lblTit = new JLabel(f.etiqueta + "  ·  " + periodoTxt);
        lblTit.setFont(GalaxTheme.FUENTE_BODY);
        lblTit.setForeground(f.cerrada ? GalaxTheme.TEXTO_SECUNDARIO : GalaxTheme.TEXTO_PRINCIPAL);
        filaTop.add(lblTit, BorderLayout.WEST);
        JPanel wrapBadge = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        wrapBadge.setOpaque(false);
        wrapBadge.add(badgeEstado(f.estadoTexto));
        filaTop.add(wrapBadge, BorderLayout.EAST);
        b.add(filaTop);
        b.add(Box.createRigidArea(new Dimension(0, 5)));

        JComponent barra = Componentes.barra(f.pct, GalaxTheme.ACCION_PRIMARIA);
        barra.setAlignmentX(Component.LEFT_ALIGNMENT);
        barra.setMaximumSize(new Dimension(Integer.MAX_VALUE, 9));
        barra.setPreferredSize(new Dimension(10, 9));
        b.add(barra);
        b.add(Box.createRigidArea(new Dimension(0, 4)));

        JLabel detalle = new JLabel("S/ " + Fmt.entero(f.alcanzado.longValue())
            + " de S/ " + Fmt.entero(f.meta.getMontoObjetivo().longValue())
            + "  ·  " + Math.round(f.pct) + "%");
        detalle.setFont(GalaxTheme.FUENTE_CAPTION);
        detalle.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        detalle.setAlignmentX(Component.LEFT_ALIGNMENT);
        b.add(detalle);
        return b;
    }

    private void abrirEditor() {
        Window owner = SwingUtilities.getWindowAncestor(this);
        new MetaEditorDialog(owner, token,
            MetaController.categoriasActivas(token), MetaController.cajerosActivos(token),
            this::cargar).setVisible(true);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────
    private JComponent separador() {
        JPanel s = new JPanel();
        s.setBackground(GalaxTheme.BORDE_SUTIL);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        s.setBorder(new EmptyBorder(0, 0, 0, 0));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        wrap.setBorder(new EmptyBorder(2, 0, 14, 0));
        wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 16));
        wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        wrap.add(s, BorderLayout.CENTER);
        return wrap;
    }

    private JLabel badgeEstado(String estado) {
        Color fg, bg;
        switch (estado) {
            case MetaController.CUMPLIDA:    fg = new Color(0x1F,0x6B,0x3B); bg = new Color(0xE8,0xF3,0xEC); break;
            case MetaController.EN_CURSO:    fg = new Color(0x1B,0x6C,0xA8); bg = new Color(0xE8,0xF1,0xF8); break;
            case MetaController.EN_RIESGO:   fg = new Color(0x9A,0x6A,0x1B); bg = new Color(0xFB,0xF1,0xDF); break;
            case MetaController.NO_CUMPLIDA: fg = new Color(0x9B,0x2C,0x2C); bg = new Color(0xFB,0xED,0xED); break;
            default:                         fg = new Color(0x6C,0x75,0x7D); bg = new Color(0xF1,0xF2,0xF4); break;
        }
        return Componentes.pill(estado, fg, bg);
    }

    private static String periodoLegible(String periodo) {
        try {
            int anio = Integer.parseInt(periodo.substring(0, 4));
            int mes = Integer.parseInt(periodo.substring(5, 7));
            return MESES[mes - 1] + " " + anio;
        } catch (Exception e) { return periodo; }
    }
}

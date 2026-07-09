package galax.erp.vista;

import galax.erp.controlador.FidelizacionController;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.math.BigDecimal;

/**
 * FidelizacionPanel — pestaña "Fidelización" del módulo Ventas (RF-VEN-01).
 * Espejo de galax_fidelizacion_config.html: tasa de acumulación, equivalencia de
 * canje y canje mínimo, con vista previa en vivo. Solo el Administrador edita; el
 * Gerente la ve en modo lectura. Los cambios NO son retroactivos.
 */
public class FidelizacionPanel extends JPanel {

    private final String token;
    private final boolean esAdmin;

    private JTextField campoPuntosSol;
    private JTextField campoCanje;
    private JTextField campoCanjeSoles;
    private JTextField campoCanjeMin;
    private JLabel lblPreview;
    private JLabel lblEstado;

    public FidelizacionPanel(String token) {
        this.token = token;
        this.esAdmin = GestorSesion.tieneCapacidadAdmin(token);

        setLayout(new BorderLayout());
        setBackground(GalaxTheme.FONDO_PRINCIPAL);

        JPanel columna = new JPanel();
        columna.setLayout(new BoxLayout(columna, BoxLayout.Y_AXIS));
        columna.setOpaque(false);
        columna.setBorder(new EmptyBorder(4, 2, 4, 2));

        JPanel card = construirCard();
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        columna.add(card);
        columna.add(Box.createRigidArea(new Dimension(0, 13)));
        columna.add(construirBotonera());

        add(columna, BorderLayout.NORTH);

        cargar();
    }

    private JPanel construirCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));
        card.setMaximumSize(new Dimension(560, Integer.MAX_VALUE));

        card.add(seccion("ACUMULACIÓN DE PUNTOS"));
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        campoPuntosSol = campoNumero();
        card.add(fila(texto("Otorgar"), campoPuntosSol, texto("punto(s) por cada"),
                      cajaFija("S/ 1.00"), texto("de compra.")));
        card.add(Box.createRigidArea(new Dimension(0, 16)));
        card.add(separador());
        card.add(Box.createRigidArea(new Dimension(0, 14)));

        card.add(seccion("CANJE DE PUNTOS"));
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        campoCanje = campoNumero();
        campoCanjeSoles = campoNumero();
        card.add(fila(campoCanje, texto("puntos equivalen a"), texto("S/"), campoCanjeSoles, texto("de descuento.")));
        card.add(Box.createRigidArea(new Dimension(0, 8)));
        campoCanjeMin = campoNumero();
        card.add(fila(texto("Canje mínimo:"), campoCanjeMin, texto("puntos.")));
        card.add(Box.createRigidArea(new Dimension(0, 14)));

        card.add(banner("Los cambios no son retroactivos: los puntos ya acumulados conservan "
            + "la equivalencia con que se generaron.",
            new Color(0xFB, 0xF1, 0xDF), new Color(0x85, 0x4F, 0x0B)));
        card.add(Box.createRigidArea(new Dimension(0, 10)));

        lblPreview = new JLabel(" ");
        lblPreview.setFont(GalaxTheme.FUENTE_CAPTION);
        lblPreview.setForeground(new Color(0x49, 0x50, 0x57));
        JPanel prev = banderaContenedor(lblPreview, GalaxTheme.FONDO_PRINCIPAL, GalaxTheme.BORDE_SUTIL);
        prev.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.add(prev);

        return card;
    }

    private JComponent construirBotonera() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        fila.setOpaque(false);
        fila.setMaximumSize(new Dimension(560, 44));
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblEstado = new JLabel(" ");
        lblEstado.setFont(GalaxTheme.FUENTE_CAPTION);
        lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        fila.add(lblEstado);

        if (esAdmin) {
            JButton descartar = GalaxTheme.botonSecundario("Descartar");
            descartar.addActionListener(e -> cargar());
            JButton guardar = GalaxTheme.botonPrimario("Guardar cambios");
            guardar.addActionListener(e -> guardar());
            fila.add(descartar);
            fila.add(guardar);
        } else {
            JLabel ro = new JLabel("Solo lectura (configura el Administrador)");
            ro.setFont(GalaxTheme.FUENTE_CAPTION);
            ro.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            fila.add(ro);
        }
        return fila;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        FidelizacionController.Config cfg = FidelizacionController.obtener(token);
        campoPuntosSol.setText(cfg.puntosPorSol.stripTrailingZeros().toPlainString());
        campoCanje.setText(String.valueOf(cfg.puntosPorSolCanje));
        campoCanjeSoles.setText(cfg.solesPorCanje.stripTrailingZeros().toPlainString());
        campoCanjeMin.setText(String.valueOf(cfg.canjeMinimo));
        actualizarPreview();
        if (lblEstado != null) { lblEstado.setText(" "); }
    }

    private void guardar() {
        try {
            BigDecimal pps = new BigDecimal(campoPuntosSol.getText().trim());
            int canje = Integer.parseInt(campoCanje.getText().trim());
            BigDecimal canjeSoles = new BigDecimal(campoCanjeSoles.getText().trim());
            int min   = Integer.parseInt(campoCanjeMin.getText().trim());
            FidelizacionController.Resultado r = FidelizacionController.guardar(token, pps, canje, min, canjeSoles);
            if (r.fueExitoso()) mostrar(r.getMensaje(), GalaxTheme.EXITO);
            else                mostrar(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
        } catch (NumberFormatException ex) {
            mostrar("Revise que los valores sean numéricos.", GalaxTheme.ACCION_CRITICA);
        }
    }

    private void actualizarPreview() {
        try {
            BigDecimal pps = new BigDecimal(campoPuntosSol.getText().trim());
            int canje = Integer.parseInt(campoCanje.getText().trim());
            double soles = Double.parseDouble(campoCanjeSoles.getText().trim());
            int ptsEjemplo = new BigDecimal("45.00").multiply(pps).intValue();
            double valeSaldo = canje == 0 ? 0 : 1240.0 / canje * soles;
            lblPreview.setText(String.format(
                "<html><div style='width:460px;'>Vista previa: una compra de S/ 45.00 otorga "
              + "%d puntos; un saldo de 1,240 puntos vale S/ %.2f.</div></html>", ptsEjemplo, valeSaldo));
        } catch (NumberFormatException ex) {
            lblPreview.setText("Vista previa: ingrese valores numéricos para calcular.");
        }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────
    private JTextField campoNumero() {
        JTextField f = new JTextField(4);
        GalaxTheme.estilizarCampo(f);
        f.setEnabled(esAdmin);
        f.setMaximumSize(new Dimension(70, 32));
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { actualizarPreview(); }
            public void removeUpdate(DocumentEvent e) { actualizarPreview(); }
            public void changedUpdate(DocumentEvent e) { actualizarPreview(); }
        });
        return f;
    }

    private JLabel cajaFija(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        l.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(6, 12, 6, 12)));
        return l;
    }

    private JLabel texto(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        l.setBorder(new EmptyBorder(0, 0, 0, 2)); // evita el recorte del último glifo
        return l;
    }

    private JLabel seccion(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JComponent fila(JComponent... comps) {
        JPanel f = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        f.setOpaque(false);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(560, 44));
        for (JComponent c : comps) f.add(c);
        return f;
    }

    private JComponent separador() {
        JPanel s = new JPanel();
        s.setBackground(GalaxTheme.BORDE_SUTIL);
        s.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        s.setAlignmentX(Component.LEFT_ALIGNMENT);
        return s;
    }

    private JComponent banner(String texto, Color bg, Color fg) {
        JTextArea ta = new JTextArea(texto);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setEditable(false);
        ta.setFocusable(false);
        ta.setOpaque(false);
        ta.setRows(2);
        ta.setFont(GalaxTheme.FUENTE_CAPTION);
        ta.setForeground(fg);
        return banderaContenedor(ta, bg, bg);
    }

    private JPanel banderaContenedor(JComponent inner, Color bg, Color borde) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(bg);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borde, 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        p.setMaximumSize(new Dimension(560, 110));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(inner, BorderLayout.CENTER);
        return p;
    }

    private void mostrar(String msg, Color color) {
        galax.erp.vista.componentes.Componentes.mensaje(lblEstado,
            color == GalaxTheme.EXITO ? "check" : "x", msg, color);
    }
}

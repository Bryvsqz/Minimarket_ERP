package galax.erp.vista;

import galax.erp.controlador.RrhhController;
import galax.erp.controlador.RrhhController.ResultadoRRHH;
import galax.erp.dominio.DetalleEvaluacion;
import galax.erp.dominio.Evaluacion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;
import galax.util.Iconos;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/**
 * EvaluacionDetalleDialog — detalle de una evaluación de desempeño, espejo de
 * galax_evaluacion_desempeno.html: header con avatar e identidad del evaluado,
 * los 7 criterios con barras de puntaje, el promedio resultante, comentarios y
 * (para el Gerente, si está PENDIENTE) las acciones Aprobar / Devolver con la
 * advertencia de inmutabilidad.
 */
public class EvaluacionDetalleDialog extends JDialog {

    private static final Color BURDEOS      = GalaxTheme.ACCION_PRIMARIA;
    private static final Color AVATAR_BG    = new Color(0xF8, 0xE6, 0xE6);
    private static final Color NOTA_AMBAR   = new Color(0x9A, 0x6A, 0x1B);
    private static final Color GRIS_BLOQUE  = new Color(0xF8, 0xF9, 0xFA);

    private final String token;
    private final int idEvaluacion;
    private final Runnable alResolver;

    public EvaluacionDetalleDialog(Window owner, String token, int idEvaluacion,
                                   String nombreEmpleado, String cargo,
                                   boolean esGerente, Runnable alResolver) {
        super(owner, "Evaluación de desempeño", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.idEvaluacion = idEvaluacion;
        this.alResolver = alResolver;

        Object[] cabecera = RrhhController.obtenerEvaluacion(token, idEvaluacion);
        if (cabecera == null) {
            JOptionPane.showMessageDialog(owner, "No se encontró la evaluación #" + idEvaluacion + ".",
                "Aviso", JOptionPane.WARNING_MESSAGE);
            dispose();
            return;
        }
        Evaluacion ev = (Evaluacion) cabecera[0];
        String evaluador = (String) cabecera[1];
        List<DetalleEvaluacion> criterios = RrhhController.obtenerCriteriosEvaluacion(token, idEvaluacion);

        setSize(540, 600);
        setLocationRelativeTo(owner);
        setLayout(new BorderLayout());
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);

        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(18, 22, 12, 22));

        cuerpo.add(construirHeader(ev, nombreEmpleado, cargo, evaluador));
        cuerpo.add(Box.createRigidArea(new Dimension(0, 14)));
        cuerpo.add(construirCriterios(criterios));
        cuerpo.add(Box.createRigidArea(new Dimension(0, 10)));
        cuerpo.add(construirPuntajeResultante(ev, criterios.size()));
        if (ev.getComentarios() != null && !ev.getComentarios().isBlank()) {
            cuerpo.add(Box.createRigidArea(new Dimension(0, 12)));
            cuerpo.add(construirComentarios(ev.getComentarios()));
        }
        cuerpo.add(Box.createVerticalGlue());

        add(cuerpo, BorderLayout.CENTER);
        if (esGerente && Evaluacion.PENDIENTE.equals(ev.getEstado()))
            add(construirAcciones(), BorderLayout.SOUTH);

        setVisible(true);
    }

    // ── Header: avatar + identidad + pill de estado ──────────────────────────
    private JComponent construirHeader(Evaluacion ev, String nombre, String cargo, String evaluador) {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setOpaque(false);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));

        String iniciales = inicialesDe(nombre);
        JComponent avatar = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(AVATAR_BG);
                g2.fillOval(0, (getHeight() - 36) / 2, 36, 36);
                g2.setColor(BURDEOS);
                g2.setFont(new Font("Segoe UI", Font.BOLD, 12));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(iniciales, (36 - fm.stringWidth(iniciales)) / 2,
                    (getHeight() - 36) / 2 + (36 + fm.getAscent() - fm.getDescent()) / 2);
                g2.dispose();
            }
        };
        avatar.setPreferredSize(new Dimension(36, 44));
        header.add(avatar, BorderLayout.WEST);

        JPanel centro = new JPanel();
        centro.setLayout(new BoxLayout(centro, BoxLayout.Y_AXIS));
        centro.setOpaque(false);
        JLabel lblNombre = new JLabel(nombre + " · " + cargo);
        lblNombre.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblNombre.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JLabel lblDetalle = new JLabel("Período " + ev.getPeriodo() + " · evaluó " + evaluador);
        lblDetalle.setFont(GalaxTheme.FUENTE_CAPTION);
        lblDetalle.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        centro.add(Box.createVerticalGlue());
        centro.add(lblNombre);
        centro.add(lblDetalle);
        centro.add(Box.createVerticalGlue());
        header.add(centro, BorderLayout.CENTER);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 12));
        der.setOpaque(false);
        der.add(pillEstado(ev.getEstado()));
        header.add(der, BorderLayout.EAST);
        return header;
    }

    private JLabel pillEstado(String estado) {
        switch (estado) {
            case Evaluacion.APROBADA:
                return Componentes.pill("Aprobada", GalaxTheme.EXITO, new Color(0xE7, 0xF3, 0xEC));
            case Evaluacion.DEVUELTA:
                return Componentes.pill("Devuelta", GalaxTheme.TEXTO_SECUNDARIO, new Color(0xF1, 0xF2, 0xF4));
            default:
                return Componentes.pill("Pendiente de aprobación", NOTA_AMBAR, new Color(0xFB, 0xF1, 0xDF));
        }
    }

    private String inicialesDe(String nombre) {
        String[] partes = nombre.trim().split("\\s+");
        String ini = "";
        if (partes.length > 0 && !partes[0].isEmpty()) ini += partes[0].charAt(0);
        if (partes.length > 1 && !partes[1].isEmpty()) ini += partes[1].charAt(0);
        return ini.toUpperCase();
    }

    // ── Criterios con barras (renderiza lo que haya persistido) ─────────────
    private JComponent construirCriterios(List<DetalleEvaluacion> criterios) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        for (DetalleEvaluacion d : criterios) {
            JPanel fila = new JPanel(new BorderLayout(10, 0));
            fila.setOpaque(false);
            fila.setAlignmentX(Component.LEFT_ALIGNMENT);
            fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));

            JLabel lbl = new JLabel(RrhhController.etiquetaCriterio(d.getCriterio()));
            lbl.setFont(GalaxTheme.FUENTE_BODY);
            lbl.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
            fila.add(lbl, BorderLayout.CENTER);

            JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            der.setOpaque(false);
            JComponent barra = Componentes.barra(d.getPuntaje() * 20.0, BURDEOS);
            barra.setPreferredSize(new Dimension(140, 6));
            JPanel barraWrap = new JPanel(new GridBagLayout());
            barraWrap.setOpaque(false);
            barraWrap.setPreferredSize(new Dimension(140, 24));
            barraWrap.add(barra);
            der.add(barraWrap);
            JLabel lblPts = new JLabel(d.getPuntaje() + "/5");
            lblPts.setFont(GalaxTheme.FUENTE_CAPTION);
            lblPts.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lblPts.setPreferredSize(new Dimension(26, 24));
            lblPts.setHorizontalAlignment(SwingConstants.RIGHT);
            der.add(lblPts);
            fila.add(der, BorderLayout.EAST);

            panel.add(fila);
        }
        if (criterios.isEmpty()) {
            JLabel vacio = new JLabel("Esta evaluación no tiene detalle de criterios registrado.");
            vacio.setFont(GalaxTheme.FUENTE_BODY);
            vacio.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(vacio);
        }
        return panel;
    }

    // ── Puntaje resultante (promedio persistido en la evaluación) ────────────
    private JComponent construirPuntajeResultante(Evaluacion ev, int numCriterios) {
        JPanel bloque = new JPanel(new BorderLayout());
        bloque.setBackground(GRIS_BLOQUE);
        bloque.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE_SUTIL),
            new EmptyBorder(11, 16, 11, 16)));
        bloque.setAlignmentX(Component.LEFT_ALIGNMENT);
        bloque.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));

        JLabel lbl = new JLabel("Puntaje resultante"
            + (numCriterios > 0 ? " (promedio de " + numCriterios + " criterios)" : ""));
        lbl.setFont(GalaxTheme.FUENTE_BODY);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        bloque.add(lbl, BorderLayout.WEST);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        der.setOpaque(false);
        JLabel lblNota = new JLabel(ev.getPuntaje() != null
            ? ev.getPuntaje().setScale(1, java.math.RoundingMode.HALF_UP).toPlainString() : "—");
        lblNota.setFont(new Font("Segoe UI", Font.BOLD, 20));
        lblNota.setForeground(BURDEOS);
        JLabel lblSobre = new JLabel("/ 5");
        lblSobre.setFont(GalaxTheme.FUENTE_CAPTION);
        lblSobre.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        der.add(lblNota);
        der.add(lblSobre);
        bloque.add(der, BorderLayout.EAST);
        return bloque;
    }

    private JComponent construirComentarios(String comentarios) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lbl = new JLabel("COMENTARIOS");
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        JTextArea txt = new JTextArea(comentarios);
        txt.setFont(GalaxTheme.FUENTE_BODY);
        txt.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        txt.setLineWrap(true);
        txt.setWrapStyleWord(true);
        txt.setEditable(false);
        txt.setOpaque(false);
        txt.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(lbl);
        panel.add(Box.createRigidArea(new Dimension(0, 4)));
        panel.add(txt);
        return panel;
    }

    // ── Acciones del Gerente (solo PENDIENTE) ────────────────────────────────
    private JComponent construirAcciones() {
        JPanel pie = new JPanel(new BorderLayout(10, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 16, 10, 16)));

        JLabel nota = new JLabel(" Una vez aprobada, la evaluación no podrá modificarse.");
        nota.setIcon(Iconos.icono("lock", 12, NOTA_AMBAR));
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(NOTA_AMBAR);
        pie.add(nota, BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        botones.setOpaque(false);
        JButton btnDevolver = GalaxTheme.botonSecundario("Devolver");
        btnDevolver.addActionListener(e -> resolver(false));
        JButton btnAprobar = GalaxTheme.botonPrimario("Aprobar evaluación");
        btnAprobar.setIcon(Iconos.blanco("check", 13));
        btnAprobar.setIconTextGap(6);
        btnAprobar.addActionListener(e -> resolver(true));
        botones.add(btnDevolver);
        botones.add(btnAprobar);
        pie.add(botones, BorderLayout.EAST);
        return pie;
    }

    private void resolver(boolean aprobar) {
        String accion = aprobar ? "aprobar" : "devolver para corrección";
        int op = JOptionPane.showConfirmDialog(this,
            "¿Desea " + accion + " esta evaluación?", "Confirmar", JOptionPane.YES_NO_OPTION);
        if (op != JOptionPane.YES_OPTION) return;
        ResultadoRRHH res = aprobar ? RrhhController.aprobarEvaluacion(token, idEvaluacion)
                                    : RrhhController.devolverEvaluacion(token, idEvaluacion);
        if (res.fueExitoso()) {
            dispose();
            if (alResolver != null) alResolver.run();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}

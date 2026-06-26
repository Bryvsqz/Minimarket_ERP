package galax.view.admin;

import galax.controller.CajaController;
import galax.model.entities.Turno;
import galax.util.GalaxTheme;
import galax.util.Validator;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * CierreCajaView - Pantalla del administrador para el cierre y arqueo
 * de caja al final del turno (HU-GALAX-14).
 *
 * Layout:
 *   - Encabezado con título y botón Volver
 *   - Panel izquierdo: resumen del turno abierto (cuando lo hay)
 *       - Hora de apertura, número de ventas, total efectivo y digital
 *       - Campo "Efectivo contado" + observaciones
 *       - Botón "Cerrar caja"
 *   - Panel derecho: histórico de cierres pasados
 *
 * Cubre los 3 escenarios de HU-14:
 *   esc.1 Positivo : cuadre exacto, turno marcado como CERRADO
 *   esc.2 Negativo : diferencia detectada, se guarda con observaciones y marca
 *   esc.3 Fallo    : error de sistema, el turno permanece ABIERTO
 *
 * Atajos: F5 actualizar resumen, F9 ejecutar cierre, Esc cerrar ventana.
 */
public class CierreCajaView extends JFrame {

    private final String token;
    private Turno turnoActivo;

    private JLabel lblTurnoInfo;
    private JLabel lblNumVentas;
    private JLabel lblTotalEfectivo;
    private JLabel lblTotalDigital;
    private JLabel lblTotalGeneral;
    private JLabel lblReembolsosEfec;
    private JLabel lblReembolsosDig;
    private JLabel lblNetoEfectivo;

    private JTextField campoEfectivoContado;
    private JTextArea areaObservaciones;
    private JButton btnCerrar;
    private JLabel labelMensaje;

    private DefaultTableModel modeloHistorico;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public CierreCajaView(String token) {
        this.token = token;

        setTitle("TPS Galax - Cierre y arqueo de caja");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1280, 740);
        setMinimumSize(new Dimension(1180, 660));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirBarraInferior(), BorderLayout.SOUTH);

        registrarAtajos();
        refrescar();
    }

    /**
     * Atajos: F5 refrescar resumen, F9 cerrar caja, Esc salir.
     */
    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();

        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "ref");
        am.put("ref", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { refrescar(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F9, 0), "cerrar");
        am.put("cerrar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { ejecutarCierre(); }
        });
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "salir");
        am.put("salir", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { dispose(); }
        });
    }

    // --------------------------------------------------------------------
    //   Construcción de UI
    // --------------------------------------------------------------------

    private JPanel construirEncabezado() {
        JButton btnVolver = GalaxTheme.botonGhost("← Volver");
        btnVolver.addActionListener(e -> dispose());
        return GalaxTheme.crearHeader("Cierre y arqueo de caja", btnVolver);
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel(new BorderLayout());
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 10, 24));

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
            construirPanelArqueo(), construirPanelHistorico());
        split.setResizeWeight(0.38);
        split.setBorder(null);
        split.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        // Establecer posición del divisor tras que el frame sea visible
        SwingUtilities.invokeLater(() -> split.setDividerLocation(0.38));

        cuerpo.add(split, BorderLayout.CENTER);
        return cuerpo;
    }

    /**
     * Panel izquierdo: arqueo del turno activo.
     */
    private JPanel construirPanelArqueo() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(GalaxTheme.FONDO_PANEL);
        panel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(22, 26, 22, 26)
        ));

        JLabel titulo = GalaxTheme.seccionLabel("Arqueo del turno");
        titulo.setAlignmentX(Component.LEFT_ALIGNMENT);

        lblTurnoInfo = etiquetaInfo("-");
        lblNumVentas = etiquetaInfo("0 ventas");
        lblTotalEfectivo = etiquetaMonto("Efectivo (sistema):", "S/ 0.00");
        lblTotalDigital  = etiquetaMonto("Digital (sistema):",  "S/ 0.00");
        // Líneas adicionales para mostrar el impacto de las devoluciones
        // por reembolso en la caja (en rojo Galax para destacar).
        lblReembolsosEfec = etiquetaMonto("(-) Reembolsos efectivo:", "S/ 0.00");
        lblReembolsosEfec.setForeground(GalaxTheme.ACCION_CRITICA);
        lblReembolsosDig  = etiquetaMonto("(-) Reembolsos digital:",  "S/ 0.00");
        lblReembolsosDig.setForeground(GalaxTheme.ACCION_CRITICA);
        lblNetoEfectivo   = etiquetaMonto("Neto efectivo a cuadrar:", "S/ 0.00");
        lblNetoEfectivo.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblTotalGeneral  = etiquetaMonto("Total turno (neto):",       "S/ 0.00");
        lblTotalGeneral.setFont(new Font("Segoe UI", Font.BOLD, 16));

        JLabel lblContado = new JLabel("Efectivo contado físicamente (S/):");
        lblContado.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblContado.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblContado.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblContado.setBorder(new EmptyBorder(15, 0, 4, 0));

        campoEfectivoContado = new JTextField();
        GalaxTheme.estilizarCampo(campoEfectivoContado);
        campoEfectivoContado.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoEfectivoContado.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel lblObs = new JLabel("Observaciones (opcional):");
        lblObs.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        lblObs.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lblObs.setAlignmentX(Component.LEFT_ALIGNMENT);
        lblObs.setBorder(new EmptyBorder(12, 0, 4, 0));

        areaObservaciones = new JTextArea(4, 30);
        areaObservaciones.setFont(GalaxTheme.FUENTE_BODY);
        areaObservaciones.setLineWrap(true);
        areaObservaciones.setWrapStyleWord(true);
        areaObservaciones.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane scrollObs = new JScrollPane(areaObservaciones);
        scrollObs.setAlignmentX(Component.LEFT_ALIGNMENT);
        scrollObs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
        scrollObs.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));

        btnCerrar = GalaxTheme.botonPrimario("Cerrar caja  ·  F9");
        btnCerrar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnCerrar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        btnCerrar.addActionListener(e -> ejecutarCierre());

        JButton btnRefrescar = GalaxTheme.botonGhost("Actualizar  ·  F5");
        btnRefrescar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnRefrescar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        btnRefrescar.addActionListener(e -> refrescar());

        panel.add(titulo);
        panel.add(Box.createRigidArea(new Dimension(0, 10)));
        panel.add(lblTurnoInfo);
        panel.add(lblNumVentas);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(lblTotalEfectivo);
        panel.add(lblTotalDigital);
        panel.add(Box.createRigidArea(new Dimension(0, 4)));
        panel.add(lblReembolsosEfec);
        panel.add(lblReembolsosDig);
        panel.add(Box.createRigidArea(new Dimension(0, 4)));
        panel.add(lblNetoEfectivo);
        panel.add(lblTotalGeneral);
        panel.add(lblContado);
        panel.add(campoEfectivoContado);
        panel.add(lblObs);
        panel.add(scrollObs);
        panel.add(Box.createRigidArea(new Dimension(0, 14)));
        panel.add(btnRefrescar);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(btnCerrar);
        return panel;
    }

    /**
     * Panel derecho: histórico de cierres realizados.
     */
    private JPanel construirPanelHistorico() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        panel.setBorder(new EmptyBorder(0, 18, 0, 0));

        JLabel titulo = GalaxTheme.seccionLabel("Histórico de cierres");

        modeloHistorico = new DefaultTableModel(
            new Object[]{"#", "Apertura", "Cierre", "Ventas", "Efect. sist.", "Contado", "Dif.", "Estado"}, 0
        ) { @Override public boolean isCellEditable(int r, int c) { return false; } };

        JTable tabla = new JTable(modeloHistorico);
        tabla.setRowHeight(30);
        tabla.setShowGrid(false);
        tabla.setFillsViewportHeight(true);
        tabla.putClientProperty("JTable.alternateRowColor", GalaxTheme.FONDO_ALTERNO);
        JTableHeader h = tabla.getTableHeader();
        h.setPreferredSize(new Dimension(h.getPreferredSize().width, 34));

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.setBorder(BorderFactory.createEmptyBorder());

        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        card.add(scroll, BorderLayout.CENTER);

        panel.add(titulo, BorderLayout.NORTH);
        panel.add(card,   BorderLayout.CENTER);
        return panel;
    }

    private JPanel construirBarraInferior() {
        labelMensaje = GalaxTheme.crearStatusBar(" ");
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(labelMensaje, BorderLayout.CENTER);
        return wrap;
    }

    /**
     * Pequeño helper para crear etiquetas tipo "Total efectivo: S/ 123.45"
     * alineadas a la izquierda.
     */
    private JLabel etiquetaInfo(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel etiquetaMonto(String prefijo, String monto) {
        JLabel l = new JLabel(prefijo + "  " + monto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    // --------------------------------------------------------------------
    //   Lógica
    // --------------------------------------------------------------------

    /**
     * Recarga la información: turno abierto + resumen + histórico.
     */
    private void refrescar() {
        // Histórico
        modeloHistorico.setRowCount(0);
        List<Turno> historico = CajaController.listarHistorico(token);
        // Mostrar primero los más recientes
        historico.sort((a, b) -> Integer.compare(b.getId(), a.getId()));
        for (Turno t : historico) {
            String cierre = t.getFechaCierre() == null ? "-" : t.getFechaCierre().format(FMT);
            modeloHistorico.addRow(new Object[]{
                t.getId(),
                t.getFechaApertura().format(FMT),
                cierre,
                t.getNumeroVentas(),
                String.format("S/ %.2f", t.getTotalEfectivoCalculado()),
                String.format("S/ %.2f", t.getTotalEfectivoContado()),
                String.format("S/ %.2f", t.getDiferencia()),
                t.getEstado()
            });
        }

        // Turno abierto
        turnoActivo = CajaController.obtenerAbierto(token);
        if (turnoActivo == null) {
            lblTurnoInfo.setText("[!] Sin turno abierto actualmente.");
            lblTurnoInfo.setForeground(GalaxTheme.ADVERTENCIA);
            lblNumVentas.setText("Se abrirá automáticamente al primer cobro.");
            lblTotalEfectivo.setText("Efectivo (sistema):  S/ 0.00");
            lblTotalDigital.setText("Digital (sistema):  S/ 0.00");
            lblTotalGeneral.setText("Total turno:  S/ 0.00");
            btnCerrar.setEnabled(false);
            campoEfectivoContado.setEnabled(false);
            areaObservaciones.setEnabled(false);
            return;
        }

        // Resumen del turno actual
        CajaController.ResumenTurno r = CajaController.calcularResumen(turnoActivo.getId());
        lblTurnoInfo.setText("Turno #" + turnoActivo.getId()
            + "  -  abierto el " + turnoActivo.getFechaApertura().format(FMT));
        lblTurnoInfo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        String txtReemb = r.numeroReembolsos > 0
            ? "  /  " + r.numeroReembolsos + " reembolso(s)" : "";
        lblNumVentas.setText(r.numeroVentas + " ventas en el turno" + txtReemb);
        lblTotalEfectivo.setText(String.format("Efectivo (sistema):  S/ %.2f", r.totalEfectivo));
        lblTotalDigital.setText (String.format("Digital (sistema):  S/ %.2f",  r.totalDigital));
        lblReembolsosEfec.setText(String.format("(-) Reembolsos efectivo:  S/ %.2f",
            r.totalReembolsosEfectivo));
        lblReembolsosDig.setText(String.format("(-) Reembolsos digital:  S/ %.2f",
            r.totalReembolsosDigital));
        lblNetoEfectivo.setText(String.format("Neto efectivo a cuadrar:  S/ %.2f",
            r.netoEfectivo));
        lblTotalGeneral.setText(String.format("Total turno (neto):  S/ %.2f", r.netoGeneral));
        btnCerrar.setEnabled(true);
        campoEfectivoContado.setEnabled(true);
        areaObservaciones.setEnabled(true);
    }

    /**
     * Ejecuta el cierre llamando al controlador. Muestra confirmación
     * según haya o no diferencia detectada.
     */
    private void ejecutarCierre() {
        if (turnoActivo == null) {
            mensaje("No hay un turno abierto para cerrar.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        String txt = campoEfectivoContado.getText().trim();
        if (!Validator.esDecimalValido(txt)) {
            mensaje("Ingrese un monto de efectivo válido.", GalaxTheme.ACCION_CRITICA);
            campoEfectivoContado.requestFocusInWindow();
            return;
        }
        double contado = Double.parseDouble(txt);

        int conf = JOptionPane.showConfirmDialog(this,
            "¿Confirma el cierre del turno con S/ " + String.format("%.2f", contado)
            + " contados físicamente?", "Confirmar cierre",
            JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (conf != JOptionPane.YES_OPTION) return;

        CajaController.ResultadoCaja r =
            CajaController.cerrarCaja(token, contado, areaObservaciones.getText().trim());

        if (!r.fueExitoso()) {
            mensaje(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            JOptionPane.showMessageDialog(this, r.getMensaje(),
                "No se pudo cerrar la caja", JOptionPane.WARNING_MESSAGE);
            return;
        }

        Turno cerrado = (Turno) r.getDato();
        // Mostrar resumen final con diferencia (visualmente distinto si hay descuadre)
        boolean conDif = Turno.ESTADO_CON_DIFERENCIA.equals(cerrado.getEstado());
        String titulo = conDif ? "Cierre con diferencia" : "Cierre exacto";
        int tipo = conDif ? JOptionPane.WARNING_MESSAGE : JOptionPane.INFORMATION_MESSAGE;

        String detalle = String.format(
              "Turno #%d cerrado.\n"
            + "\n"
            + "Ventas: %d\n"
            + "Efectivo (sistema):  S/ %.2f\n"
            + "Efectivo (contado):  S/ %.2f\n"
            + "Diferencia:          S/ %.2f\n"
            + "Digital:             S/ %.2f\n"
            + "\nEstado: %s",
            cerrado.getId(), cerrado.getNumeroVentas(),
            cerrado.getTotalEfectivoCalculado(),
            cerrado.getTotalEfectivoContado(),
            cerrado.getDiferencia(),
            cerrado.getTotalDigitalCalculado(),
            cerrado.getEstado());
        JOptionPane.showMessageDialog(this, detalle, titulo, tipo);

        // Limpiar y refrescar
        campoEfectivoContado.setText("");
        areaObservaciones.setText("");
        refrescar();
        mensaje(r.getMensaje(), conDif ? GalaxTheme.ADVERTENCIA : GalaxTheme.EXITO);
    }

    private void mensaje(String t, Color c) {
        String hex = String.format("#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
        labelMensaje.setText("<html><span style='color:" + hex + "; font-size:14px;'>●</span> "
            + (t == null ? "" : t.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;"))
            + "</html>");
        labelMensaje.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
    }
}

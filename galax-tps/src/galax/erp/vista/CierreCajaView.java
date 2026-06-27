package galax.erp.vista;

import galax.erp.controlador.CajaController;
import galax.erp.dominio.Turno;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * CierreCajaView (ERP) — arqueo y cierre de caja reconectado a PostgreSQL.
 * Porta la lógica del TPS CierreCajaView usando CajaController ERP.
 * Atajos: F5 actualizar, F9 cerrar caja, Esc cerrar ventana.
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
    private JTextField campoEfectivo;
    private JTextArea areaObservaciones;
    private JLabel labelMensaje;
    private DefaultTableModel modeloHistorico;

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public CierreCajaView(String token) {
        this.token = token;

        setTitle("GALAX ERP — Cierre de Caja");
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setSize(1100, 680);
        setMinimumSize(new Dimension(960, 580));
        setLocationRelativeTo(null);
        getContentPane().setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);

        JPanel cuerpo = new JPanel(new GridLayout(1, 2, 20, 0));
        cuerpo.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        cuerpo.setBorder(new EmptyBorder(20, 24, 20, 24));
        cuerpo.add(construirPanelArqueo());
        cuerpo.add(construirPanelHistorico());
        add(cuerpo, BorderLayout.CENTER);

        labelMensaje = new JLabel("  F5 Actualizar  ·  F9 Cerrar Caja");
        labelMensaje.setFont(GalaxTheme.FUENTE_CAPTION);
        labelMensaje.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelMensaje.setOpaque(true);
        labelMensaje.setBackground(GalaxTheme.FONDO_PANEL);
        labelMensaje.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(8, 24, 8, 24)));
        add(labelMensaje, BorderLayout.SOUTH);

        registrarAtajos();
        cargarResumen();
        cargarHistorico();
    }

    private JPanel construirEncabezado() {
        JPanel enc = new JPanel(new BorderLayout());
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 28, 14, 28)));
        JLabel titulo = new JLabel("Cierre de Caja");
        titulo.setFont(GalaxTheme.FUENTE_SUBTITULO);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        JButton btnVolver = GalaxTheme.botonGhost("Cerrar (Esc)");
        btnVolver.addActionListener(e -> dispose());
        enc.add(titulo, BorderLayout.WEST);
        enc.add(btnVolver, BorderLayout.EAST);
        return enc;
    }

    private JPanel construirPanelArqueo() {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(20, 22, 20, 22)));

        lblTurnoInfo    = kpiLabel("—");
        lblNumVentas    = kpiLabel("—");
        lblTotalEfectivo = kpiLabel("—");
        lblTotalDigital  = kpiLabel("—");
        lblTotalGeneral  = kpiLabel("—");
        lblReembolsosEfec = kpiLabel("—");
        lblReembolsosDig  = kpiLabel("—");
        lblNetoEfectivo   = kpiLabel("—");

        p.add(filaKpi("Turno ID:", lblTurnoInfo));
        p.add(filaKpi("Ventas cobradas:", lblNumVentas));
        p.add(new JSeparator());
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(filaKpi("Total efectivo bruto:", lblTotalEfectivo));
        p.add(filaKpi("Total digital bruto:", lblTotalDigital));
        p.add(filaKpi("Reembolsos efectivo:", lblReembolsosEfec));
        p.add(filaKpi("Reembolsos digital:", lblReembolsosDig));
        p.add(new JSeparator());
        p.add(Box.createRigidArea(new Dimension(0, 8)));
        p.add(filaKpi("NETO efectivo esperado:", lblNetoEfectivo));
        p.add(filaKpi("Total general neto:", lblTotalGeneral));
        p.add(Box.createRigidArea(new Dimension(0, 20)));

        JLabel lEfec = new JLabel("Efectivo contado en caja (S/):");
        lEfec.setFont(GalaxTheme.FUENTE_BODY);
        lEfec.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lEfec.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lEfec);
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        campoEfectivo = new JTextField();
        GalaxTheme.estilizarCampo(campoEfectivo);
        campoEfectivo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        campoEfectivo.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(campoEfectivo);
        p.add(Box.createRigidArea(new Dimension(0, 12)));

        JLabel lObs = new JLabel("Observaciones:");
        lObs.setFont(GalaxTheme.FUENTE_BODY);
        lObs.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        lObs.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(lObs);
        p.add(Box.createRigidArea(new Dimension(0, 6)));
        areaObservaciones = new JTextArea(3, 20);
        areaObservaciones.setFont(GalaxTheme.FUENTE_BODY);
        areaObservaciones.setLineWrap(true);
        areaObservaciones.setWrapStyleWord(true);
        JScrollPane scrollObs = new JScrollPane(areaObservaciones);
        scrollObs.setAlignmentX(Component.LEFT_ALIGNMENT);
        scrollObs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 80));
        p.add(scrollObs);
        p.add(Box.createRigidArea(new Dimension(0, 16)));

        JButton btnCerrar = GalaxTheme.botonPrimario("F9  Cerrar Caja");
        btnCerrar.setAlignmentX(Component.LEFT_ALIGNMENT);
        btnCerrar.addActionListener(e -> ejecutarCierre());
        p.add(btnCerrar);

        return p;
    }

    private JPanel construirPanelHistorico() {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)));

        JLabel tit = new JLabel("Historial de cierres");
        tit.setFont(GalaxTheme.FUENTE_SUBTITULO);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        p.add(tit, BorderLayout.NORTH);

        modeloHistorico = new DefaultTableModel(
            new Object[]{"ID", "Apertura", "Cierre", "Neto Efec.", "Neto Dig.", "Ventas", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloHistorico);
        tabla.setFont(GalaxTheme.FUENTE_BODY);
        tabla.setRowHeight(30);
        tabla.setBackground(GalaxTheme.FONDO_PANEL);
        tabla.getTableHeader().setBackground(GalaxTheme.FONDO_ALTERNO);
        tabla.getTableHeader().setFont(GalaxTheme.FUENTE_CAPTION);
        p.add(new JScrollPane(tabla), BorderLayout.CENTER);

        JButton btnRefrescar = GalaxTheme.botonSecundario("F5  Actualizar");
        btnRefrescar.addActionListener(e -> { cargarResumen(); cargarHistorico(); });
        p.add(btnRefrescar, BorderLayout.SOUTH);
        return p;
    }

    private void cargarResumen() {
        turnoActivo = CajaController.obtenerTurnoAbierto(token);
        if (turnoActivo == null) {
            lblTurnoInfo.setText("Sin turno abierto");
            for (JLabel l : new JLabel[]{lblNumVentas, lblTotalEfectivo, lblTotalDigital,
                lblTotalGeneral, lblReembolsosEfec, lblReembolsosDig, lblNetoEfectivo})
                l.setText("—");
            return;
        }
        CajaController.ResumenTurno r = CajaController.calcularResumen(turnoActivo.getId());
        lblTurnoInfo.setText("#" + turnoActivo.getId()
            + "  Apertura: " + turnoActivo.getFechaApertura().format(FMT));
        lblNumVentas.setText(String.valueOf(r.numeroVentas));
        lblTotalEfectivo.setText(String.format("S/ %.2f", r.totalEfectivo));
        lblTotalDigital.setText(String.format("S/ %.2f", r.totalDigital));
        lblReembolsosEfec.setText(String.format("S/ %.2f", r.totalReembolsosEfectivo));
        lblReembolsosDig.setText(String.format("S/ %.2f", r.totalReembolsosDigital));
        lblNetoEfectivo.setText(String.format("S/ %.2f", r.netoEfectivo));
        lblTotalGeneral.setText(String.format("S/ %.2f", r.netoGeneral));
    }

    private void cargarHistorico() {
        modeloHistorico.setRowCount(0);
        List<Turno> lista = CajaController.listarHistorico(token);
        for (Turno t : lista) {
            modeloHistorico.addRow(new Object[]{
                t.getId(),
                t.getFechaApertura().format(FMT),
                t.getFechaCierre() != null ? t.getFechaCierre().format(FMT) : "—",
                t.getTotalEfectivoCalc() != null ? String.format("S/ %.2f", t.getTotalEfectivoCalc()) : "—",
                t.getTotalDigitalCalc() != null ? String.format("S/ %.2f", t.getTotalDigitalCalc()) : "—",
                t.getNumVentas(),
                t.getEstado()
            });
        }
    }

    private void ejecutarCierre() {
        if (turnoActivo == null) {
            labelMensaje.setText("  ✗  No hay un turno abierto para cerrar.");
            labelMensaje.setForeground(new Color(0xC62828));
            return;
        }
        String efecStr = campoEfectivo.getText().trim();
        if (efecStr.isEmpty()) {
            labelMensaje.setText("  ✗  Ingrese el efectivo contado.");
            labelMensaje.setForeground(new Color(0xC62828));
            return;
        }
        BigDecimal efectivo;
        try { efectivo = new BigDecimal(efecStr.replace(",", ".")); }
        catch (NumberFormatException ex) {
            labelMensaje.setText("  ✗  Monto no válido.");
            labelMensaje.setForeground(new Color(0xC62828));
            return;
        }
        int confirm = JOptionPane.showConfirmDialog(this,
            "¿Confirma el cierre de caja con S/ " + String.format("%.2f", efectivo) + " contados?",
            "Confirmar cierre", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) return;

        CajaController.ResultadoCaja r = CajaController.cerrarCaja(token, efectivo, areaObservaciones.getText());
        if (r.fueExitoso()) {
            labelMensaje.setText("  ✓  " + r.getMensaje());
            labelMensaje.setForeground(new Color(0x2E7D32));
            cargarResumen();
            cargarHistorico();
        } else {
            labelMensaje.setText("  ✗  " + r.getMensaje());
            labelMensaje.setForeground(new Color(0xC62828));
        }
    }

    private void registrarAtajos() {
        JRootPane rp = getRootPane();
        InputMap im = rp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = rp.getActionMap();
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), "refrescar");
        am.put("refrescar", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) { cargarResumen(); cargarHistorico(); }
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

    private JPanel filaKpi(String etiqueta, JLabel valor) {
        JPanel row = new JPanel(new BorderLayout());
        row.setOpaque(false);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(GalaxTheme.FUENTE_CAPTION);
        lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        row.add(lbl, BorderLayout.WEST);
        row.add(valor, BorderLayout.EAST);
        return row;
    }

    private JLabel kpiLabel(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        return l;
    }
}

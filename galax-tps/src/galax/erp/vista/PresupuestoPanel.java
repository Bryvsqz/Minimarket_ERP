package galax.erp.vista;

import galax.erp.controlador.FinanzasController;
import galax.erp.controlador.FinanzasController.LineaPresupuesto;
import galax.erp.controlador.FinanzasController.ResultadoFinanzas;
import galax.erp.dominio.Gasto;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PresupuestoPanel — pestaña "Presupuesto" del módulo Finanzas (Could RF-FIN-04),
 * espejo de galax_presupuesto_ejecucion.html. Panel in-shell (antes tab interno
 * del JFrame FinanzasView): presupuesto vs. gasto ejecutado por categoría, con
 * alerta cuando alguna se excede o está por superar. Definirlo es EXCLUSIVO del
 * Gerente (diálogo modal).
 */
public class PresupuestoPanel extends JPanel {

    private final String token;
    private final boolean esGerente;

    private DefaultTableModel modeloPresupuesto;
    private JPanel panelAlerta;
    private JLabel lblAlertaTexto;
    private PeriodoSelector selector;

    public PresupuestoPanel(String token) {
        this.token     = token;
        this.esGerente = GestorSesion.getUsuario(token) != null
                      && GestorSesion.getUsuario(token).esGerente();

        setLayout(new BorderLayout(0, 12));
        setBackground(GalaxTheme.FONDO_PRINCIPAL);
        setBorder(new EmptyBorder(4, 2, 2, 2));

        add(construirNorte(), BorderLayout.NORTH);
        add(construirTabla(), BorderLayout.CENTER);

        refrescar(selector.periodo());
    }

    private JComponent construirNorte() {
        JPanel norte = new JPanel(new BorderLayout(0, 8));
        norte.setOpaque(false);

        // Alerta (visible solo si alguna categoría se excede / está por superar)
        panelAlerta = new JPanel(new BorderLayout(8, 0));
        panelAlerta.setBackground(new Color(251, 237, 237));
        panelAlerta.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(233, 183, 183), 1, true),
            new EmptyBorder(10, 12, 10, 12)));
        lblAlertaTexto = new JLabel();
        lblAlertaTexto.setFont(GalaxTheme.FUENTE_BODY);
        lblAlertaTexto.setForeground(GalaxTheme.ACCION_PRIMARIA);
        panelAlerta.add(lblAlertaTexto, BorderLayout.CENTER);
        panelAlerta.setVisible(false);
        norte.add(panelAlerta, BorderLayout.NORTH);

        JPanel barra = new JPanel(new BorderLayout());
        barra.setOpaque(false);
        JLabel titulo = new JLabel("Presupuesto vs. ejecución");
        titulo.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        titulo.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        barra.add(titulo, BorderLayout.WEST);

        JPanel der = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        der.setOpaque(false);
        selector = new PeriodoSelector(this::refrescar);
        der.add(selector);
        if (esGerente) {
            JButton btnDef = GalaxTheme.botonPrimario("Definir presupuesto");
            btnDef.addActionListener(e -> abrirDialogoPresupuesto());
            der.add(btnDef);
        }
        barra.add(der, BorderLayout.EAST);
        norte.add(barra, BorderLayout.SOUTH);
        return norte;
    }

    private JComponent construirTabla() {
        modeloPresupuesto = new DefaultTableModel(
            new String[]{"Categoría", "Presupuestado (S/)", "Ejecutado (S/)", "Desviación (S/)", "% Avance", "Estado"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabla = new JTable(modeloPresupuesto);
        Componentes.estilizarTabla(tabla);
        int[] anchos = {140, 140, 140, 130, 90, 110};
        for (int i = 0; i < anchos.length; i++)
            tabla.getColumnModel().getColumn(i).setPreferredWidth(anchos[i]);
        for (int i = 1; i <= 4; i++) {
            javax.swing.table.DefaultTableCellRenderer der = new javax.swing.table.DefaultTableCellRenderer();
            der.setHorizontalAlignment(SwingConstants.RIGHT);
            tabla.getColumnModel().getColumn(i).setCellRenderer(der);
        }
        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        return sp;
    }

    // ── Datos ────────────────────────────────────────────────────────────────

    private void refrescar(String periodo) {
        SwingWorker<List<LineaPresupuesto>, Void> worker = new SwingWorker<>() {
            @Override protected List<LineaPresupuesto> doInBackground() {
                return FinanzasController.obtenerPresupuesto(token, periodo);
            }
            @Override protected void done() {
                try { pintar(get()); } catch (Exception ignored) { }
            }
        };
        worker.execute();
    }

    private void pintar(List<LineaPresupuesto> lineas) {
        modeloPresupuesto.setRowCount(0);
        List<String> alertas = new ArrayList<>();
        for (LineaPresupuesto l : lineas) {
            BigDecimal desv = l.desviacion();
            String desStr = (desv.signum() >= 0 ? "+" : "") + Fmt.dec(desv);
            modeloPresupuesto.addRow(new Object[]{
                l.categoria,
                Fmt.dec(l.presupuestado),
                Fmt.dec(l.ejecutado),
                desStr,
                l.pctAvance() + "%",
                l.estado()
            });
            if ("Excedido".equals(l.estado()))
                alertas.add(l.categoria + " superó su presupuesto (+" + desv.abs().toPlainString() + ")");
            else if ("Por superar".equals(l.estado()))
                alertas.add(l.categoria + " está por superar su presupuesto (" + l.pctAvance() + "%)");
        }

        if (!alertas.isEmpty()) {
            lblAlertaTexto.setText("<html><b>" + String.join("</b> · <b>", alertas) + "</b> en este período.</html>");
            panelAlerta.setVisible(true);
        } else {
            panelAlerta.setVisible(false);
        }
    }

    // ── Diálogo — Definir presupuesto (solo Gerente, RF-FIN-04) ──────────────

    private void abrirDialogoPresupuesto() {
        String periodo = selector.periodo();
        Window owner = SwingUtilities.getWindowAncestor(this);

        JDialog dlg = new JDialog(owner, "Definir presupuesto — " + periodo,
            Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(480, 400);
        dlg.setLocationRelativeTo(owner);
        dlg.getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        dlg.setLayout(new BorderLayout());

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        dlg.add(acento, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(GalaxTheme.FONDO_PANEL);
        form.setBorder(new EmptyBorder(14, 18, 10, 18));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.weightx = 1;

        // Presupuestos existentes del período como valores iniciales
        List<LineaPresupuesto> existentes = FinanzasController.obtenerPresupuesto(token, periodo);
        Map<String, BigDecimal> mapPres = new HashMap<>();
        for (LineaPresupuesto l : existentes) mapPres.put(l.categoria, l.presupuestado);

        JTextField[] campos = new JTextField[Gasto.CATEGORIAS.length];
        gbc.gridx = 0; gbc.gridy = 0; gbc.gridwidth = 2;
        JLabel titForm = new JLabel("Monto presupuestado por categoría (S/) — " + periodo);
        titForm.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        form.add(titForm, gbc);

        for (int i = 0; i < Gasto.CATEGORIAS.length; i++) {
            String cat = Gasto.CATEGORIAS[i];
            gbc.gridy = i * 2 + 1; gbc.gridwidth = 1; gbc.gridx = 0;
            JLabel lbl = new JLabel(cat);
            lbl.setFont(GalaxTheme.FUENTE_CAPTION);
            lbl.setForeground(new Color(73, 80, 87));
            form.add(lbl, gbc);
            gbc.gridy = i * 2 + 2;
            JTextField tf = new JTextField();
            GalaxTheme.estilizarCampo(tf);
            BigDecimal val = mapPres.getOrDefault(cat, BigDecimal.ZERO);
            tf.setText(val.signum() > 0 ? val.setScale(2, RoundingMode.HALF_UP).toPlainString() : "");
            tf.setToolTipText("Monto presupuestado para " + cat);
            form.add(tf, gbc);
            campos[i] = tf;
        }

        JScrollPane spForm = new JScrollPane(form);
        spForm.setBorder(null);
        dlg.add(spForm, BorderLayout.CENTER);

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 10));
        botones.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        botones.setBorder(new MatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancel = GalaxTheme.botonSecundario("Cancelar");
        JButton btnGuardar = GalaxTheme.botonPrimario("Guardar presupuesto");

        btnCancel.addActionListener(e -> dlg.dispose());
        btnGuardar.addActionListener(e -> {
            boolean hayError = false;
            for (int i = 0; i < Gasto.CATEGORIAS.length; i++) {
                String texto = campos[i].getText().trim();
                if (texto.isEmpty()) continue;
                try {
                    BigDecimal monto = new BigDecimal(texto.replace(",", "."));
                    ResultadoFinanzas res = FinanzasController.definirPresupuesto(
                        token, periodo, Gasto.CATEGORIAS[i], monto);
                    if (!res.fueExitoso()) {
                        JOptionPane.showMessageDialog(dlg, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
                        hayError = true;
                        break;
                    }
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(dlg, "Monto inválido en " + Gasto.CATEGORIAS[i] + ".",
                        "Error", JOptionPane.ERROR_MESSAGE);
                    hayError = true;
                    break;
                }
            }
            if (!hayError) {
                dlg.dispose();
                JOptionPane.showMessageDialog(this, "Presupuesto actualizado correctamente.",
                    "Presupuesto guardado", JOptionPane.INFORMATION_MESSAGE);
                refrescar(periodo);
            }
        });

        botones.add(btnCancel);
        botones.add(btnGuardar);
        dlg.add(botones, BorderLayout.SOUTH);
        dlg.setVisible(true);
    }
}

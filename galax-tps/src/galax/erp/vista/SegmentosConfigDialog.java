package galax.erp.vista;

import galax.erp.controlador.SegmentoController;
import galax.erp.controlador.SegmentoController.Config;
import galax.erp.dominio.Cliente;
import galax.erp.dominio.Segmento;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;

/**
 * SegmentosConfigDialog — configuración de segmentos de clientes (RF-VEN-03),
 * espejo de galax_segmentos_config.html (subpantalla de Clientes). El Gerente define
 * la ventana de evaluación (días) y los umbrales de Preferente/Recurrente; Nuevo es el
 * caso por defecto. Al guardar, el sistema reclasifica a todos los clientes.
 */
public class SegmentosConfigDialog extends JDialog {

    private final String token;
    private final Runnable alCambiar;

    private Config config;
    private Segmento segPreferente;
    private Segmento segRecurrente;

    private JTextField txtDias;
    private JTextField txtPrefCompras, txtPrefMonto;
    private JTextField txtRecCompras, txtRecMonto;
    private JLabel lblEstado;

    public SegmentosConfigDialog(Window owner, String token, Runnable alCambiar) {
        super(owner, "Configuración de segmentos", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.alCambiar = alCambiar;

        setSize(620, 540);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        construir();
        cargar();
    }

    private void construir() {
        setLayout(new BorderLayout());
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        add(acento, BorderLayout.NORTH);

        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(GalaxTheme.FONDO_PANEL);
        card.setBorder(new EmptyBorder(16, 18, 16, 18));

        card.add(seccion("PERÍODO DE EVALUACIÓN"));
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        txtDias = campoNum(4);
        card.add(fila(texto("Considerar las compras de los últimos"), txtDias, texto("días.")));
        card.add(Box.createRigidArea(new Dimension(0, 14)));
        card.add(separador());
        card.add(Box.createRigidArea(new Dimension(0, 14)));

        card.add(seccion("REGLAS DE SEGMENTO  (se evalúan de mayor a menor)"));
        card.add(Box.createRigidArea(new Dimension(0, 12)));

        txtPrefCompras = campoNum(4); txtPrefMonto = campoNum(6);
        card.add(reglaEditable(Cliente.SEG_PREFERENTE, txtPrefCompras, txtPrefMonto));
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        txtRecCompras = campoNum(4); txtRecMonto = campoNum(6);
        card.add(reglaEditable(Cliente.SEG_RECURRENTE, txtRecCompras, txtRecMonto));
        card.add(Box.createRigidArea(new Dimension(0, 10)));
        card.add(reglaNuevo());
        card.add(Box.createRigidArea(new Dimension(0, 14)));

        JTextArea nota = new JTextArea("Al guardar, el sistema reclasifica a todos los clientes "
            + "aplicando estas reglas dentro de la ventana definida; un cambio de regla no es retroactivo "
            + "a ventas anteriores.");
        nota.setLineWrap(true); nota.setWrapStyleWord(true);
        nota.setEditable(false); nota.setFocusable(false); nota.setOpaque(false);
        nota.setRows(2);
        nota.setFont(GalaxTheme.FUENTE_CAPTION);
        nota.setForeground(new Color(0x85, 0x4F, 0x0B));
        JPanel notaWrap = new JPanel(new BorderLayout());
        notaWrap.setBackground(new Color(0xFB, 0xF1, 0xDF));
        notaWrap.setBorder(new EmptyBorder(10, 12, 10, 12));
        notaWrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        notaWrap.setAlignmentX(Component.LEFT_ALIGNMENT);
        notaWrap.add(nota, BorderLayout.CENTER);
        card.add(notaWrap);

        add(card, BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));
        lblEstado = new JLabel(" ");
        lblEstado.setFont(GalaxTheme.FUENTE_CAPTION);
        lblEstado.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        JButton descartar = GalaxTheme.botonSecundario("Descartar");
        descartar.addActionListener(e -> cargar());
        JButton guardar = GalaxTheme.botonPrimario("Guardar cambios");
        guardar.addActionListener(e -> guardar());
        pie.add(lblEstado);
        pie.add(descartar);
        pie.add(guardar);
        return pie;
    }

    // ── Lógica ───────────────────────────────────────────────────────────────
    private void cargar() {
        config = SegmentoController.obtener(token);
        segPreferente = buscar(Cliente.SEG_PREFERENTE);
        segRecurrente = buscar(Cliente.SEG_RECURRENTE);
        txtDias.setText(String.valueOf(config.periodoDias));
        if (segPreferente != null) {
            txtPrefCompras.setText(String.valueOf(segPreferente.getMinCompras()));
            txtPrefMonto.setText(entero(segPreferente.getMinMonto()));
        }
        if (segRecurrente != null) {
            txtRecCompras.setText(String.valueOf(segRecurrente.getMinCompras()));
            txtRecMonto.setText(entero(segRecurrente.getMinMonto()));
        }
        if (lblEstado != null) lblEstado.setText(" ");
    }

    private void guardar() {
        if (segPreferente == null || segRecurrente == null) {
            mostrar("No se cargaron las reglas.", GalaxTheme.ACCION_CRITICA);
            return;
        }
        try {
            int dias = Integer.parseInt(txtDias.getText().trim());
            segPreferente.setMinCompras(Integer.parseInt(txtPrefCompras.getText().trim()));
            segPreferente.setMinMonto(new BigDecimal(txtPrefMonto.getText().trim()));
            segRecurrente.setMinCompras(Integer.parseInt(txtRecCompras.getText().trim()));
            segRecurrente.setMinMonto(new BigDecimal(txtRecMonto.getText().trim()));

            SegmentoController.Resultado r = SegmentoController.guardar(token, dias, config.segmentos);
            if (r.fueExitoso()) {
                mostrar(r.getMensaje(), GalaxTheme.EXITO);
                if (alCambiar != null) alCambiar.run();
            } else {
                mostrar(r.getMensaje(), GalaxTheme.ACCION_CRITICA);
            }
        } catch (NumberFormatException ex) {
            mostrar("Revise que los valores sean numéricos.", GalaxTheme.ACCION_CRITICA);
        } catch (IllegalArgumentException ex) {
            mostrar(ex.getMessage(), GalaxTheme.ACCION_CRITICA);
        }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────
    private JComponent reglaEditable(String seg, JTextField fCompras, JTextField fMonto) {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        fila.add(badge(seg));
        fila.add(texto("≥"));
        fila.add(fCompras);
        fila.add(texto("compras   o   ≥ S/"));
        fila.add(fMonto);
        fila.add(texto("acumulado"));
        return fila;
    }

    private JComponent reglaNuevo() {
        JPanel fila = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        fila.setOpaque(false);
        fila.setAlignmentX(Component.LEFT_ALIGNMENT);
        fila.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        fila.add(badge(Cliente.SEG_NUEVO));
        JLabel l = texto("Caso por defecto: clientes que no alcanzan los umbrales anteriores.");
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        fila.add(l);
        return fila;
    }

    private JLabel badge(String seg) {
        Color[] c = ClienteFichaDialog.coloresSegmento(seg);
        JLabel pill = galax.erp.vista.componentes.Componentes.pill(ClienteFichaDialog.capital(seg), c[0], c[1]);
        pill.setPreferredSize(new Dimension(84, 22));
        pill.setHorizontalAlignment(SwingConstants.CENTER);
        return pill;
    }

    private Segmento buscar(String nombre) {
        if (config == null) return null;
        for (Segmento s : config.segmentos) if (nombre.equals(s.getNombre())) return s;
        return null;
    }

    private JLabel seccion(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_CAPTION);
        l.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private JLabel texto(String t) {
        JLabel l = new JLabel(t);
        l.setFont(GalaxTheme.FUENTE_BODY);
        l.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        l.setBorder(new EmptyBorder(0, 0, 0, 2)); // evita el recorte del último glifo
        return l;
    }

    private JTextField campoNum(int cols) {
        JTextField f = new JTextField(cols);
        GalaxTheme.estilizarCampo(f);
        f.setMaximumSize(new Dimension(80, 32));
        return f;
    }

    private JComponent fila(JComponent... comps) {
        JPanel f = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        f.setOpaque(false);
        f.setAlignmentX(Component.LEFT_ALIGNMENT);
        f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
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

    private void mostrar(String msg, Color color) {
        galax.erp.vista.componentes.Componentes.mensaje(lblEstado,
            color == GalaxTheme.EXITO ? "check" : "x", msg, color);
    }

    private static String entero(BigDecimal v) {
        return v == null ? "0" : v.stripTrailingZeros().toPlainString();
    }
}

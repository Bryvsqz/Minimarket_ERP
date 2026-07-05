package galax.erp.vista;

import galax.erp.controlador.ClienteController;
import galax.erp.controlador.ClienteController.CompraConPuntos;
import galax.erp.controlador.ClienteController.FichaCRM;
import galax.erp.dominio.Cliente;
import galax.erp.dominio.Usuario;
import galax.erp.seguridad.GestorSesion;
import galax.erp.vista.componentes.Componentes;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/**
 * ClienteFichaDialog — ficha CRM de un cliente en VENTANA NUEVA (modal).
 * Espejo de galax_cliente_ficha_crm.html: datos + métricas (puntos, acumulado,
 * compras, ticket promedio) + historial de últimas compras con puntos ganados.
 * El botón Editar (solo Administrador) reusa el flujo de edición de cliente.
 */
public class ClienteFichaDialog extends JDialog {

    private static final DateTimeFormatter F_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter F_DESDE = DateTimeFormatter.ofPattern("MM/yyyy");

    private final String token;
    private final int idCliente;
    private final boolean esAdmin;
    private final Runnable alCambiar;

    public ClienteFichaDialog(Window owner, String token, int idCliente, Runnable alCambiar) {
        super(owner, "Ficha del cliente", ModalityType.APPLICATION_MODAL);
        this.token = token;
        this.idCliente = idCliente;
        this.esAdmin = GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR);
        this.alCambiar = alCambiar;

        setSize(560, 540);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        construir();
    }

    private void construir() {
        getContentPane().removeAll();
        setLayout(new BorderLayout());

        FichaCRM ficha = ClienteController.fichaCRM(token, idCliente);
        if (ficha == null) {
            JLabel err = new JLabel("No se pudo cargar la ficha del cliente.", SwingConstants.CENTER);
            err.setFont(GalaxTheme.FUENTE_BODY);
            err.setBorder(new EmptyBorder(40, 20, 40, 20));
            add(err, BorderLayout.CENTER);
            return;
        }

        // Acento superior burgundy (espejo del mockup)
        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));
        add(acento, BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout());
        centro.setBackground(GalaxTheme.FONDO_PANEL);
        centro.add(construirCabecera(ficha.cliente), BorderLayout.NORTH);
        centro.add(construirCuerpo(ficha), BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        add(construirPie(), BorderLayout.SOUTH);
        revalidate();
        repaint();
    }

    private JPanel construirCabecera(Cliente c) {
        JPanel enc = new JPanel(new BorderLayout(12, 0));
        enc.setBackground(GalaxTheme.FONDO_PANEL);
        enc.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(14, 18, 14, 18)));

        JLabel avatar = new JLabel(iniciales(c.getNombresApellidos()), SwingConstants.CENTER) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(new Color(0xF8, 0xE6, 0xE6));
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        avatar.setPreferredSize(new Dimension(40, 40));
        avatar.setForeground(GalaxTheme.ACCION_PRIMARIA);
        avatar.setFont(GalaxTheme.FUENTE_BODY_BOLD);

        JPanel datos = new JPanel();
        datos.setLayout(new BoxLayout(datos, BoxLayout.Y_AXIS));
        datos.setOpaque(false);

        JPanel filaNombre = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filaNombre.setOpaque(false);
        JLabel nombre = new JLabel(c.getNombresApellidos());
        nombre.setFont(new Font("Segoe UI", Font.BOLD, 15));
        nombre.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        filaNombre.add(nombre);
        filaNombre.add(badgeSegmento(c.getSegmento()));
        filaNombre.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel("DNI " + (c.getDni() == null ? "—" : c.getDni())
            + "  ·  cliente desde " + c.getFechaRegistro().format(F_DESDE));
        sub.setFont(GalaxTheme.FUENTE_CAPTION);
        sub.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        datos.add(filaNombre);
        datos.add(Box.createRigidArea(new Dimension(0, 2)));
        datos.add(sub);

        enc.add(avatar, BorderLayout.WEST);
        enc.add(datos, BorderLayout.CENTER);
        return enc;
    }

    private JComponent construirCuerpo(FichaCRM ficha) {
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(15, 18, 8, 18));

        JPanel metricas = new JPanel(new GridLayout(1, 4, 10, 0));
        metricas.setOpaque(false);
        metricas.add(tarjeta("Puntos", Fmt.entero(ficha.cliente.getSaldoPuntos()),
            new Color(0xFB, 0xF1, 0xDF), new Color(0xE8, 0xCF, 0x9A), new Color(0x85, 0x4F, 0x0B)));
        metricas.add(tarjeta("Acumulado", "S/ " + Fmt.entero(ficha.totalAcumulado.longValue()),
            GalaxTheme.FONDO_PRINCIPAL, GalaxTheme.BORDE_SUTIL, GalaxTheme.TEXTO_PRINCIPAL));
        metricas.add(tarjeta("Compras", String.valueOf(ficha.numCompras),
            GalaxTheme.FONDO_PRINCIPAL, GalaxTheme.BORDE_SUTIL, GalaxTheme.TEXTO_PRINCIPAL));
        metricas.add(tarjeta("Ticket prom.", "S/ " + Fmt.dec(ficha.ticketPromedio),
            GalaxTheme.FONDO_PRINCIPAL, GalaxTheme.BORDE_SUTIL, GalaxTheme.TEXTO_PRINCIPAL));
        metricas.setAlignmentX(Component.LEFT_ALIGNMENT);
        metricas.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        cuerpo.add(metricas);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 14)));

        JLabel tit = new JLabel("Últimas compras");
        tit.setFont(GalaxTheme.FUENTE_BODY_BOLD);
        tit.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        tit.setAlignmentX(Component.LEFT_ALIGNMENT);
        cuerpo.add(tit);
        cuerpo.add(Box.createRigidArea(new Dimension(0, 8)));

        DefaultTableModel modelo = new DefaultTableModel(
            new Object[]{"Fecha", "Ticket", "Método", "Monto", "Pts"}, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        for (CompraConPuntos cp : ficha.compras) {
            modelo.addRow(new Object[]{
                cp.fecha.format(F_FECHA),
                cp.correlativo == null ? "—" : cp.correlativo,
                metodoBonito(cp.metodoPago),
                "S/ " + Fmt.dec(cp.monto),
                "+" + cp.puntos});
        }
        JTable tabla = new JTable(modelo);
        Componentes.estilizarTabla(tabla);
        tabla.setRowHeight(28);
        tabla.getColumnModel().getColumn(3).setCellRenderer(alineado(SwingConstants.RIGHT, null));
        tabla.getColumnModel().getColumn(4).setCellRenderer(alineado(SwingConstants.RIGHT, GalaxTheme.EXITO));

        JScrollPane sp = new JScrollPane(tabla);
        sp.setBorder(BorderFactory.createLineBorder(GalaxTheme.BORDE, 1, true));
        sp.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (ficha.compras.isEmpty()) {
            JLabel vacio = new JLabel("Sin compras registradas.");
            vacio.setFont(GalaxTheme.FUENTE_CAPTION);
            vacio.setForeground(GalaxTheme.TEXTO_TERCIARIO);
            vacio.setAlignmentX(Component.LEFT_ALIGNMENT);
            cuerpo.add(vacio);
        } else {
            cuerpo.add(sp);
        }
        return cuerpo;
    }

    private JPanel construirPie() {
        JPanel pie = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        pie.setBackground(GalaxTheme.FONDO_PRINCIPAL);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(10, 18, 10, 18)));

        JButton aceptar = GalaxTheme.botonSecundario("Aceptar");
        aceptar.addActionListener(e -> dispose());
        pie.add(aceptar);

        if (esAdmin) {
            JButton editar = GalaxTheme.botonPrimario("Editar");
            editar.addActionListener(e -> editar());
            pie.add(editar);
        }
        return pie;
    }

    // ── Edición (reusa ClienteController) ─────────────────────────────────────
    private void editar() {
        FichaCRM ficha = ClienteController.fichaCRM(token, idCliente);
        if (ficha == null) return;
        Cliente c = ficha.cliente;

        JTextField fDni = new JTextField(c.getDni() == null ? "" : c.getDni());
        JTextField fNombre = new JTextField(c.getNombresApellidos());
        GalaxTheme.estilizarCampo(fDni);
        GalaxTheme.estilizarCampo(fNombre);

        // El segmento NO se edita a mano: lo clasifica el sistema según las reglas
        // del Gerente (RF-VEN-03). Aquí solo se corrigen datos de identidad.
        JPanel form = new JPanel(new GridLayout(4, 1, 6, 6));
        form.add(new JLabel("DNI:")); form.add(fDni);
        form.add(new JLabel("Nombre:")); form.add(fNombre);
        int res = JOptionPane.showConfirmDialog(this, form, "Editar cliente",
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (res != JOptionPane.OK_OPTION) return;

        ClienteController.ResultadoCliente r = ClienteController.actualizar(
            token, idCliente, fDni.getText().trim(), fNombre.getText().trim(), null);
        if (r.fueExitoso()) {
            construir(); // recargar la ficha
            if (alCambiar != null) alCambiar.run();
        } else {
            JOptionPane.showMessageDialog(this, r.getMensaje(), "Editar cliente", JOptionPane.WARNING_MESSAGE);
        }
    }

    // ── Helpers de UI ────────────────────────────────────────────────────────
    private JPanel tarjeta(String titulo, String valor, Color bg, Color borde, Color fgValor) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(bg);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(borde, 1, true),
            new EmptyBorder(8, 10, 8, 10)));
        JLabel t = new JLabel(titulo);
        t.setFont(GalaxTheme.FUENTE_CAPTION);
        t.setForeground(bg.equals(GalaxTheme.FONDO_PRINCIPAL) ? GalaxTheme.TEXTO_SECUNDARIO : new Color(0x9A, 0x6A, 0x1B));
        JLabel v = new JLabel(valor);
        v.setFont(new Font("Segoe UI", Font.BOLD, 17));
        v.setForeground(fgValor);
        p.add(t, BorderLayout.NORTH);
        p.add(v, BorderLayout.SOUTH);
        return p;
    }

    private JLabel badgeSegmento(String seg) {
        Color[] cols = coloresSegmento(seg);
        return Componentes.pill(capital(seg), cols[0], cols[1]);
    }

    static Color[] coloresSegmento(String seg) {
        switch (seg) {
            case Cliente.SEG_PREFERENTE: return new Color[]{new Color(0x9B,0x2C,0x2C), new Color(0xF8,0xE6,0xE6)};
            case Cliente.SEG_RECURRENTE: return new Color[]{new Color(0x1B,0x6C,0xA8), new Color(0xE8,0xF1,0xF8)};
            default:                     return new Color[]{new Color(0x6C,0x75,0x7D), new Color(0xF1,0xF2,0xF4)};
        }
    }

    private javax.swing.table.DefaultTableCellRenderer alineado(int align, Color fg) {
        javax.swing.table.DefaultTableCellRenderer r = new javax.swing.table.DefaultTableCellRenderer();
        r.setHorizontalAlignment(align);
        if (fg != null) r.setForeground(fg);
        return r;
    }

    private static String iniciales(String nombre) {
        String[] partes = nombre.trim().split("\\s+");
        String a = partes.length > 0 && !partes[0].isEmpty() ? partes[0].substring(0, 1) : "";
        String b = partes.length > 1 && !partes[1].isEmpty() ? partes[1].substring(0, 1) : "";
        return (a + b).toUpperCase();
    }

    private static String metodoBonito(String m) {
        if (m == null) return "—";
        return m.charAt(0) + m.substring(1).toLowerCase();
    }

    static String capital(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.charAt(0) + s.substring(1).toLowerCase();
    }
}

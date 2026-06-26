package galax.view.cajero;

import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * PantallaClienteView - Pantalla secundaria orientada al cliente (HU-18).
 *
 * Simula el monitor que en un minimarket real iría sobre el mostrador
 * mirando hacia el cliente. Muestra:
 *   - Nombre del producto recién escaneado (fuente muy grande)
 *   - Precio unitario del ítem
 *   - Subtotal acumulado del ticket en curso, prominente al pie
 *
 * Diseño:
 *   - Acento rojo fino superior con el logo "GALAX" como tira de marca.
 *   - Zona central limpia con tipografía muy grande y alto contraste
 *     (la lee el cliente a varios metros).
 *   - Pie blanco con TOTAL en burgundy gigante: el único color fuerte
 *     de la pantalla. Sin amarillos saturados.
 *   - Ventana no enfocable: el POS conserva el foco del teclado siempre.
 *
 * HU-18 esc.3 (fallo de pantalla): si esta ventana no puede abrirse o se
 * cierra inesperadamente, el POS sigue operando — el cajero comunica los
 * precios verbalmente.
 */
public class PantallaClienteView extends JFrame {

    private JLabel labelProducto;
    private JLabel labelPrecio;
    private JLabel labelTotal;
    private JLabel labelTotalCaption;

    public PantallaClienteView() {
        setTitle("GALAX - Pantalla del cliente");
        setDefaultCloseOperation(JFrame.HIDE_ON_CLOSE);
        setSize(760, 520);
        // No enfocable: el POS conserva el foco del teclado siempre
        setFocusableWindowState(false);
        setAutoRequestFocus(false);
        setLocation(1130, 100);

        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());

        add(construirEncabezado(), BorderLayout.NORTH);
        add(construirCuerpo(), BorderLayout.CENTER);
        add(construirPie(), BorderLayout.SOUTH);

        mostrarBienvenida();
    }

    private JPanel construirEncabezado() {
        // Tira roja superior fina + zona blanca con logo grande.
        // Mismo lenguaje visual que el resto del sistema, pero más
        // prominente porque esta pantalla la ve el cliente.
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(GalaxTheme.FONDO_PANEL);

        JPanel acento = new JPanel();
        acento.setBackground(GalaxTheme.ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 5));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(GalaxTheme.FONDO_PANEL);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, GalaxTheme.BORDE),
            new EmptyBorder(18, 36, 18, 36)
        ));

        JLabel logo = new JLabel("GALAX");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 40));
        logo.setForeground(GalaxTheme.ACCION_PRIMARIA);

        JLabel slogan = new JLabel("Minimarket · Sede Galeno");
        slogan.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        slogan.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        slogan.setHorizontalAlignment(SwingConstants.RIGHT);

        header.add(logo,   BorderLayout.WEST);
        header.add(slogan, BorderLayout.EAST);

        contenedor.add(acento, BorderLayout.NORTH);
        contenedor.add(header, BorderLayout.CENTER);
        return contenedor;
    }

    private JPanel construirCuerpo() {
        JPanel cuerpo = new JPanel();
        cuerpo.setLayout(new BoxLayout(cuerpo, BoxLayout.Y_AXIS));
        cuerpo.setBackground(GalaxTheme.FONDO_PANEL);
        cuerpo.setBorder(new EmptyBorder(40, 50, 20, 50));

        // Caption discreto
        JLabel lblEnc = new JLabel("ÚLTIMO PRODUCTO ESCANEADO");
        lblEnc.setFont(GalaxTheme.FUENTE_CAPTION);
        lblEnc.setForeground(GalaxTheme.TEXTO_TERCIARIO);
        lblEnc.setAlignmentX(Component.CENTER_ALIGNMENT);

        // Nombre del producto: el elemento textual más prominente del cuerpo
        labelProducto = new JLabel("-");
        labelProducto.setFont(new Font("Segoe UI", Font.BOLD, 34));
        labelProducto.setForeground(GalaxTheme.TEXTO_PRINCIPAL);
        labelProducto.setAlignmentX(Component.CENTER_ALIGNMENT);
        labelProducto.setBorder(new EmptyBorder(10, 0, 18, 0));

        // Precio unitario: chip rojo de marca sobre fondo blanco, sin
        // amarillos ni naranjas saturados. Es información secundaria al lado
        // del TOTAL, que es lo que el cliente realmente mira.
        labelPrecio = new JLabel(" ");
        labelPrecio.setFont(new Font("Segoe UI", Font.BOLD, 32));
        labelPrecio.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelPrecio.setAlignmentX(Component.CENTER_ALIGNMENT);
        labelPrecio.setOpaque(false);
        labelPrecio.setHorizontalAlignment(SwingConstants.CENTER);

        cuerpo.add(lblEnc);
        cuerpo.add(labelProducto);
        cuerpo.add(labelPrecio);
        return cuerpo;
    }

    private JPanel construirPie() {
        // Pie: caption + TOTAL gigante en burgundy. Separado del cuerpo por
        // una línea fina superior. Sin fondo amarillo: el rojo de marca lleva
        // todo el peso visual.
        JPanel pie = new JPanel();
        pie.setLayout(new BoxLayout(pie, BoxLayout.Y_AXIS));
        pie.setBackground(GalaxTheme.FONDO_ALTERNO);
        pie.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE),
            new EmptyBorder(24, 40, 28, 40)
        ));

        labelTotalCaption = new JLabel("TOTAL A PAGAR");
        labelTotalCaption.setFont(new Font("Segoe UI", Font.BOLD, 13));
        labelTotalCaption.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
        labelTotalCaption.setAlignmentX(Component.CENTER_ALIGNMENT);

        labelTotal = new JLabel("S/ 0.00");
        labelTotal.setFont(new Font("Segoe UI", Font.BOLD, 68));
        labelTotal.setForeground(GalaxTheme.ACCION_PRIMARIA);
        labelTotal.setAlignmentX(Component.CENTER_ALIGNMENT);

        pie.add(labelTotalCaption);
        pie.add(Box.createRigidArea(new Dimension(0, 4)));
        pie.add(labelTotal);
        return pie;
    }

    // --------------------------------------------------------------------
    //   API que usa POSView para actualizar la pantalla
    // --------------------------------------------------------------------

    public void actualizar(String nombreProducto, double precioUnit, double totalTicket) {
        labelProducto.setText(nombreProducto);
        labelPrecio.setText(String.format("S/ %.2f", precioUnit));
        labelTotalCaption.setText("TOTAL A PAGAR");
        labelTotal.setText(String.format("S/ %.2f", totalTicket));
    }

    public void mostrarBienvenida() {
        labelProducto.setText("Bienvenido a GALAX");
        labelPrecio.setText(" ");
        labelTotalCaption.setText("TOTAL A PAGAR");
        labelTotal.setText("S/ 0.00");
    }

    public void mostrarCobroFinalizado(double total, double vuelto) {
        labelProducto.setText("Gracias por su compra");
        if (vuelto > 0.001) {
            labelPrecio.setText(String.format("Vuelto: S/ %.2f", vuelto));
            labelTotalCaption.setText("TOTAL COBRADO");
        } else {
            labelPrecio.setText("Pago recibido");
            labelTotalCaption.setText("TOTAL COBRADO");
        }
        labelTotal.setText(String.format("S/ %.2f", total));
    }
}

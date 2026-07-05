package galax.util;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * GalaxTheme - Paleta, tipografía y estilos del sistema TPS Galax.
 *
 * Versión FlatLaf: la paleta se movió de "rojo cartel de promoción" a una
 * variante sobria tipo retail premium / fintech. El rojo sigue siendo la
 * marca, pero baja varios niveles de saturación para no agotar la vista
 * del cajero bajo iluminación de tubo fluorescente.
 *
 * Roles de color:
 *   - Rojo marca (CTA primario):  burgundy/garnet desaturado
 *   - Rojo crítico (anular):       el mismo rojo, más profundo
 *   - Secundario:                  gris pizarra (antes era naranja vivo)
 *   - Acento dorado:               solo para resaltar totales / foco
 *   - Fondos:                      blancos casi puros, sin tonos cálidos
 *
 * Si Galax decide rebrandear, este es el único archivo que toca cambiar.
 */
public class GalaxTheme {

    // ====== COLORES - paleta sobria con rojo de marca ======

    // Fondos: blancos limpios estilo FlatLaf, sin amarillento.
    public static final Color FONDO_PRINCIPAL   = new Color(248, 249, 250); // gris muy claro
    public static final Color FONDO_PANEL       = new Color(255, 255, 255); // blanco puro
    public static final Color FONDO_TICKET      = new Color(252, 251, 248); // papel térmico discreto
    public static final Color FONDO_ALTERNO     = new Color(245, 246, 248); // zebra striping en tablas

    // Textos: casi-negro, gris medio para secundarios.
    public static final Color TEXTO_PRINCIPAL   = new Color(26,  32,  40);
    public static final Color TEXTO_SECUNDARIO  = new Color(108, 117, 125);
    public static final Color TEXTO_TERCIARIO   = new Color(150, 158, 167);
    public static final Color TEXTO_INVERSO     = new Color(255, 255, 255);

    // Acciones: rojo burgundy. Menos chillón, mantiene la identidad.
    public static final Color ACCION_PRIMARIA   = new Color(155,  44,  44); // burgundy CTA
    public static final Color ACCION_PRIMARIA_HOVER = new Color(133, 36, 36);
    public static final Color ACCION_CRITICA    = new Color(120,  25,  25); // rojo profundo (anular)
    public static final Color ACCION_CRITICA_HOVER  = new Color(100, 18, 18);
    public static final Color ACCION_SECUNDARIA = new Color( 73,  80,  87); // gris pizarra
    public static final Color ACCION_SECUNDARIA_HOVER = new Color(52, 58, 64);
    public static final Color ACENTO_DORADO     = new Color(193, 154,  60); // ámbar discreto (totales/foco)

    // Estado del sistema
    public static final Color EXITO             = new Color( 40, 130,  70); // verde sobrio
    public static final Color ADVERTENCIA       = new Color(193, 130,  35); // ámbar advertencia

    // Bordes
    public static final Color BORDE             = new Color(222, 226, 230); // gris claro neutro
    public static final Color BORDE_SUTIL       = new Color(233, 236, 239);
    public static final Color BORDE_FOCO        = ACCION_PRIMARIA;

    // ====== TIPOGRAFÍA ======
    public static final Font FUENTE_TITULO    = new Font("Segoe UI", Font.BOLD,  22);
    public static final Font FUENTE_SUBTITULO = new Font("Segoe UI", Font.BOLD,  15);
    public static final Font FUENTE_BODY      = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FUENTE_BODY_BOLD = new Font("Segoe UI", Font.BOLD,  13);
    public static final Font FUENTE_CAPTION   = new Font("Segoe UI", Font.PLAIN, 11);
    public static final Font FUENTE_MONO      = new Font("Consolas", Font.PLAIN, 13);
    public static final Font FUENTE_TICKET    = new Font("Consolas", Font.PLAIN, 12);
    public static final Font FUENTE_MONTO     = new Font("Segoe UI", Font.BOLD,  36);
    public static final Font FUENTE_BOTON     = new Font("Segoe UI", Font.PLAIN, 12);

    // ====== FlatLaf defaults ======

    /**
     * Configura los UIManager defaults antes de instanciar el L&F.
     * Llamar UNA vez en Main.java, antes de FlatLightLaf.setup().
     *
     * Esquinas redondeadas sutiles, foco de marca, header de tabla plano.
     * Radio 6px como los mockups (FlatLaf "arc" es el diámetro: 12 = radio 6).
     */
    public static void aplicarDefaults() {
        // Esquinas redondeadas (radio 6px, espejo del border-radius de los mockups)
        UIManager.put("Button.arc",        12);
        UIManager.put("Component.arc",     12);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("CheckBox.arc",      4);

        // Foco
        UIManager.put("Component.focusWidth",     1);
        UIManager.put("Component.innerFocusWidth", 1);
        UIManager.put("Component.focusColor",     ACCION_PRIMARIA);
        UIManager.put("Button.default.focusColor", ACCION_PRIMARIA);

        // Tipografía base
        UIManager.put("defaultFont", FUENTE_BODY);

        // Tablas planas
        UIManager.put("Table.showHorizontalLines", true);
        UIManager.put("Table.showVerticalLines",   false);
        UIManager.put("Table.gridColor",           BORDE_SUTIL);
        UIManager.put("Table.intercellSpacing",    new Dimension(0, 0));
        UIManager.put("Table.rowHeight",           30);
        UIManager.put("Table.selectionBackground", new Color(248, 230, 230));
        UIManager.put("Table.selectionForeground", TEXTO_PRINCIPAL);
        UIManager.put("TableHeader.background",    FONDO_ALTERNO);
        UIManager.put("TableHeader.foreground",    TEXTO_SECUNDARIO);
        UIManager.put("TableHeader.separatorColor",BORDE_SUTIL);
        UIManager.put("TableHeader.bottomSeparatorColor", BORDE);
        UIManager.put("TableHeader.font",          FUENTE_BODY_BOLD);

        // Scroll plano
        UIManager.put("ScrollBar.thumb",        new Color(206, 212, 218));
        UIManager.put("ScrollBar.hoverThumbColor", new Color(173, 181, 189));
        UIManager.put("ScrollBar.width",        10);
        UIManager.put("ScrollPane.background",  FONDO_PANEL);

        // Inputs
        UIManager.put("TextField.background",   FONDO_PANEL);
        UIManager.put("TextField.foreground",   TEXTO_PRINCIPAL);
        UIManager.put("TextField.borderColor",  BORDE);
        UIManager.put("TextField.focusedBorderColor", ACCION_PRIMARIA);

        // OptionPane (diálogos JOptionPane heredados)
        UIManager.put("OptionPane.background",  FONDO_PANEL);
        UIManager.put("Panel.background",       FONDO_PRINCIPAL);
    }

    // ====== Factory de botones ======
    //
    // Con FlatLaf YA podemos usar JButton "normales" con setBackground /
    // setForeground — FlatLaf los respeta. Esto nos da hover, focus ring
    // y estados disabled nativos del L&F.
    //
    // Mantenemos las firmas públicas (botonPrimario / botonCritico /
    // botonSecundario) porque las llaman muchas vistas: cambiar las firmas
    // rompería el resto del proyecto.

    public static JButton botonPrimario(String texto) {
        return construirBoton(texto, ACCION_PRIMARIA, ACCION_PRIMARIA_HOVER,
                              TEXTO_INVERSO);
    }

    public static JButton botonCritico(String texto) {
        return construirBoton(texto, ACCION_CRITICA, ACCION_CRITICA_HOVER,
                              TEXTO_INVERSO);
    }

    /**
     * Secundario estilo mockup: fondo blanco con borde gris y texto oscuro.
     * (Antes era gris pizarra relleno; el look plano es el de los mockups.)
     *
     * El trazo del borde se dibuja con un LineBorder real, no con la propiedad
     * "JComponent.outline": esa propiedad la pinta el border por defecto que
     * instala FlatLaf, y como reemplazamos el border entero (para el padding
     * del mockup), un EmptyBorder simple la ignoraba — el botón quedaba blanco
     * sobre blanco, sin caja visible. Padding (6,14) en vez de (7,14): el
     * LineBorder añade 1px por lado, así el alto total sigue dando 30px
     * (igual que botonPrimario y las barras de búsqueda).
     */
    public static JButton botonSecundario(String texto) {
        return botonSecundario(texto, TEXTO_PRINCIPAL, BORDE);
    }

    /**
     * Variante con texto y borde de un color de contexto (p. ej. el ámbar de
     * "Canjear puntos" o el rojo crítico de "Eliminar producto" en el mockup
     * del POS): mismo look plano, distinto acento.
     */
    public static JButton botonSecundario(String texto, Color colorTexto, Color colorBorde) {
        JButton b = new JButton(texto);
        b.setFont(FUENTE_BOTON);
        b.setForeground(colorTexto);
        b.setBackground(FONDO_PANEL);
        b.putClientProperty("JButton.hoverBackground",   new Color(241, 243, 245));
        b.putClientProperty("JButton.pressedBackground", new Color(233, 236, 239));
        b.putClientProperty("JButton.disabledText",      TEXTO_TERCIARIO);
        b.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(colorBorde, 1, true),
            new EmptyBorder(6, 14, 6, 14)));
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return b;
    }

    /**
     * Botón "fantasma" - acción terciaria tipo link (texto burdeos, sin
     * fondo ni borde). Para acciones discretas: cerrar sesión, accesos.
     */
    public static JButton botonGhost(String texto) {
        JButton b = new JButton(texto);
        b.setFont(FUENTE_BOTON);
        b.setForeground(ACCION_PRIMARIA);
        b.putClientProperty("JButton.buttonType", "borderless");
        b.putClientProperty("JButton.hoverBackground", new Color(248, 230, 230));
        b.setBorder(new EmptyBorder(6, 10, 6, 10));
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return b;
    }

    /**
     * Factory base. FlatLaf respeta setBackground/setForeground en botones,
     * pero el hover/pressed los pinta a su manera. Para garantizar que el
     * hover use NUESTRO tono más oscuro (no el blend automático que a veces
     * sale rosado), forzamos los estados con client properties.
     */
    private static JButton construirBoton(String texto, Color base, Color hover,
                                           Color textoColor) {
        JButton b = new JButton(texto);
        b.setFont(FUENTE_BOTON);
        b.setBackground(base);
        b.setForeground(textoColor);
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        b.setBorder(new EmptyBorder(7, 14, 7, 14));

        // FlatLaf-specific: control fino del color en cada estado.
        // Sin "buttonType=roundRect": ese tipo pinta píldora completa e
        // ignora Button.arc; con el default el radio queda en 6px (arc 12).
        b.putClientProperty("JButton.hoverBackground",   hover);
        b.putClientProperty("JButton.pressedBackground", hover.darker());
        b.putClientProperty("JButton.focusedBackground", base);
        b.putClientProperty("JButton.selectedBackground", hover);
        b.putClientProperty("JButton.disabledText",      TEXTO_TERCIARIO);
        return b;
    }

    // ====== Helpers para otros componentes ======

    public static void estilizarCampo(JTextField campo) {
        campo.setFont(FUENTE_BODY);
        campo.setBackground(FONDO_PANEL);
        campo.setForeground(TEXTO_PRINCIPAL);
        campo.putClientProperty("JComponent.roundRect", true);
        // Padding vertical 5 (no 8): con línea de borde + fuente FUENTE_BODY da 30px de
        // alto, igual que botonPrimario/Secundario (medido), para que las barras de
        // búsqueda y los botones de la misma fila queden a la misma altura.
        campo.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDE, 1, true),
            new EmptyBorder(5, 12, 5, 12)
        ));
    }

    public static Border padding(int top, int left, int bottom, int right) {
        return new EmptyBorder(top, left, bottom, right);
    }

    public static JLabel label(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(FUENTE_BODY);
        l.setForeground(TEXTO_PRINCIPAL);
        return l;
    }

    public static JLabel titulo(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(FUENTE_TITULO);
        l.setForeground(TEXTO_PRINCIPAL);
        return l;
    }

    /**
     * Header estándar de ventana: barra roja fina arriba + zona blanca con
     * "GALAX" en rojo de marca, subtítulo en caption, y a la derecha los
     * componentes que se pasen (botón "Volver", etiquetas, etc).
     * Usado por POSView, AdminView y todas las sub-vistas admin para
     * mantener identidad visual consistente.
     */
    public static JPanel crearHeader(String subtitulo, Component... derecha) {
        JPanel contenedor = new JPanel(new BorderLayout());
        contenedor.setBackground(FONDO_PANEL);

        JPanel acento = new JPanel();
        acento.setBackground(ACCION_PRIMARIA);
        acento.setPreferredSize(new Dimension(0, 4));

        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(FONDO_PANEL);
        header.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, BORDE),
            new EmptyBorder(14, 28, 14, 28)
        ));

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setOpaque(false);

        JLabel logo = new JLabel("GALAX");
        logo.setFont(new Font("Segoe UI", Font.BOLD, 22));
        logo.setForeground(ACCION_PRIMARIA);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel(subtitulo);
        sub.setFont(FUENTE_CAPTION);
        sub.setForeground(TEXTO_SECUNDARIO);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(logo);
        left.add(sub);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);
        for (Component c : derecha) right.add(c);

        header.add(left,  BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);

        contenedor.add(acento, BorderLayout.NORTH);
        contenedor.add(header, BorderLayout.CENTER);
        return contenedor;
    }

    /**
     * Status bar inferior: barra blanca con borde superior fino.
     * Devuelve el JLabel para que el llamador pueda actualizar el texto.
     */
    public static JLabel crearStatusBar(String textoInicial) {
        JLabel lbl = new JLabel("  " + textoInicial);
        lbl.setFont(FUENTE_BODY);
        lbl.setForeground(TEXTO_SECUNDARIO);
        lbl.setOpaque(true);
        lbl.setBackground(FONDO_PANEL);
        lbl.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, BORDE),
            new EmptyBorder(8, 24, 8, 24)
        ));
        return lbl;
    }

    /**
     * Card contenedora: fondo blanco, borde sutil, padding interno
     * estándar. Útil para envolver tablas, formularios o paneles.
     */
    public static JPanel crearCard() {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(FONDO_PANEL);
        card.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDE, 1, true),
            new EmptyBorder(16, 18, 16, 18)
        ));
        return card;
    }

    /**
     * Header de sección — usado dentro de cards para agrupar formularios.
     * Estilo "caption en mayúsculas" coherente con el sidebar de admin.
     */
    public static JLabel seccionLabel(String texto) {
        JLabel l = new JLabel(texto.toUpperCase());
        l.setFont(FUENTE_CAPTION);
        l.setForeground(TEXTO_SECUNDARIO);
        return l;
    }

    /**
     * "Chip" pequeño - útil para tags de atajos (F4, F9...) sin saturar la UI.
     */
    public static JLabel chip(String texto) {
        JLabel l = new JLabel(texto);
        l.setFont(FUENTE_CAPTION);
        l.setForeground(TEXTO_SECUNDARIO);
        l.setOpaque(true);
        l.setBackground(FONDO_ALTERNO);
        l.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(BORDE_SUTIL, 1, true),
            new EmptyBorder(2, 8, 2, 8)
        ));
        return l;
    }
}

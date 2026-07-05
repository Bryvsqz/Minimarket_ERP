package galax.util;

import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.swing.FontIcon;

import javax.swing.Icon;
import java.awt.Color;
import java.util.Map;

/**
 * Iconos - fachada sobre Ikonli para todo el ERP.
 *
 * Las vistas piden íconos por nombre semántico ("plus", "exportar") y esta
 * clase resuelve la constante del pack. Así, si algún día se cambia Feather
 * por otro pack, este es el único archivo que se toca (mismo criterio que
 * GalaxTheme con los colores).
 *
 * Los mockups usan Tabler Icons; Ikonli no tiene pack Tabler, y Feather es
 * el pack con la misma estética outline de trazo fino. Dos íconos del
 * mockup no existen en Feather y usan sustituto documentado aquí:
 *   - ti-file-export → DOWNLOAD  ("exportar")
 *   - ti-calculator  → FILE_PLUS ("generar", genera el documento de planilla)
 */
public final class Iconos {

    private Iconos() { }

    /** Nombre semántico → constante Feather. Ampliar aquí según se necesite. */
    private static final Map<String, Ikon> MAPA = Map.ofEntries(
        Map.entry("search",   Feather.SEARCH),
        Map.entry("plus",     Feather.PLUS),
        Map.entry("edit",     Feather.EDIT_2),
        Map.entry("calendar", Feather.CALENDAR),
        Map.entry("check",    Feather.CHECK),
        Map.entry("lock",     Feather.LOCK),
        Map.entry("x",        Feather.X),
        Map.entry("rotate",   Feather.ROTATE_CW),
        Map.entry("exportar", Feather.DOWNLOAD),
        Map.entry("generar",  Feather.FILE_PLUS),
        Map.entry("printer",  Feather.PRINTER),
        Map.entry("users",    Feather.USERS),
        Map.entry("trash",    Feather.TRASH_2),
        Map.entry("eye",      Feather.EYE),
        Map.entry("alerta",   Feather.ALERT_TRIANGLE),
        // Navegación / módulos (sidebar y "ruta del negocio" comparten el mismo mapeo).
        // ti-layout-dashboard → LAYOUT (no existe un ícono de grilla de tablero en Feather).
        Map.entry("layout",    Feather.LAYOUT),
        Map.entry("cart",      Feather.SHOPPING_CART),
        Map.entry("box",       Feather.BOX),
        Map.entry("truck",     Feather.TRUCK),
        Map.entry("dollar",    Feather.DOLLAR_SIGN),
        Map.entry("chevron",   Feather.CHEVRON_RIGHT),
        // "Requiere tu atención" (dashboard admin) y accesos rápidos.
        Map.entry("clock",      Feather.CLOCK),
        // ti-receipt-refund (OC rechazada) no existe en Feather; x-circle es el sustituto.
        Map.entry("rechazado",  Feather.X_CIRCLE),
        // ti-file-pencil (OC en borrador) → FILE_TEXT (distinto del lápiz de "edit").
        Map.entry("borrador",   Feather.FILE_TEXT),
        // ti-user-plus (nuevo empleado).
        Map.entry("empleado",   Feather.USER_PLUS),
        // Accesos del POS (galax_pos_extendido.html).
        Map.entry("gift",       Feather.GIFT),         // ti-gift (canjear puntos)
        // ti-device-mobile (cobrar Yape/Plin) → SMARTPHONE.
        Map.entry("smartphone", Feather.SMARTPHONE),
        // Sin ícono de "receipt" en el mockup del POS para devoluciones; corner-up-left
        // (flecha de retorno) es el sustituto semántico más cercano.
        Map.entry("devolver",   Feather.CORNER_UP_LEFT)
    );

    public static Icon icono(String nombre, int px, Color color) {
        Ikon ikon = MAPA.get(nombre);
        if (ikon == null)
            throw new IllegalArgumentException("Ícono no registrado en Iconos: " + nombre);
        return FontIcon.of(ikon, px, color);
    }

    /**
     * Variante que expone el FontIcon concreto (no solo la interfaz Icon), para los
     * casos que necesitan recolorearlo en tiempo real (p. ej. el ícono del ítem de
     * navegación cambia de gris a burdeos en hover/activo).
     */
    public static FontIcon fontIcon(String nombre, int px, Color color) {
        Ikon ikon = MAPA.get(nombre);
        if (ikon == null)
            throw new IllegalArgumentException("Ícono no registrado en Iconos: " + nombre);
        return FontIcon.of(ikon, px, color);
    }

    /** Para botones primarios/críticos (texto blanco). */
    public static Icon blanco(String nombre, int px) {
        return icono(nombre, px, GalaxTheme.TEXTO_INVERSO);
    }

    /** Para botones secundarios, campos y toolbars (gris medio). */
    public static Icon gris(String nombre, int px) {
        return icono(nombre, px, GalaxTheme.TEXTO_SECUNDARIO);
    }

    /** Para acentos de marca (links, notas destacadas). */
    public static Icon burdeos(String nombre, int px) {
        return icono(nombre, px, GalaxTheme.ACCION_PRIMARIA);
    }
}

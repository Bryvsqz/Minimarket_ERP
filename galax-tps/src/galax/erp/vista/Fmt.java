package galax.erp.vista;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;

/**
 * Fmt — formateadores numéricos compartidos por las vistas del módulo Ventas.
 * Locale es-PE: separador de miles ',' y decimal '.', como en los mockups
 * ("S/ 48,250", "S/ 24.50", "1,240 puntos").
 */
final class Fmt {

    private static final Locale PE = new Locale("es", "PE");

    private Fmt() { }

    /** Entero con separador de miles: 1240 → "1,240". */
    static String entero(long v) {
        return NumberFormat.getIntegerInstance(PE).format(v);
    }

    /** Decimal con 2 dígitos y miles: 24.5 → "24.50". */
    static String dec(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(PE);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(v == null ? BigDecimal.ZERO : v);
    }

    /** Soles con 2 decimales: "S/ 24.50". */
    static String soles(BigDecimal v) {
        return "S/ " + dec(v);
    }

    /** Soles redondeados a entero con miles: "S/ 48,250". */
    static String solesMiles(BigDecimal v) {
        return "S/ " + entero(v == null ? 0 : v.setScale(0, java.math.RoundingMode.HALF_UP).longValue());
    }
}

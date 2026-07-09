package galax.erp.integracion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JsonMin — parser JSON mínimo (objetos, arreglos, strings, números, bool, null)
 * sin dependencias externas. El proyecto no trae librería JSON y las respuestas de
 * las APIs (RENIEC/SUNAT, Nubefact) son pequeñas; un descenso recursivo alcanza.
 *
 * {@link #parse} devuelve Map/List/String/Double/Boolean/null. {@link #alias} y
 * {@link #str} facilitan leer campos tolerando distintos nombres entre proveedores.
 */
public final class JsonMin {

    private final String s;
    private int i;

    private JsonMin(String s) { this.s = s; }

    /** Parsea texto JSON a Map/List/String/Double/Boolean/null. */
    public static Object parse(String texto) {
        JsonMin p = new JsonMin(texto == null ? "" : texto);
        p.ws();
        Object v = p.valor();
        return v;
    }

    /** Primer valor no vacío entre varias claves alias del mismo objeto ("" si ninguna). */
    @SuppressWarnings("unchecked")
    public static String alias(Object nodo, String... claves) {
        if (!(nodo instanceof Map)) return "";
        Map<String, Object> m = (Map<String, Object>) nodo;
        for (String k : claves) {
            Object v = m.get(k);
            if (v != null && !String.valueOf(v).isBlank()) return String.valueOf(v).trim();
        }
        return "";
    }

    /** Navega objetos anidados por clave; "" si falta algún tramo. */
    @SuppressWarnings("unchecked")
    public static String str(Object nodo, String... ruta) {
        Object cur = nodo;
        for (String k : ruta) {
            if (!(cur instanceof Map)) return "";
            cur = ((Map<String, Object>) cur).get(k);
        }
        return cur == null ? "" : String.valueOf(cur);
    }

    // ── Descenso recursivo ────────────────────────────────────────────────────

    private Object valor() {
        if (i >= s.length()) return null;
        char c = s.charAt(i);
        switch (c) {
            case '{': return obj();
            case '[': return arr();
            case '"': return cadena();
            case 't': i += 4; return Boolean.TRUE;
            case 'f': i += 5; return Boolean.FALSE;
            case 'n': i += 4; return null;
            default:  return numero();
        }
    }

    private Map<String, Object> obj() {
        Map<String, Object> m = new LinkedHashMap<>();
        i++; ws();
        if (peek() == '}') { i++; return m; }
        while (true) {
            ws();
            String k = cadena();
            ws();
            if (peek() == ':') i++;
            ws();
            m.put(k, valor());
            ws();
            char c = i < s.length() ? s.charAt(i++) : '}';
            if (c == '}') break;
        }
        return m;
    }

    private List<Object> arr() {
        List<Object> l = new ArrayList<>();
        i++; ws();
        if (peek() == ']') { i++; return l; }
        while (true) {
            ws();
            l.add(valor());
            ws();
            char c = i < s.length() ? s.charAt(i++) : ']';
            if (c == ']') break;
        }
        return l;
    }

    private String cadena() {
        StringBuilder sb = new StringBuilder();
        if (peek() == '"') i++;
        while (i < s.length()) {
            char c = s.charAt(i++);
            if (c == '"') break;
            if (c == '\\' && i < s.length()) {
                char e = s.charAt(i++);
                switch (e) {
                    case 'n': sb.append('\n'); break;
                    case 't': sb.append('\t'); break;
                    case 'r': sb.append('\r'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'u':
                        sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                        i += 4; break;
                    default: sb.append(e);   // " \ / y cualquier otro escapado
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private Object numero() {
        int start = i;
        while (i < s.length() && "+-0123456789.eE".indexOf(s.charAt(i)) >= 0) i++;
        try { return Double.parseDouble(s.substring(start, i)); }
        catch (Exception e) { return null; }
    }

    private char peek() { return i < s.length() ? s.charAt(i) : '\0'; }

    private void ws() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
    }
}

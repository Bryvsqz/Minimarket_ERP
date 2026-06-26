package galax.util;

import java.util.regex.Pattern;

/**
 * Validator - Conjunto de validaciones reutilizables a lo largo del sistema.
 *
 * Centralizamos aquí todas las reglas de validación para que sean
 * consistentes entre setters de entidades, controladores y vistas.
 *
 * Cada método retorna boolean o lanza IllegalArgumentException con
 * un mensaje claro y accionable (no técnico) para que las vistas
 * puedan mostrarlo directamente al usuario.
 */
public class Validator {

    // Patrón para nombres de usuario: alfanumérico + guion bajo, 3-20 caracteres
    private static final Pattern PATRON_USUARIO = Pattern.compile("^[a-zA-Z0-9_]{3,20}$");

    /**
     * Verifica que un texto no sea nulo ni esté vacío (ignorando espacios).
     * Útil para campos obligatorios en formularios.
     */
    public static boolean noVacio(String texto) {
        return texto != null && !texto.trim().isEmpty();
    }

    /**
     * Lanza IllegalArgumentException si el texto está vacío.
     * Pensado para usar dentro de setters de entidades.
     *
     * @param texto       valor a validar
     * @param nombreCampo nombre del campo (para el mensaje de error)
     */
    public static void exigirNoVacio(String texto, String nombreCampo) {
        if (!noVacio(texto)) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' no puede estar vacío."
            );
        }
    }

    /**
     * Verifica que un número decimal sea estrictamente mayor a cero.
     * Se usa para precios de venta (HU-13 escenario 2).
     */
    public static void exigirPositivo(double valor, String nombreCampo) {
        if (valor <= 0) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' debe ser mayor a 0."
            );
        }
    }

    /**
     * Verifica que un número entero sea mayor o igual a cero.
     * Se usa para stock (HU-10 escenario 2: no se permite stock negativo).
     */
    public static void exigirNoNegativo(int valor, String nombreCampo) {
        if (valor < 0) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' debe ser un número entero mayor o igual a 0."
            );
        }
    }

    /**
     * Verifica que un porcentaje esté en el rango 0-100 (inclusive).
     * Se usa para descuentos autorizados por administrador (HU-04).
     */
    public static void exigirPorcentajeValido(double porcentaje) {
        if (porcentaje < 0 || porcentaje > 100) {
            throw new IllegalArgumentException(
                "El porcentaje de descuento debe estar entre 0 y 100."
            );
        }
    }

    /**
     * Valida que el nombre de usuario cumpla el formato establecido:
     * alfanumérico, guion bajo permitido, longitud 3-20.
     */
    public static void exigirUsuarioValido(String usuario) {
        exigirNoVacio(usuario, "usuario");
        if (!PATRON_USUARIO.matcher(usuario).matches()) {
            throw new IllegalArgumentException(
                "El nombre de usuario debe tener entre 3 y 20 caracteres alfanuméricos."
            );
        }
    }

    /**
     * Valida que una contraseña cumpla los requisitos mínimos de seguridad:
     *   - Al menos 6 caracteres
     *   - Al menos un dígito numérico
     *   - Sin espacios en blanco (dificultan el ingreso en pantallas POS)
     */
    public static void exigirPasswordValido(String password) {
        exigirNoVacio(password, "contraseña");
        if (password.length() < 6) {
            throw new IllegalArgumentException(
                "La contraseña debe tener al menos 6 caracteres."
            );
        }
        if (password.contains(" ")) {
            throw new IllegalArgumentException(
                "La contraseña no puede contener espacios."
            );
        }
        boolean tieneDigito = false;
        for (char c : password.toCharArray()) {
            if (Character.isDigit(c)) { tieneDigito = true; break; }
        }
        if (!tieneDigito) {
            throw new IllegalArgumentException(
                "La contraseña debe contener al menos un número."
            );
        }
    }

    /**
     * Valida que un texto sea convertible a número entero.
     * Útil en setters de campos numéricos provenientes de la vista.
     */
    public static boolean esEnteroValido(String texto) {
        if (!noVacio(texto)) return false;
        try {
            Integer.parseInt(texto.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Valida que un texto sea convertible a número decimal.
     */
    public static boolean esDecimalValido(String texto) {
        if (!noVacio(texto)) return false;
        try {
            Double.parseDouble(texto.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /**
     * Verifica que un número decimal sea mayor o igual a cero.
     * Complementa a exigirPositivo para campos que sí pueden ser cero
     * (por ejemplo montos de devolución por cambio sin reembolso monetario).
     */
    public static void exigirNoNegativoDecimal(double valor, String nombreCampo) {
        if (valor < 0) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' no puede ser negativo."
            );
        }
    }

    /**
     * Verifica que un texto no supere una longitud máxima.
     * Útil para evitar que nombres de producto o motivos muy largos
     * saturen la interfaz o dificulten la lectura del archivo TXT.
     *
     * @param texto       valor a validar (ya debe haber pasado exigirNoVacio)
     * @param nombreCampo nombre del campo (para el mensaje de error)
     * @param maxChars    longitud máxima permitida (inclusive)
     */
    public static void exigirLongitudMaxima(String texto, String nombreCampo, int maxChars) {
        if (texto != null && texto.length() > maxChars) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' no puede superar "
                + maxChars + " caracteres (actual: " + texto.length() + ")."
            );
        }
    }

    /**
     * Verifica que un texto pertenezca a un conjunto de valores permitidos.
     * Se usa para campos enumerados como la categoría de producto.
     *
     * @param valor       valor a validar (se compara en mayúsculas)
     * @param nombreCampo nombre del campo (para el mensaje de error)
     * @param validos     conjunto de valores válidos (en mayúsculas)
     */
    public static void exigirValorPermitido(String valor, String nombreCampo, String... validos) {
        if (valor == null) {
            throw new IllegalArgumentException(
                "El campo '" + nombreCampo + "' no puede ser nulo."
            );
        }
        String v = valor.trim().toUpperCase();
        for (String permitido : validos) {
            if (permitido.equals(v)) return;
        }
        throw new IllegalArgumentException(
            "Valor inválido para '" + nombreCampo + "': '" + valor + "'. "
            + "Valores permitidos: " + String.join(", ", validos) + "."
        );
    }
}

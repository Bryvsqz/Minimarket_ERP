package galax.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * PasswordHasher - Encripta contraseñas con SHA-256 antes de persistirlas.
 *
 * IMPORTANTE: las contraseñas NUNCA se guardan en texto plano en el archivo
 * usuarios.txt. Siempre se almacena su hash. Cuando un usuario intenta
 * iniciar sesión, se hashea la contraseña ingresada y se compara con
 * el hash guardado.
 *
 * Se usa una sal (salt) estática "GALAX_TPS_2026" para reforzar la
 * seguridad frente a tablas rainbow. En un sistema productivo cada
 * usuario tendría su propio salt aleatorio, pero para el alcance
 * del proyecto académico esta sal compartida es suficiente.
 */
public class PasswordHasher {

    private static final String SAL = "GALAX_TPS_2026_";

    /**
     * Genera el hash SHA-256 de una contraseña concatenada con la sal.
     * Retorna el hash en formato hexadecimal de 64 caracteres.
     *
     * @param password contraseña en texto plano
     * @return hash hexadecimal listo para persistir
     */
    public static String hashear(String password) {
        if (password == null) password = "";
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String textoConSal = SAL + password;
            byte[] bytesHash = digest.digest(textoConSal.getBytes(StandardCharsets.UTF_8));

            // Convertir el arreglo de bytes a String hexadecimal
            StringBuilder sb = new StringBuilder();
            for (byte b : bytesHash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 está garantizado en toda JVM, esto no debería ocurrir
            throw new RuntimeException("Error crítico: SHA-256 no disponible", e);
        }
    }

    /**
     * Verifica si una contraseña en texto plano corresponde a un hash dado.
     *
     * @param passwordPlano contraseña ingresada por el usuario
     * @param hashGuardado  hash almacenado en usuarios.txt
     * @return true si coinciden
     */
    public static boolean verificar(String passwordPlano, String hashGuardado) {
        if (passwordPlano == null || hashGuardado == null) return false;
        return hashear(passwordPlano).equals(hashGuardado);
    }
}

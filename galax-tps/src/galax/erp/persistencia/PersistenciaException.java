package galax.erp.persistencia;

/**
 * PersistenciaException — excepción de runtime que envuelve los errores de
 * acceso a datos (SQLException, fallos de conexión, etc.) con un mensaje claro.
 *
 * Se usa para no obligar a propagar SQLException (checked) por toda la capa de
 * negocio: la capa de persistencia traduce el detalle técnico a esta excepción,
 * conservando la causa original para diagnóstico.
 */
public class PersistenciaException extends RuntimeException {

    public PersistenciaException(String mensaje) {
        super(mensaje);
    }

    public PersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}

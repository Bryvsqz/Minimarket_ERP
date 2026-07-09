package galax.erp.integracion;

/**
 * IntegracionException — falla al consumir un servicio externo (RENIEC/SUNAT,
 * facturación electrónica): sin red, token inválido, timeout o respuesta
 * inesperada. El controlador la traduce a un mensaje y la vista degrada al
 * ingreso manual; nunca aborta la operación del usuario.
 */
public class IntegracionException extends Exception {
    public IntegracionException(String mensaje) { super(mensaje); }
    public IntegracionException(String mensaje, Throwable causa) { super(mensaje, causa); }
}

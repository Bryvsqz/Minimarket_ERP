package galax.erp.controlador;

import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.MovimientoPuntosDAO;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;

/**
 * FidelizacionController (ERP) — configuración del programa de puntos (RF-VEN-01).
 *
 * Persiste tres parámetros clave/valor en la tabla 'parametro':
 *   - puntos_por_sol        → puntos otorgados por cada S/ 1.00 de compra.
 *   - puntos_por_sol_canje  → puntos que equivalen a S/ 1.00 de descuento al canjear.
 *   - canje_minimo_puntos   → mínimo de puntos para poder canjear.
 *
 * Los cambios NO son retroactivos (los puntos ya acumulados conservan su valor). Solo
 * el Administrador edita.
 */
public class FidelizacionController {

    public static final String K_PUNTOS_POR_SOL = "puntos_por_sol";
    public static final String K_CANJE          = "puntos_por_sol_canje";
    public static final String K_CANJE_MINIMO   = "canje_minimo_puntos";

    public static class Config {
        public final BigDecimal puntosPorSol;
        public final int puntosPorSolCanje;
        public final int canjeMinimo;
        public Config(BigDecimal puntosPorSol, int puntosPorSolCanje, int canjeMinimo) {
            this.puntosPorSol = puntosPorSol;
            this.puntosPorSolCanje = puntosPorSolCanje;
            this.canjeMinimo = canjeMinimo;
        }
    }

    public static class Resultado {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA }
        private final Estado estado; private final String mensaje;
        public Resultado(Estado e, String m) { estado = e; mensaje = m; }
        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    private static final ParametroDAO paramDAO = new ParametroDAO();
    private static final MovimientoPuntosDAO movPuntosDAO = new MovimientoPuntosDAO();

    public static Config obtener(String token) {
        if (!GestorSesion.esValido(token)) return new Config(BigDecimal.ONE, 100, 100);
        try {
            return BaseDAO.enTransaccion(conn -> new Config(
                leerDecimal(paramDAO.buscarValor(conn, K_PUNTOS_POR_SOL), BigDecimal.ONE),
                leerEntero(paramDAO.buscarValor(conn, K_CANJE), 100),
                leerEntero(paramDAO.buscarValor(conn, K_CANJE_MINIMO), 100)));
        } catch (Exception e) {
            return new Config(BigDecimal.ONE, 100, 100);
        }
    }

    public static Resultado guardar(String token, BigDecimal puntosPorSol,
                                    int puntosPorSolCanje, int canjeMinimo) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Se requiere rol Administrador.");
        if (puntosPorSol == null || puntosPorSol.signum() <= 0)
            return new Resultado(Resultado.Estado.DATO_INVALIDO, "Los puntos por sol deben ser > 0.");
        if (puntosPorSolCanje <= 0)
            return new Resultado(Resultado.Estado.DATO_INVALIDO, "La equivalencia de canje debe ser > 0.");
        if (canjeMinimo < 0)
            return new Resultado(Resultado.Estado.DATO_INVALIDO, "El canje mínimo no puede ser negativo.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                paramDAO.guardar(conn, K_PUNTOS_POR_SOL, puntosPorSol.stripTrailingZeros().toPlainString());
                paramDAO.guardar(conn, K_CANJE, String.valueOf(puntosPorSolCanje));
                paramDAO.guardar(conn, K_CANJE_MINIMO, String.valueOf(canjeMinimo));
                return new Resultado(Resultado.Estado.EXITO, "Configuración de fidelización guardada.");
            });
        } catch (Exception e) {
            System.err.println("[FidelizacionController] guardar: " + e.getMessage());
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al guardar la configuración.");
        }
    }

    /**
     * Inicializa/sincroniza el saldo de puntos de los clientes a partir de su historial
     * de compras (one-shot, idempotente). Hace falta porque el programa de fidelización
     * se añadió después de migrar las ventas, así que las compras previas no habían
     * acumulado puntos. Solo Administrador/Gerente.
     */
    public static Resultado sincronizarPuntosHistoricos(String token) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)
                && !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Se requiere rol Administrador o Gerente.");
        try {
            int creados = BaseDAO.enTransaccion(conn -> {
                BigDecimal tasa = leerDecimal(paramDAO.buscarValor(conn, K_PUNTOS_POR_SOL), BigDecimal.ONE);
                return movPuntosDAO.backfillHistorico(conn, tasa);
            });
            return new Resultado(Resultado.Estado.EXITO,
                "Puntos sincronizados desde el historial. Acumulaciones creadas: " + creados);
        } catch (Exception e) {
            System.err.println("[FidelizacionController] sincronizar: " + e.getMessage());
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al sincronizar los puntos.");
        }
    }

    private static BigDecimal leerDecimal(String v, BigDecimal porDefecto) {
        try { return v == null ? porDefecto : new BigDecimal(v.trim()); }
        catch (NumberFormatException e) { return porDefecto; }
    }

    private static int leerEntero(String v, int porDefecto) {
        try { return v == null ? porDefecto : Integer.parseInt(v.trim()); }
        catch (NumberFormatException e) { return porDefecto; }
    }
}

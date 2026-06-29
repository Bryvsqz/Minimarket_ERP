package galax.erp.controlador;

import galax.erp.dominio.Cliente;
import galax.erp.dominio.Segmento;
import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ClienteDAO;
import galax.erp.persistencia.dao.ClienteDAO.MetricaPeriodo;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.persistencia.dao.SegmentoDAO;
import galax.erp.seguridad.GestorSesion;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/**
 * SegmentoController (ERP) — reglas de segmentación de clientes (RF-VEN-03).
 *
 * El Gerente define la ventana de evaluación (días) y los umbrales (mínimo de
 * compras o monto acumulado) de cada segmento; al guardar, el sistema RECLASIFICA
 * a todos los clientes aplicando las reglas de mayor a menor prioridad. Un cliente
 * cae en el segmento de mayor prioridad cuyo mínimo de compras O de monto cumple;
 * si no alcanza ninguno, queda NUEVO.
 */
public class SegmentoController {

    public static final String K_PERIODO = "segmento_periodo_dias";

    public static class Config {
        public final int periodoDias;
        public final List<Segmento> segmentos; // de mayor a menor prioridad
        public Config(int periodoDias, List<Segmento> segmentos) {
            this.periodoDias = periodoDias; this.segmentos = segmentos;
        }
    }

    public static class Resultado {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA }
        private final Estado estado; private final String mensaje; private final int reclasificados;
        public Resultado(Estado e, String m, int reclasificados) {
            estado = e; mensaje = m; this.reclasificados = reclasificados;
        }
        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public int getReclasificados() { return reclasificados; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    private static final SegmentoDAO segmentoDAO = new SegmentoDAO();
    private static final ClienteDAO clienteDAO = new ClienteDAO();
    private static final ParametroDAO paramDAO = new ParametroDAO();

    // ── Lectura ─────────────────────────────────────────────────────────────
    public static Config obtener(String token) {
        if (!GestorSesion.esValido(token)) return new Config(90, new java.util.ArrayList<>());
        try {
            return BaseDAO.enTransaccion(conn -> {
                int dias = leerEntero(paramDAO.buscarValor(conn, K_PERIODO), 90);
                return new Config(dias, segmentoDAO.listar(conn));
            });
        } catch (Exception e) {
            return new Config(90, new java.util.ArrayList<>());
        }
    }

    // ── Guardar + reclasificar ────────────────────────────────────────────────
    public static Resultado guardar(String token, int periodoDias, List<Segmento> reglas) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Solo el Gerente define los segmentos.", 0);
        if (periodoDias <= 0)
            return new Resultado(Resultado.Estado.DATO_INVALIDO, "El período de evaluación debe ser mayor a 0 días.", 0);
        try {
            return BaseDAO.enTransaccion(conn -> {
                paramDAO.guardar(conn, K_PERIODO, String.valueOf(periodoDias));
                for (Segmento s : reglas) segmentoDAO.actualizar(conn, s);
                int reclasificados = recalcular(conn, periodoDias);
                return new Resultado(Resultado.Estado.EXITO,
                    "Segmentos guardados. Clientes reclasificados: " + reclasificados, reclasificados);
            });
        } catch (IllegalArgumentException ex) {
            return new Resultado(Resultado.Estado.DATO_INVALIDO, ex.getMessage(), 0);
        } catch (Exception e) {
            System.err.println("[SegmentoController] guardar: " + e.getMessage());
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al guardar los segmentos.", 0);
        }
    }

    /**
     * Reclasifica a todos los clientes con las reglas vigentes (ya persistidas) dentro
     * de la ventana de N días. Devuelve cuántos cambiaron de segmento.
     */
    private static int recalcular(Connection conn, int dias) throws SQLException {
        List<Segmento> reglas = segmentoDAO.listar(conn); // ya ordenadas mayor→menor prioridad
        List<MetricaPeriodo> metricas = clienteDAO.metricasPeriodo(conn, dias);
        int cambios = 0;
        for (MetricaPeriodo m : metricas) {
            String nuevo = segmentoDe(m, reglas);
            if (!nuevo.equals(m.segmentoActual)) {
                clienteDAO.actualizarSegmento(conn, m.idCliente, nuevo);
                cambios++;
            }
        }
        return cambios;
    }

    /** Segmento que corresponde a un cliente: el de mayor prioridad cuyo mínimo cumple (compras O monto). */
    private static String segmentoDe(MetricaPeriodo m, List<Segmento> reglas) {
        for (Segmento s : reglas) {
            boolean cumpleCompras = s.getMinCompras() > 0 && m.compras >= s.getMinCompras();
            boolean cumpleMonto   = s.getMinMonto().signum() > 0 && m.monto.compareTo(s.getMinMonto()) >= 0;
            if (cumpleCompras || cumpleMonto) return s.getNombre();
        }
        return Cliente.SEG_NUEVO;
    }

    private static int leerEntero(String v, int porDefecto) {
        try { return v == null ? porDefecto : Integer.parseInt(v.trim()); }
        catch (NumberFormatException e) { return porDefecto; }
    }
}

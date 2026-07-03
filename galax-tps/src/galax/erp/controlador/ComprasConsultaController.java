package galax.erp.controlador;

import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ComprasDAO;
import galax.erp.persistencia.dao.ComprasDAO.CxpProxima;
import galax.erp.persistencia.dao.ComprasDAO.GastoProveedor;
import galax.erp.persistencia.dao.ComprasDAO.PuntoCompra;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * ComprasConsultaController — lado de LECTURA del módulo Compras / Aprovisionamiento:
 * alimenta el dashboard (pestaña Resumen). Es de solo consulta (no transacciona):
 * las operaciones (crear OC, aprobar, recibir, pagar) siguen en ComprasController.
 *
 * Misma mecánica de rangos que el dashboard de Ventas (VentasConsultaController):
 * los KPIs y listas son una foto del estado ACTUAL; solo el gráfico "Compras del
 * período" reacciona al selector de rango.
 */
public class ComprasConsultaController {

    public static final String DIA = "DIA", SEMANA = "SEMANA", MES = "MES",
                               ANIO = "ANIO", HIST = "HIST";

    private static final String[] DIAS  = {"Lun","Mar","Mié","Jue","Vie","Sáb","Dom"};
    private static final String[] MESES = {"Ene","Feb","Mar","Abr","May","Jun",
                                           "Jul","Ago","Sep","Oct","Nov","Dic"};

    private static final ComprasDAO comprasDAO = new ComprasDAO();

    // ── DTOs hacia la vista ───────────────────────────────────────────────────

    /** Foto del estado actual del módulo (KPIs + distribuciones + CxP próximas). */
    public static class ResumenCompras {
        public final BigDecimal comprasMes;
        public final int ocPorAprobar;
        public final int proveedoresActivos;
        public final BigDecimal saldoCxP;
        public final Map<String, Integer> ordenesPorEstado;
        public final List<GastoProveedor> gastoPorProveedor;
        public final List<CxpProxima> cxpProximas;
        ResumenCompras(BigDecimal comprasMes, int ocPorAprobar, int proveedoresActivos,
                       BigDecimal saldoCxP, Map<String, Integer> ordenesPorEstado,
                       List<GastoProveedor> gastoPorProveedor, List<CxpProxima> cxpProximas) {
            this.comprasMes = comprasMes; this.ocPorAprobar = ocPorAprobar;
            this.proveedoresActivos = proveedoresActivos; this.saldoCxP = saldoCxP;
            this.ordenesPorEstado = ordenesPorEstado;
            this.gastoPorProveedor = gastoPorProveedor; this.cxpProximas = cxpProximas;
        }
    }

    /** Serie del gráfico "Compras del período" para un rango. */
    public static class SerieCompras {
        public final List<String> labels;
        public final List<Double> valores;
        SerieCompras(List<String> labels, List<Double> valores) {
            this.labels = labels; this.valores = valores;
        }
    }

    // ── Consultas ─────────────────────────────────────────────────────────────

    public static ResumenCompras resumen(String token) {
        if (!GestorSesion.esValido(token)) return vacioResumen();
        try {
            String periodo = LocalDate.now().toString().substring(0, 7); // 'YYYY-MM'
            return BaseDAO.enTransaccion(conn -> new ResumenCompras(
                comprasDAO.totalComprasPeriodo(conn, periodo),
                comprasDAO.contarPorAprobar(conn),
                comprasDAO.contarProveedoresActivos(conn),
                comprasDAO.saldoTotalCxP(conn),
                comprasDAO.conteoPorEstado(conn),
                comprasDAO.gastoPorProveedor(conn, 4),
                comprasDAO.cxpProximas(conn, 5)));
        } catch (Exception e) {
            System.err.println("[ComprasConsulta] resumen: " + e.getMessage());
            return vacioResumen();
        }
    }

    public static SerieCompras serieCompras(String token, String rango) {
        if (!GestorSesion.esValido(token)) return new SerieCompras(new ArrayList<>(), new ArrayList<>());
        final LocalDateTime desde = inicioDe(rango);
        final LocalDateTime hasta = finDe(rango);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<PuntoCompra> puntos = comprasDAO.comprasEnRango(conn, desde, hasta);
                Map<String, Double> buckets = agrupar(rango, puntos);
                return new SerieCompras(new ArrayList<>(buckets.keySet()),
                                        new ArrayList<>(buckets.values()));
            });
        } catch (Exception e) {
            System.err.println("[ComprasConsulta] serieCompras: " + e.getMessage());
            return new SerieCompras(new ArrayList<>(), new ArrayList<>());
        }
    }

    /** Monto total (S/) de las órdenes pendientes de aprobación (KPI "Por aprobar" del Gerente). */
    public static BigDecimal montoOcPorAprobar(String token) {
        if (!GestorSesion.esValido(token)) return BigDecimal.ZERO;
        List<galax.erp.dominio.OrdenCompra> pendientes = ComprasController.listarOrdenesPendientesAprobacion(token);
        BigDecimal total = BigDecimal.ZERO;
        for (galax.erp.dominio.OrdenCompra oc : pendientes) total = total.add(oc.getTotal());
        return total;
    }

    private static ResumenCompras vacioResumen() {
        return new ResumenCompras(BigDecimal.ZERO, 0, 0, BigDecimal.ZERO,
            new LinkedHashMap<>(), new ArrayList<>(), new ArrayList<>());
    }

    // ── Helpers de ventana temporal y agrupación (espejo de VentasConsulta) ───

    private static LocalDateTime inicioDe(String rango) {
        LocalDate hoy = LocalDate.now();
        switch (rango == null ? "" : rango) {
            case SEMANA: return hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            case MES:    return hoy.withDayOfMonth(1).atStartOfDay();
            case ANIO:   return hoy.withDayOfYear(1).atStartOfDay();
            case HIST:   return LocalDate.of(2000, 1, 1).atStartOfDay();
            default:     return hoy.atStartOfDay(); // DIA
        }
    }

    private static LocalDateTime finDe(String rango) {
        LocalDate hoy = LocalDate.now();
        switch (rango == null ? "" : rango) {
            case SEMANA: return hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(7).atStartOfDay();
            case MES:    return hoy.withDayOfMonth(1).plusMonths(1).atStartOfDay();
            case ANIO:   return hoy.withDayOfYear(1).plusYears(1).atStartOfDay();
            case HIST:   return hoy.plusDays(1).atStartOfDay();
            default:     return hoy.plusDays(1).atStartOfDay(); // DIA
        }
    }

    /** Agrupa los puntos en los "cubos" del rango, devolviendo etiquetas ordenadas → monto. */
    private static Map<String, Double> agrupar(String rango, List<PuntoCompra> puntos) {
        switch (rango == null ? "" : rango) {
            case SEMANA: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String d : DIAS) m.put(d, 0.0);
                for (PuntoCompra p : puntos) {
                    int idx = p.fecha.getDayOfWeek().getValue() - 1; // Lun=0
                    m.merge(DIAS[idx], p.total.doubleValue(), Double::sum);
                }
                return m;
            }
            case MES: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                int dim = LocalDate.now().lengthOfMonth();
                int semanas = (int) Math.ceil(dim / 7.0);
                for (int k = 1; k <= semanas; k++) m.put("Sem " + k, 0.0);
                for (PuntoCompra p : puntos) {
                    int k = ((p.fecha.getDayOfMonth() - 1) / 7) + 1;
                    m.merge("Sem " + k, p.total.doubleValue(), Double::sum);
                }
                return m;
            }
            case ANIO: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String mes : MESES) m.put(mes, 0.0);
                for (PuntoCompra p : puntos)
                    m.merge(MESES[p.fecha.getMonthValue() - 1], p.total.doubleValue(), Double::sum);
                return m;
            }
            case HIST: {
                TreeMap<Integer, Double> porAnio = new TreeMap<>();
                for (PuntoCompra p : puntos)
                    porAnio.merge(p.fecha.getYear(), p.total.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (Map.Entry<Integer, Double> e : porAnio.entrySet())
                    m.put(String.valueOf(e.getKey()), e.getValue());
                return m;
            }
            default: { // DIA — por hora, sobre el rango de horas observado
                TreeMap<Integer, Double> porHora = new TreeMap<>();
                for (PuntoCompra p : puntos)
                    porHora.merge(p.fecha.getHour(), p.total.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                if (porHora.isEmpty()) return m;
                for (int h = porHora.firstKey(); h <= porHora.lastKey(); h++)
                    m.put(String.format("%02dh", h), porHora.getOrDefault(h, 0.0));
                return m;
            }
        }
    }
}

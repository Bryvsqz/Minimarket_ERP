package galax.erp.controlador;

import galax.erp.dominio.MetaVenta;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ClienteDAO;
import galax.erp.persistencia.dao.MetaVentaDAO;
import galax.erp.persistencia.dao.VentaDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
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
 * VentasConsultaController (ERP) — lado de LECTURA del módulo Ventas / CRM: alimenta
 * el dashboard (Resumen) y la pestaña Ventas. Es de solo consulta (no transacciona):
 * el cobro, las devoluciones y el arqueo siguen en VentaController/CajaController.
 *
 * El avance de la meta y las series del dashboard se DERIVAN de las ventas reales;
 * no se almacenan agregados.
 */
public class VentasConsultaController {

    public static final String DIA = "DIA", SEMANA = "SEMANA", MES = "MES",
                               ANIO = "ANIO", HIST = "HIST";

    private static final String[] DIAS  = {"Lun","Mar","Mié","Jue","Vie","Sáb","Dom"};
    private static final String[] MESES = {"Ene","Feb","Mar","Abr","May","Jun",
                                           "Jul","Ago","Sep","Oct","Nov","Dic"};
    private static final String[] MESES_LARGO = {"enero","febrero","marzo","abril","mayo","junio",
                                                 "julio","agosto","septiembre","octubre","noviembre","diciembre"};

    private static final VentaDAO    ventaDAO = new VentaDAO();
    private static final ClienteDAO  clienteDAO = new ClienteDAO();
    private static final MetaVentaDAO metaDAO = new MetaVentaDAO();

    // ====================================================================
    //   Resultados (DTOs hacia la vista)
    // ====================================================================

    /** Serie temporal + KPIs de un rango (cambia con los botones Día/Semana/Mes/…). */
    public static class SerieKpis {
        public final String tituloSerie;
        public final List<String> labels;
        public final List<Double> valores;
        public final BigDecimal totalVentas;
        public final BigDecimal ticketPromedio;
        public final int numVentas;
        public final int clientesNuevos;
        public final Map<String, Integer> metodosPago;          // EFECTIVO/YAPE/PLIN -> nº ventas del rango
        public final List<VentaDAO.TopProducto> topProductos;   // top del rango
        SerieKpis(String tituloSerie, List<String> labels, List<Double> valores,
                  BigDecimal totalVentas, BigDecimal ticketPromedio, int numVentas, int clientesNuevos,
                  Map<String, Integer> metodosPago, List<VentaDAO.TopProducto> topProductos) {
            this.tituloSerie = tituloSerie; this.labels = labels; this.valores = valores;
            this.totalVentas = totalVentas; this.ticketPromedio = ticketPromedio;
            this.numVentas = numVentas; this.clientesNuevos = clientesNuevos;
            this.metodosPago = metodosPago; this.topProductos = topProductos;
        }
    }

    /** Tarjetas del mes en curso: métodos de pago, top productos y avance de meta global. */
    public static class PanelMes {
        public final Map<String, Integer> metodosPago;      // EFECTIVO/YAPE/PLIN -> nº ventas
        public final List<VentaDAO.TopProducto> topProductos;
        public final BigDecimal metaObjetivo;               // null si no hay meta global del mes
        public final BigDecimal metaAlcanzado;
        public final String metaPeriodoLabel;               // p. ej. "junio 2026"
        PanelMes(Map<String, Integer> metodosPago, List<VentaDAO.TopProducto> topProductos,
                 BigDecimal metaObjetivo, BigDecimal metaAlcanzado, String metaPeriodoLabel) {
            this.metodosPago = metodosPago; this.topProductos = topProductos;
            this.metaObjetivo = metaObjetivo; this.metaAlcanzado = metaAlcanzado;
            this.metaPeriodoLabel = metaPeriodoLabel;
        }
    }

    // ====================================================================
    //   Pestaña Ventas (lista)
    // ====================================================================
    public static List<VentaDAO.FilaVenta> listarVentas(String token, String rango) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        LocalDateTime desde = inicioDe(rango);
        try {
            return BaseDAO.enTransaccion(conn -> ventaDAO.listarDesde(conn, desde));
        } catch (Exception e) {
            System.err.println("[VentasConsulta] listarVentas: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    // ====================================================================
    //   Dashboard — serie + KPIs por rango
    // ====================================================================
    public static SerieKpis dashboardRango(String token, String rango) {
        if (!GestorSesion.esValido(token)) return vacio(rango);
        final LocalDateTime desde = inicioDe(rango);
        final LocalDateTime hasta = finDe(rango);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<VentaDAO.Punto> puntos = ventaDAO.puntosEnRango(conn, desde, hasta);
                int nuevos = clienteDAO.contarNuevosEnRango(conn, desde, hasta);

                BigDecimal total = BigDecimal.ZERO;
                for (VentaDAO.Punto p : puntos) total = total.add(p.total);
                int num = puntos.size();
                BigDecimal ticket = num == 0 ? BigDecimal.ZERO
                    : total.divide(BigDecimal.valueOf(num), 2, RoundingMode.HALF_UP);

                Map<String, Double> buckets = agrupar(rango, puntos);
                List<String> labels = new ArrayList<>(buckets.keySet());
                List<Double> valores = new ArrayList<>(buckets.values());
                Map<String, Integer> metodos = ventaDAO.metodosPagoEnRango(conn, desde, hasta);
                List<VentaDAO.TopProducto> top = ventaDAO.topProductosEnRango(conn, desde, hasta, 5);
                return new SerieKpis(tituloSerie(rango), labels, valores, total, ticket, num, nuevos, metodos, top);
            });
        } catch (Exception e) {
            System.err.println("[VentasConsulta] dashboardRango: " + e.getMessage());
            return vacio(rango);
        }
    }

    // ====================================================================
    //   Dashboard — tarjetas del mes (métodos de pago, top, meta)
    // ====================================================================
    public static PanelMes dashboardMes(String token) {
        if (!GestorSesion.esValido(token))
            return new PanelMes(new LinkedHashMap<>(), new ArrayList<>(), null, BigDecimal.ZERO, "");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Map<String, Integer> metodos = ventaDAO.metodosPagoMes(conn);
                List<VentaDAO.TopProducto> top = ventaDAO.topProductosMes(conn, 5);

                String periodo = LocalDate.now().toString().substring(0, 7); // 'YYYY-MM'
                BigDecimal objetivo = null, alcanzado = BigDecimal.ZERO;
                for (MetaVenta m : metaDAO.listar(conn)) {
                    if (MetaVenta.GLOBAL.equals(m.getAlcance()) && periodo.equals(m.getPeriodo())) {
                        objetivo = m.getMontoObjetivo();
                        alcanzado = metaDAO.avanceDe(conn, m);
                        break;
                    }
                }
                LocalDate hoy = LocalDate.now();
                String label = MESES_LARGO[hoy.getMonthValue() - 1] + " " + hoy.getYear();
                return new PanelMes(metodos, top, objetivo, alcanzado, label);
            });
        } catch (Exception e) {
            System.err.println("[VentasConsulta] dashboardMes: " + e.getMessage());
            return new PanelMes(new LinkedHashMap<>(), new ArrayList<>(), null, BigDecimal.ZERO, "");
        }
    }

    // ====================================================================
    //   Helpers de ventana temporal y agrupación
    // ====================================================================
    private static LocalDateTime inicioDe(String rango) {
        LocalDate hoy = LocalDate.now();
        switch (rango == null ? "" : rango) {
            case SEMANA: return hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            case MES:    return hoy.withDayOfMonth(1).atStartOfDay();
            case ANIO:   return hoy.withDayOfYear(1).atStartOfDay();
            case HIST:   return LocalDate.of(2000, 1, 1).atStartOfDay();
            default:     return hoy.atStartOfDay(); // DIA (y rango "HOY" de la lista)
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
    private static Map<String, Double> agrupar(String rango, List<VentaDAO.Punto> puntos) {
        switch (rango == null ? "" : rango) {
            case SEMANA: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String d : DIAS) m.put(d, 0.0);
                for (VentaDAO.Punto p : puntos) {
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
                for (VentaDAO.Punto p : puntos) {
                    int k = ((p.fecha.getDayOfMonth() - 1) / 7) + 1;
                    m.merge("Sem " + k, p.total.doubleValue(), Double::sum);
                }
                return m;
            }
            case ANIO: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String mes : MESES) m.put(mes, 0.0);
                for (VentaDAO.Punto p : puntos)
                    m.merge(MESES[p.fecha.getMonthValue() - 1], p.total.doubleValue(), Double::sum);
                return m;
            }
            case HIST: {
                TreeMap<Integer, Double> porAnio = new TreeMap<>();
                for (VentaDAO.Punto p : puntos)
                    porAnio.merge(p.fecha.getYear(), p.total.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (Map.Entry<Integer, Double> e : porAnio.entrySet())
                    m.put(String.valueOf(e.getKey()), e.getValue());
                return m;
            }
            default: { // DIA — por hora, sobre el rango de horas observado
                TreeMap<Integer, Double> porHora = new TreeMap<>();
                for (VentaDAO.Punto p : puntos)
                    porHora.merge(p.fecha.getHour(), p.total.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                if (porHora.isEmpty()) return m;
                for (int h = porHora.firstKey(); h <= porHora.lastKey(); h++)
                    m.put(String.format("%02dh", h), porHora.getOrDefault(h, 0.0));
                return m;
            }
        }
    }

    private static String tituloSerie(String rango) {
        switch (rango == null ? "" : rango) {
            case SEMANA: return "Ventas de la semana";
            case MES:    return "Ventas del mes";
            case ANIO:   return "Ventas del año";
            case HIST:   return "Ventas históricas";
            default:     return "Ventas de hoy";
        }
    }

    private static SerieKpis vacio(String rango) {
        return new SerieKpis(tituloSerie(rango), new ArrayList<>(), new ArrayList<>(),
            BigDecimal.ZERO, BigDecimal.ZERO, 0, 0, new LinkedHashMap<>(), new ArrayList<>());
    }
}

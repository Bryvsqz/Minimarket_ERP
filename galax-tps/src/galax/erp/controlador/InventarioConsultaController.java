package galax.erp.controlador;

import galax.erp.dominio.BajaInventario;
import galax.erp.dominio.Categoria;
import galax.erp.dominio.Lote;
import galax.erp.dominio.Producto;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.BajaInventarioDAO;
import galax.erp.persistencia.dao.CategoriaDAO;
import galax.erp.persistencia.dao.LoteDAO;
import galax.erp.persistencia.dao.MovimientoStockDAO;
import galax.erp.persistencia.dao.MovimientoStockDAO.PuntoMov;
import galax.erp.persistencia.dao.ProductoDAO;
import galax.erp.persistencia.dao.ProductoDAO.FilaValorizacion;
import galax.erp.persistencia.dao.VentaDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * InventarioConsultaController — lado de LECTURA del módulo Inventario / Almacén:
 * alimenta el dashboard (Resumen), la valorización (RF-INV-02) y la sugerencia de
 * reposición (RF-INV-04). Es de solo consulta (no transacciona); las operaciones
 * (catálogo, ingreso, bajas) siguen en InventarioController.
 *
 * Reusa el mismo esquema de rangos temporales que VentasConsultaController para que
 * los dashboards de módulo se comporten igual (Día / Semana / Mes / Año / Histórico).
 */
public class InventarioConsultaController {

    public static final String DIA = "DIA", SEMANA = "SEMANA", MES = "MES",
                               ANIO = "ANIO", HIST = "HIST";

    private static final String[] DIAS  = {"Lun","Mar","Mié","Jue","Vie","Sáb","Dom"};
    private static final String[] MESES = {"Ene","Feb","Mar","Abr","May","Jun",
                                           "Jul","Ago","Sep","Oct","Nov","Dic"};

    private static final int DIAS_ALERTA = 30;

    private static final ProductoDAO        prodDAO = new ProductoDAO();
    private static final LoteDAO            loteDAO = new LoteDAO();
    private static final VentaDAO           ventaDAO = new VentaDAO();
    private static final MovimientoStockDAO movDAO  = new MovimientoStockDAO();
    private static final BajaInventarioDAO  bajaDAO = new BajaInventarioDAO();
    private static final CategoriaDAO       catDAO  = new CategoriaDAO();

    // ====================================================================
    //   DTOs hacia la vista
    // ====================================================================

    /**
     * KPIs + listas del dashboard de inventario (pestaña Resumen). NO incluye la
     * sugerencia de reposición: esa la calcula el dashboard aparte con la config
     * compartida (ventana de consumo / horizonte), para que coincida con la pestaña
     * Reposición. Ver {@link #sugerenciasReposicion}.
     */
    public static class ResumenInventario {
        public final BigDecimal valorInventario;
        public final int productosActivos;
        public final int bajoStock;
        public final int porVencer30;
        public final List<FilaValorizacion> valorPorCategoria;
        public final List<LoteAviso> proximosVencer;
        ResumenInventario(BigDecimal valorInventario, int productosActivos, int bajoStock, int porVencer30,
                          List<FilaValorizacion> valorPorCategoria, List<LoteAviso> proximosVencer) {
            this.valorInventario = valorInventario; this.productosActivos = productosActivos;
            this.bajoStock = bajoStock; this.porVencer30 = porVencer30;
            this.valorPorCategoria = valorPorCategoria; this.proximosVencer = proximosVencer;
        }
    }

    /** Serie temporal de entradas (compras) vs. salidas (ventas) en unidades, por rango. */
    public static class SerieMovimientos {
        public final String titulo;
        public final List<String> labels;
        public final List<Double> entradas;
        public final List<Double> salidas;
        SerieMovimientos(String titulo, List<String> labels, List<Double> entradas, List<Double> salidas) {
            this.titulo = titulo; this.labels = labels; this.entradas = entradas; this.salidas = salidas;
        }
    }

    /** Aviso de lote por vencer/vencido (nombre del producto + lote + stock + días). */
    public static class LoteAviso {
        public final String nombre;
        public final String numeroLote;
        public final int stock;
        public final long dias;        // < 0 = vencido; >= 0 = días para vencer
        LoteAviso(String nombre, String numeroLote, int stock, long dias) {
            this.nombre = nombre; this.numeroLote = numeroLote; this.stock = stock; this.dias = dias;
        }
    }

    /** Fila de la sugerencia de reposición (RF-INV-04). */
    public static class FilaReposicion {
        public final int idProducto;
        public final String nombre;
        public final int stock;
        public final int stockMinimo;
        public final double consumoSemana;   // unidades/semana (rotación)
        public final int coberturaDias;      // días que cubre el stock al ritmo actual
        public final int sugerido;           // unidades a reponer (0 = no requiere)
        FilaReposicion(int idProducto, String nombre, int stock, int stockMinimo,
                       double consumoSemana, int coberturaDias, int sugerido) {
            this.idProducto = idProducto; this.nombre = nombre; this.stock = stock;
            this.stockMinimo = stockMinimo; this.consumoSemana = consumoSemana;
            this.coberturaDias = coberturaDias; this.sugerido = sugerido;
        }
    }

    /** Pérdidas valorizadas del mes en curso por motivo (RF-INV-03), a costo unitario × cantidad. */
    public static class PerdidasMes {
        public final BigDecimal vencido, danado, merma, total;
        PerdidasMes(BigDecimal vencido, BigDecimal danado, BigDecimal merma, BigDecimal total) {
            this.vencido = vencido; this.danado = danado; this.merma = merma; this.total = total;
        }
    }

    // ====================================================================
    //   Bajas (RF-INV-03) — pérdida valorizada del mes por motivo
    // ====================================================================

    public static PerdidasMes perdidasMes(String token) {
        BigDecimal z = BigDecimal.ZERO;
        if (!GestorSesion.esValido(token)) return new PerdidasMes(z, z, z, z);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<BajaInventario> bajas = bajaDAO.listar(conn);
                LocalDate hoy = LocalDate.now();
                BigDecimal vencido = BigDecimal.ZERO, danado = BigDecimal.ZERO, merma = BigDecimal.ZERO;
                for (BajaInventario b : bajas) {
                    if (b.getFechaHora() == null) continue;
                    LocalDate f = b.getFechaHora().toLocalDate();
                    if (f.getYear() != hoy.getYear() || f.getMonthValue() != hoy.getMonthValue()) continue;
                    BigDecimal costoTotal = b.getCostoUnitario().multiply(BigDecimal.valueOf(b.getCantidad()));
                    switch (b.getMotivo()) {
                        case BajaInventario.VENCIDO: vencido = vencido.add(costoTotal); break;
                        case BajaInventario.DANADO:  danado  = danado.add(costoTotal);  break;
                        case BajaInventario.MERMA:   merma   = merma.add(costoTotal);   break;
                    }
                }
                return new PerdidasMes(vencido, danado, merma, vencido.add(danado).add(merma));
            });
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] perdidasMes: " + e.getMessage());
            return new PerdidasMes(z, z, z, z);
        }
    }

    // ====================================================================
    //   Valorización (RF-INV-02)
    // ====================================================================

    public static List<FilaValorizacion> valorizacionPorCategoria(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> prodDAO.valorizacionPorCategoria(conn));
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] valorizacion: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static BigDecimal valorTotalInventario(String token) {
        if (!GestorSesion.esValido(token)) return BigDecimal.ZERO;
        try {
            return BaseDAO.enTransaccion(conn -> prodDAO.valorTotalInventario(conn));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    /** Valorización por categoría + total a una FECHA DE CORTE (RF-INV-02). */
    public static class ValorizacionFecha {
        public final List<FilaValorizacion> filas;
        public final BigDecimal total;
        ValorizacionFecha(List<FilaValorizacion> filas, BigDecimal total) {
            this.filas = filas; this.total = total;
        }
    }

    /**
     * Valorización del inventario a la {@code corte} indicada, valorizada a costo
     * promedio. El STOCK a esa fecha se reconstruye del audit trail (stock actual menos
     * los movimientos posteriores a la fecha); el costo usado es el costo promedio
     * vigente (media ponderada del producto). Si {@code corte} es hoy o futura, equivale
     * a la valorización actual (no hay movimientos posteriores que descontar).
     */
    public static ValorizacionFecha valorizacionAFecha(String token, LocalDate corte) {
        if (!GestorSesion.esValido(token)) return new ValorizacionFecha(new ArrayList<>(), BigDecimal.ZERO);
        try {
            return BaseDAO.enTransaccion(conn -> {
                boolean esHoyOFutura = !corte.isBefore(LocalDate.now());
                Map<Integer, Integer> delta = esHoyOFutura
                    ? new HashMap<>()
                    : movDAO.deltaDesde(conn, corte.plusDays(1).atStartOfDay());

                Map<Integer, String> catNombre = new HashMap<>();
                for (Categoria c : catDAO.listar(conn)) catNombre.put(c.getId(), c.getNombre());

                // Acumulado por categoría (orden estable por nombre; luego se reordena por valor).
                Map<String, long[]> unidadesPorCat = new HashMap<>();     // [productos, unidades]
                Map<String, BigDecimal> valorPorCat = new HashMap<>();
                for (Producto p : prodDAO.listarActivos(conn)) {
                    int stockCorte = p.getStock() - delta.getOrDefault(p.getId(), 0);
                    if (stockCorte < 0) stockCorte = 0;                   // el producto aún no existía / sin stock
                    BigDecimal valor = p.getCostoPromedio().multiply(BigDecimal.valueOf(stockCorte));
                    String cat = catNombre.getOrDefault(p.getIdCategoria(), "Categoría " + p.getIdCategoria());
                    long[] acc = unidadesPorCat.computeIfAbsent(cat, k -> new long[2]);
                    acc[0]++;                       // productos activos de la categoría
                    acc[1] += stockCorte;           // unidades a la fecha
                    valorPorCat.merge(cat, valor, BigDecimal::add);
                }

                List<FilaValorizacion> filas = new ArrayList<>();
                BigDecimal total = BigDecimal.ZERO;
                for (Map.Entry<String, BigDecimal> e : valorPorCat.entrySet()) {
                    long[] acc = unidadesPorCat.get(e.getKey());
                    filas.add(new FilaValorizacion(e.getKey(), (int) acc[0], acc[1], e.getValue()));
                    total = total.add(e.getValue());
                }
                filas.sort((a, b) -> {
                    int c = b.valor.compareTo(a.valor);
                    return c != 0 ? c : a.categoria.compareTo(b.categoria);
                });
                return new ValorizacionFecha(filas, total);
            });
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] valorizacionAFecha: " + e.getMessage());
            return new ValorizacionFecha(new ArrayList<>(), BigDecimal.ZERO);
        }
    }

    // ====================================================================
    //   Dashboard — Resumen (KPIs + listas)
    // ====================================================================

    public static ResumenInventario resumen(String token) {
        if (!GestorSesion.esValido(token))
            return new ResumenInventario(BigDecimal.ZERO, 0, 0, 0,
                new ArrayList<>(), new ArrayList<>());
        try {
            return BaseDAO.enTransaccion(conn -> {
                BigDecimal valor = prodDAO.valorTotalInventario(conn);
                int activos = prodDAO.contarActivos(conn);

                List<Producto> productos = prodDAO.listarActivos(conn);
                int bajoStock = 0;
                Map<Integer, String> nombres = new HashMap<>();
                for (Producto p : productos) {
                    nombres.put(p.getId(), p.getNombre());
                    if (p.getStock() <= p.getStockMinimo()) bajoStock++;
                }

                List<Lote> lotes = loteDAO.listarProximosVencer(conn, DIAS_ALERTA);
                LocalDate hoy = LocalDate.now();
                List<LoteAviso> avisos = new ArrayList<>();
                for (Lote l : lotes) {
                    long dias = hoy.until(l.getFechaVencimiento(), ChronoUnit.DAYS);
                    avisos.add(new LoteAviso(
                        nombres.getOrDefault(l.getIdProducto(), "Producto " + l.getIdProducto()),
                        l.getNumeroLote(), l.getStockLote(), dias));
                    if (avisos.size() >= 6) break;
                }

                List<FilaValorizacion> valorCat = prodDAO.valorizacionPorCategoria(conn);

                return new ResumenInventario(valor, activos, bajoStock,
                    avisos.size() > 0 ? contarPorVencer(lotes) : 0, valorCat, avisos);
            });
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] resumen: " + e.getMessage());
            return new ResumenInventario(BigDecimal.ZERO, 0, 0, 0,
                new ArrayList<>(), new ArrayList<>());
        }
    }

    /** Lotes que vencen en ≤ 30 días sin contar los ya vencidos (KPI "Por vencer ≤ 30d"). */
    private static int contarPorVencer(List<Lote> lotes) {
        LocalDate hoy = LocalDate.now();
        int n = 0;
        for (Lote l : lotes) {
            long dias = hoy.until(l.getFechaVencimiento(), ChronoUnit.DAYS);
            if (dias >= 0 && dias <= DIAS_ALERTA) n++;
        }
        return n;
    }

    // ====================================================================
    //   Dashboard — serie entradas vs. salidas por rango
    // ====================================================================

    public static SerieMovimientos serieEntradasSalidas(String token, String rango) {
        String titulo = "Entradas vs. salidas de stock (unidades)";
        if (!GestorSesion.esValido(token))
            return new SerieMovimientos(titulo, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        final LocalDateTime desde = inicioDe(rango);
        final LocalDateTime hasta = finDe(rango);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<PuntoMov> movs = movDAO.movimientosEnRango(conn, desde, hasta);
                List<String> labels = etiquetasDe(rango, movs);
                Map<String, Double> ent = ceros(labels);
                Map<String, Double> sal = ceros(labels);
                for (PuntoMov m : movs) {
                    String k = claveDe(rango, m.fecha);
                    if (!ent.containsKey(k)) continue;
                    if (m.entrada) ent.merge(k, (double) m.cantidad, Double::sum);
                    else           sal.merge(k, (double) m.cantidad, Double::sum);
                }
                return new SerieMovimientos(titulo, labels,
                    new ArrayList<>(ent.values()), new ArrayList<>(sal.values()));
            });
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] serieEntradasSalidas: " + e.getMessage());
            return new SerieMovimientos(titulo, new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

    // ====================================================================
    //   Reposición (RF-INV-04)
    // ====================================================================

    /**
     * Sugerencia de reposición por rotación. {@code semanasConsumo}: ventana del consumo
     * histórico; {@code semanasCubrir}: horizonte que debe cubrir el stock. Devuelve solo
     * productos CON rotación (consumo > 0), ordenados por cobertura ascendente (urgentes
     * primero). El "sugerido" es 0 cuando el stock ya cubre el horizonte.
     */
    public static List<FilaReposicion> sugerenciasReposicion(String token, int semanasConsumo, int semanasCubrir) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn ->
                calcularReposicion(conn, prodDAO.listarActivos(conn), semanasConsumo, semanasCubrir));
        } catch (Exception e) {
            System.err.println("[InventarioConsulta] sugerenciasReposicion: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    /** Núcleo del cálculo de reposición (compartido por el Resumen y la pestaña Reposición). */
    private static List<FilaReposicion> calcularReposicion(java.sql.Connection conn, List<Producto> productos,
            int semanasConsumo, int semanasCubrir) throws java.sql.SQLException {
        int semCons = Math.max(1, semanasConsumo);
        int semCubrir = Math.max(1, semanasCubrir);
        LocalDateTime desde = LocalDate.now().minusWeeks(semCons).atStartOfDay();
        Map<Integer, Integer> consumo = ventaDAO.consumoPorProducto(conn, desde);

        List<FilaReposicion> filas = new ArrayList<>();
        for (Producto p : productos) {
            int vendido = consumo.getOrDefault(p.getId(), 0);
            double consumoSemana = vendido / (double) semCons;
            if (consumoSemana <= 0) continue;                  // sin rotación: no se sugiere
            double consumoDia = consumoSemana / 7.0;
            int cobertura = consumoDia > 0 ? (int) Math.floor(p.getStock() / consumoDia) : Integer.MAX_VALUE;
            double demanda = consumoSemana * semCubrir;
            int sugerido = demanda > p.getStock() ? (int) Math.ceil(demanda - p.getStock()) : 0;
            filas.add(new FilaReposicion(p.getId(), p.getNombre(), p.getStock(), p.getStockMinimo(),
                consumoSemana, cobertura, sugerido));
        }
        filas.sort((a, b) -> Integer.compare(a.coberturaDias, b.coberturaDias));
        return filas;
    }

    // ====================================================================
    //   Helpers de ventana temporal y agrupación (espejo de VentasConsulta)
    // ====================================================================

    private static LocalDateTime inicioDe(String rango) {
        LocalDate hoy = LocalDate.now();
        switch (rango == null ? "" : rango) {
            case SEMANA: return hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay();
            case MES:    return hoy.withDayOfMonth(1).atStartOfDay();
            case ANIO:   return hoy.withDayOfYear(1).atStartOfDay();
            case HIST:   return LocalDate.of(2000, 1, 1).atStartOfDay();
            default:     return hoy.atStartOfDay();
        }
    }

    private static LocalDateTime finDe(String rango) {
        LocalDate hoy = LocalDate.now();
        switch (rango == null ? "" : rango) {
            case SEMANA: return hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusDays(7).atStartOfDay();
            case MES:    return hoy.withDayOfMonth(1).plusMonths(1).atStartOfDay();
            case ANIO:   return hoy.withDayOfYear(1).plusYears(1).atStartOfDay();
            case HIST:   return hoy.plusDays(1).atStartOfDay();
            default:     return hoy.plusDays(1).atStartOfDay();
        }
    }

    /** Clave (bucket) de una fecha según el rango: día de semana, semana del mes, mes, año u hora. */
    private static String claveDe(String rango, LocalDateTime f) {
        switch (rango == null ? "" : rango) {
            case SEMANA: return DIAS[f.getDayOfWeek().getValue() - 1];
            case MES:    return "Sem " + (((f.getDayOfMonth() - 1) / 7) + 1);
            case ANIO:   return MESES[f.getMonthValue() - 1];
            case HIST:   return String.valueOf(f.getYear());
            default:     return String.format("%02dh", f.getHour());
        }
    }

    /** Etiquetas ordenadas del eje X según el rango (fijas; DIA/HIST se derivan de los datos). */
    private static List<String> etiquetasDe(String rango, List<PuntoMov> movs) {
        switch (rango == null ? "" : rango) {
            case SEMANA: return new ArrayList<>(Arrays.asList(DIAS));
            case MES: {
                List<String> l = new ArrayList<>();
                int semanas = (int) Math.ceil(LocalDate.now().lengthOfMonth() / 7.0);
                for (int k = 1; k <= semanas; k++) l.add("Sem " + k);
                return l;
            }
            case ANIO: return new ArrayList<>(Arrays.asList(MESES));
            case HIST: {
                TreeSet<Integer> anios = new TreeSet<>();
                for (PuntoMov m : movs) anios.add(m.fecha.getYear());
                List<String> l = new ArrayList<>();
                for (int a : anios) l.add(String.valueOf(a));
                return l;
            }
            default: { // DIA: rango de horas observado
                TreeSet<Integer> horas = new TreeSet<>();
                for (PuntoMov m : movs) horas.add(m.fecha.getHour());
                List<String> l = new ArrayList<>();
                if (horas.isEmpty()) return l;
                for (int h = horas.first(); h <= horas.last(); h++) l.add(String.format("%02dh", h));
                return l;
            }
        }
    }

    private static Map<String, Double> ceros(List<String> labels) {
        LinkedHashMap<String, Double> m = new LinkedHashMap<>();
        for (String s : labels) m.put(s, 0.0);
        return m;
    }
}

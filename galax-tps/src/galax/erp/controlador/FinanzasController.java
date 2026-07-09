package galax.erp.controlador;

import galax.erp.dominio.Gasto;
import galax.erp.dominio.Presupuesto;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.FinanzasDAO;
import galax.erp.persistencia.dao.FinanzasDAO.FilaLibroCompra;
import galax.erp.persistencia.dao.FinanzasDAO.FilaLibroVenta;
import galax.erp.persistencia.dao.FinanzasDAO.PuntoFlujo;
import galax.erp.persistencia.dao.GastoDAO;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.persistencia.dao.PresupuestoDAO;
import galax.erp.persistencia.dao.ProductoDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * FinanzasController — lógica de negocio del módulo Finanzas / Contabilidad (M4).
 * Cubre: estado de resultados (RF-FIN-01), gastos operativos (RF-FIN-02),
 * flujo de caja (RF-FIN-03), presupuesto vs. ejecución (RF-FIN-04) y los
 * reportes DERIVADOS de los datos ya capturados (libros de ventas/compras,
 * informe de IGV, renta estimada e indicadores financieros). Sin doble partida:
 * la contabilidad se deriva, no se asienta.
 */
public class FinanzasController {

    // ── Resultado genérico ────────────────────────────────────────────────────

    public static class ResultadoFinanzas {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA }
        private final Estado estado;
        private final String mensaje;
        private final Object datos;

        ResultadoFinanzas(Estado e, String m, Object d) { estado = e; mensaje = m; datos = d; }

        public Estado getEstado()   { return estado; }
        public String getMensaje()  { return mensaje; }
        public Object getDatos()    { return datos; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }

        static ResultadoFinanzas ok(String m)           { return new ResultadoFinanzas(Estado.EXITO, m, null); }
        static ResultadoFinanzas ok(String m, Object d) { return new ResultadoFinanzas(Estado.EXITO, m, d); }
        static ResultadoFinanzas error(Estado e, String m) { return new ResultadoFinanzas(e, m, null); }
    }

    // ── DAOs ─────────────────────────────────────────────────────────────────

    private static final GastoDAO       gastoDAO  = new GastoDAO();
    private static final PresupuestoDAO presDAO   = new PresupuestoDAO();
    private static final FinanzasDAO    finDAO    = new FinanzasDAO();
    private static final ParametroDAO   paramDAO  = new ParametroDAO();
    private static final ProductoDAO    prodDAO   = new ProductoDAO();

    // ── Tasas fiscales (parámetros con default si no están sembrados) ────────

    private static final BigDecimal IGV_DEFAULT   = new BigDecimal("0.18");   // IGV Perú 18 %
    private static final BigDecimal RENTA_DEFAULT = new BigDecimal("0.295");  // renta 29.5 %

    public static BigDecimal tasaIgv() {
        try { return BaseDAO.enTransaccion(conn -> paramDAO.buscarDecimal(conn, "tasa_igv")); }
        catch (Exception e) { return IGV_DEFAULT; }
    }

    public static BigDecimal tasaRenta() {
        try { return BaseDAO.enTransaccion(conn -> paramDAO.buscarDecimal(conn, "tasa_renta")); }
        catch (Exception e) { return RENTA_DEFAULT; }
    }

    // ── Períodos disponibles ──────────────────────────────────────────────────

    /**
     * Lista los últimos N períodos 'YYYY-MM' hasta el mes actual, en orden descendente.
     */
    public static List<String> periodosRecientes(int cantidad) {
        List<String> lista = new ArrayList<>();
        YearMonth actual = YearMonth.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        for (int i = 0; i < cantidad; i++)
            lista.add(actual.minusMonths(i).format(fmt));
        return lista;
    }

    /** Período actual como 'YYYY-MM'. */
    public static String periodoActual() {
        return YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
    }

    // ── RF-FIN-01: Estado de resultados ──────────────────────────────────────

    /**
     * DTO para el estado de resultados del período.
     */
    public static class EstadoResultados {
        public final BigDecimal ventasNetas;
        public final BigDecimal costo;
        public final BigDecimal margenBruto;
        public final BigDecimal gastos;
        public final BigDecimal resultado;
        public final List<Object[]> porCategoria; // [categoria, ventaNeta, costo, margenBruto]

        EstadoResultados(BigDecimal vn, BigDecimal c, BigDecimal mb,
                         BigDecimal g, List<Object[]> pc) {
            ventasNetas  = vn;
            costo        = c;
            margenBruto  = mb;
            gastos       = g;
            resultado    = mb.subtract(g);
            porCategoria = pc;
        }

        public BigDecimal pctMargen() {
            if (ventasNetas.signum() == 0) return BigDecimal.ZERO;
            return margenBruto.multiply(new BigDecimal("100"))
                              .divide(ventasNetas, 1, RoundingMode.HALF_UP);
        }
    }

    public static EstadoResultados obtenerEstadoResultados(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> {
                BigDecimal[] totales = finDAO.totalesEstadoResultados(conn, periodo);
                List<Object[]> porCat = finDAO.margenPorCategoria(conn, periodo);
                BigDecimal gastoTotal = gastoDAO.totalPorPeriodo(conn, periodo);
                return new EstadoResultados(totales[0], totales[1], totales[2], gastoTotal, porCat);
            });
        } catch (Exception e) { return null; }
    }

    /** Caja del día (efectivo + digital), para el KPI del dashboard del Gerente. */
    public static BigDecimal[] cajaDelDia(String token) {
        if (!GestorSesion.esValido(token)) return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO};
        try {
            return BaseDAO.enTransaccion(conn -> {
                BigDecimal efectivo = BigDecimal.ZERO, digital = BigDecimal.ZERO;
                for (Object[] fila : finDAO.ingresosPorMetodoDia(conn, LocalDate.now())) {
                    if ("EFECTIVO".equals(fila[0])) efectivo = (BigDecimal) fila[1];
                    else digital = (BigDecimal) fila[1];
                }
                return new BigDecimal[]{efectivo, digital};
            });
        } catch (Exception e) { return new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO}; }
    }

    /** Detalle por producto de una categoría (fila expandida de "Margen por categoría"). */
    public static List<Object[]> margenPorProducto(String token, String periodo, String categoria) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> finDAO.margenPorProducto(conn, periodo, categoria));
        } catch (Exception e) { return List.of(); }
    }

    // ── RF-FIN-02: Gastos operativos ─────────────────────────────────────────

    public static List<Gasto> listarGastos(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> gastoDAO.listarPorPeriodo(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    public static List<Object[]> sumasGastoPorCategoria(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> gastoDAO.sumasPorCategoria(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    public static ResultadoFinanzas registrarGasto(String token, String categoria,
                                                   BigDecimal monto, LocalDate fecha,
                                                   String descripcion, String medioPago) {
        if (!GestorSesion.esValido(token))
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.NO_AUTORIZADO, "Sesión inválida.");
        try {
            int idUsuario = GestorSesion.getUsuario(token).getId();
            return BaseDAO.enTransaccion(conn -> {
                Gasto g = new Gasto();
                g.setCategoria(categoria);
                g.setMonto(monto);
                g.setFecha(fecha);
                g.setDescripcion(descripcion);
                g.setMedioPago(medioPago);
                g.setIdUsuario(idUsuario);
                gastoDAO.crear(conn, g);
                return ResultadoFinanzas.ok("Gasto registrado correctamente.");
            });
        } catch (IllegalArgumentException e) {
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.DATO_INVALIDO, e.getMessage());
        } catch (Exception e) {
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.ERROR_SISTEMA,
                "Error al registrar gasto: " + e.getMessage());
        }
    }

    // ── RF-FIN-03: Flujo de caja ─────────────────────────────────────────────

    /**
     * DTO del flujo de caja del período.
     */
    public static class FlujoCaja {
        public final BigDecimal ingresosEfectivo;
        public final BigDecimal ingresosDigital;
        public final BigDecimal egresosComprasEfectivo;
        public final BigDecimal egresosComprasTransferencia;
        public final BigDecimal egresosGastosEfectivo;
        public final BigDecimal egresosGastosDigital;
        public final BigDecimal egresosGastos;

        public BigDecimal totalIngresos() { return ingresosEfectivo.add(ingresosDigital); }
        public BigDecimal totalEgresosCompras() {
            return egresosComprasEfectivo.add(egresosComprasTransferencia);
        }
        public BigDecimal totalEgresos() { return totalEgresosCompras().add(egresosGastos); }
        public BigDecimal saldoNeto()    { return totalIngresos().subtract(totalEgresos()); }

        FlujoCaja(BigDecimal ie, BigDecimal id,
                  BigDecimal ece, BigDecimal ect, BigDecimal egEf, BigDecimal egDig) {
            ingresosEfectivo             = ie;
            ingresosDigital              = id;
            egresosComprasEfectivo       = ece;
            egresosComprasTransferencia  = ect;
            egresosGastosEfectivo        = egEf;
            egresosGastosDigital         = egDig;
            egresosGastos                = egEf.add(egDig);
        }
    }

    public static FlujoCaja obtenerFlujoCaja(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> {
                // Ingresos por ventas desglosados por método
                BigDecimal ie = BigDecimal.ZERO, id = BigDecimal.ZERO;
                for (Object[] fila : finDAO.ingresosPorMetodo(conn, periodo)) {
                    String metodo = (String) fila[0];
                    BigDecimal total = (BigDecimal) fila[1];
                    if ("EFECTIVO".equals(metodo)) ie = total;
                    else                           id = id.add(total);
                }
                // Egresos por pagos CxP desglosados por método
                BigDecimal ece = BigDecimal.ZERO, ect = BigDecimal.ZERO;
                for (Object[] fila : finDAO.egresosPagosPorMetodo(conn, periodo)) {
                    String metodo = (String) fila[0];
                    BigDecimal total = (BigDecimal) fila[1];
                    if ("EFECTIVO".equals(metodo)) ece = total;
                    else                           ect = ect.add(total);
                }
                // Egresos por gastos operativos, desglosados por medio de pago
                BigDecimal egEf = BigDecimal.ZERO, egDig = BigDecimal.ZERO;
                for (Object[] fila : gastoDAO.sumasPorMedio(conn, periodo)) {
                    String medio = (String) fila[0];
                    BigDecimal total = (BigDecimal) fila[1];
                    if (Gasto.MEDIO_EFECTIVO.equals(medio)) egEf = total;
                    else                                    egDig = egDig.add(total);
                }
                return new FlujoCaja(ie, id, ece, ect, egEf, egDig);
            });
        } catch (Exception e) { return null; }
    }

    // ── RF-FIN-04: Presupuesto vs. ejecución ─────────────────────────────────

    /**
     * DTO de una línea de presupuesto vs. ejecución.
     */
    public static class LineaPresupuesto {
        public final String    categoria;
        public final BigDecimal presupuestado;
        public final BigDecimal ejecutado;

        public BigDecimal desviacion()   { return ejecutado.subtract(presupuestado); }
        public int        pctAvance()    {
            if (presupuestado.signum() == 0) return ejecutado.signum() > 0 ? 999 : 0;
            return ejecutado.multiply(BigDecimal.valueOf(100))
                            .divide(presupuestado, 0, RoundingMode.HALF_UP).intValue();
        }
        /** "Excedido" si pctAvance > 100, "Por superar" si >= 90, "En meta" si < 90 */
        public String estado() {
            int pct = pctAvance();
            if (pct > 100) return "Excedido";
            if (pct >= 90) return "Por superar";
            return "En meta";
        }

        LineaPresupuesto(String c, BigDecimal p, BigDecimal e) {
            categoria     = c;
            presupuestado = p;
            ejecutado     = e;
        }
    }

    public static List<LineaPresupuesto> obtenerPresupuesto(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Presupuesto> presupuestos = presDAO.listarPorPeriodo(conn, periodo);
                List<Object[]>    sumas        = gastoDAO.sumasPorCategoria(conn, periodo);

                List<LineaPresupuesto> resultado = new ArrayList<>();
                for (String cat : Gasto.CATEGORIAS) {
                    BigDecimal pres = presupuestos.stream()
                        .filter(p -> cat.equals(p.getCategoria()))
                        .map(Presupuesto::getMonto)
                        .findFirst().orElse(BigDecimal.ZERO);
                    BigDecimal ejec = sumas.stream()
                        .filter(r -> cat.equals(r[0]))
                        .map(r -> (BigDecimal) r[1])
                        .findFirst().orElse(BigDecimal.ZERO);
                    resultado.add(new LineaPresupuesto(cat, pres, ejec));
                }
                return resultado;
            });
        } catch (Exception e) { return List.of(); }
    }

    /** Solo el GERENTE puede definir o actualizar presupuestos. */
    public static ResultadoFinanzas definirPresupuesto(String token, String periodo,
                                                       String categoria, BigDecimal monto) {
        if (!GestorSesion.esValido(token))
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.NO_AUTORIZADO, "Sesión inválida.");
        var usuario = GestorSesion.getUsuario(token);
        if (!usuario.esGerente())
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.NO_AUTORIZADO,
                "Solo el Gerente puede definir presupuestos.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Presupuesto p = new Presupuesto();
                p.setPeriodo(periodo);
                p.setCategoria(categoria);
                p.setMonto(monto);
                p.setIdGerente(usuario.getId());
                presDAO.upsert(conn, p);
                return ResultadoFinanzas.ok("Presupuesto actualizado correctamente.");
            });
        } catch (IllegalArgumentException e) {
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.DATO_INVALIDO, e.getMessage());
        } catch (Exception e) {
            return ResultadoFinanzas.error(ResultadoFinanzas.Estado.ERROR_SISTEMA,
                "Error al guardar presupuesto: " + e.getMessage());
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Dashboard del módulo: serie ingresos vs. egresos por rango
    // ══════════════════════════════════════════════════════════════════════

    public static final String DIA = "DIA", SEMANA = "SEMANA", MES = "MES",
                               ANIO = "ANIO", HIST = "HIST";

    private static final String[] DIAS  = {"Lun","Mar","Mié","Jue","Vie","Sáb","Dom"};
    private static final String[] MESES = {"Ene","Feb","Mar","Abr","May","Jun",
                                           "Jul","Ago","Sep","Oct","Nov","Dic"};

    /** Serie del gráfico "Ingresos vs. egresos" (mismos cubos para ambas curvas). */
    public static class SerieFlujo {
        public final List<String> labels;
        public final List<Double> ingresos;
        public final List<Double> egresos;
        SerieFlujo(List<String> labels, List<Double> ingresos, List<Double> egresos) {
            this.labels = labels; this.ingresos = ingresos; this.egresos = egresos;
        }
    }

    public static SerieFlujo serieIngresosEgresos(String token, String rango) {
        if (!GestorSesion.esValido(token))
            return new SerieFlujo(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        final LocalDateTime desde = inicioDe(rango);
        final LocalDateTime hasta = finDe(rango);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<PuntoFlujo> ing = finDAO.puntosIngresos(conn, desde, hasta);
                List<PuntoFlujo> egr = finDAO.puntosEgresos(conn, desde, hasta);
                // Cubos COMPARTIDOS: primero se decide el eje con ambos flujos y luego
                // se rellena cada curva, para que las dos series queden alineadas.
                Map<String, Double> bIng = agrupar(rango, ing);
                Map<String, Double> bEgr = agrupar(rango, egr);
                java.util.LinkedHashSet<String> ejes = new java.util.LinkedHashSet<>();
                ejes.addAll(bIng.keySet());
                ejes.addAll(bEgr.keySet());
                List<String> labels = new ArrayList<>(ejes);
                // DIA ("07h"…"23h", incluido el default rango==null) e HIST ("2024"…"2026")
                // no vienen de un cubo prellenado en orden: la unión de ambos flujos puede
                // quedar desordenada. SEMANA/MES/ANIO ya están en orden natural y no se tocan.
                boolean esDiaODefault = rango == null || DIA.equals(rango);
                if (esDiaODefault || HIST.equals(rango)) java.util.Collections.sort(labels);
                List<Double> vIng = new ArrayList<>(), vEgr = new ArrayList<>();
                for (String l : labels) {
                    vIng.add(bIng.getOrDefault(l, 0.0));
                    vEgr.add(bEgr.getOrDefault(l, 0.0));
                }
                return new SerieFlujo(labels, vIng, vEgr);
            });
        } catch (Exception e) {
            System.err.println("[Finanzas] serieIngresosEgresos: " + e.getMessage());
            return new SerieFlujo(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        }
    }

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

    /** Agrupa los puntos en los "cubos" del rango (misma mecánica que Ventas/Compras). */
    private static Map<String, Double> agrupar(String rango, List<PuntoFlujo> puntos) {
        switch (rango == null ? "" : rango) {
            case SEMANA: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String d : DIAS) m.put(d, 0.0);
                for (PuntoFlujo p : puntos)
                    m.merge(DIAS[p.fecha.getDayOfWeek().getValue() - 1], p.monto.doubleValue(), Double::sum);
                return m;
            }
            case MES: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                int dim = LocalDate.now().lengthOfMonth();
                int semanas = (int) Math.ceil(dim / 7.0);
                for (int k = 1; k <= semanas; k++) m.put("Sem " + k, 0.0);
                for (PuntoFlujo p : puntos)
                    m.merge("Sem " + (((p.fecha.getDayOfMonth() - 1) / 7) + 1), p.monto.doubleValue(), Double::sum);
                return m;
            }
            case ANIO: {
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (String mes : MESES) m.put(mes, 0.0);
                for (PuntoFlujo p : puntos)
                    m.merge(MESES[p.fecha.getMonthValue() - 1], p.monto.doubleValue(), Double::sum);
                return m;
            }
            case HIST: {
                TreeMap<Integer, Double> porAnio = new TreeMap<>();
                for (PuntoFlujo p : puntos)
                    porAnio.merge(p.fecha.getYear(), p.monto.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                for (Map.Entry<Integer, Double> e : porAnio.entrySet())
                    m.put(String.valueOf(e.getKey()), e.getValue());
                return m;
            }
            default: { // DIA — por hora observada
                TreeMap<Integer, Double> porHora = new TreeMap<>();
                for (PuntoFlujo p : puntos)
                    porHora.merge(p.fecha.getHour(), p.monto.doubleValue(), Double::sum);
                LinkedHashMap<String, Double> m = new LinkedHashMap<>();
                if (porHora.isEmpty()) return m;
                for (int h = porHora.firstKey(); h <= porHora.lastKey(); h++)
                    m.put(String.format("%02dh", h), porHora.getOrDefault(h, 0.0));
                return m;
            }
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Libros contables derivados (agregado de nota)
    // ══════════════════════════════════════════════════════════════════════

    /**
     * Línea de un libro (ventas o compras) con base e IGV DERIVADOS del total:
     * los precios del minimarket son finales (IGV incluido), así que
     * base = total / (1 + t) e IGV = total − base.
     */
    public static class LineaLibro {
        public final LocalDateTime fecha;
        public final String documento;   // correlativo del ticket u "OC-n / REC-m"
        public final String tercero;     // cliente o "RUC — proveedor"
        public final BigDecimal base;
        public final BigDecimal igv;
        public final BigDecimal total;
        LineaLibro(LocalDateTime fecha, String documento, String tercero,
                   BigDecimal base, BigDecimal igv, BigDecimal total) {
            this.fecha = fecha; this.documento = documento; this.tercero = tercero;
            this.base = base; this.igv = igv; this.total = total;
        }
    }

    private static LineaLibro derivar(LocalDateTime fecha, String doc, String tercero,
                                      BigDecimal total, BigDecimal tasa) {
        BigDecimal base = total.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
        return new LineaLibro(fecha, doc, tercero, base, total.subtract(base), total);
    }

    public static List<LineaLibro> libroVentas(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        BigDecimal tasa = tasaIgv();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<LineaLibro> lineas = new ArrayList<>();
                for (FilaLibroVenta f : finDAO.libroVentas(conn, periodo))
                    lineas.add(derivar(f.fecha, f.comprobante, f.cliente, f.total, tasa));
                return lineas;
            });
        } catch (Exception e) { return List.of(); }
    }

    public static List<LineaLibro> libroCompras(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        BigDecimal tasa = tasaIgv();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<LineaLibro> lineas = new ArrayList<>();
                for (FilaLibroCompra f : finDAO.libroCompras(conn, periodo))
                    lineas.add(derivar(f.fecha, f.referencia,
                        f.ruc + " — " + f.proveedor, f.total, tasa));
                return lineas;
            });
        } catch (Exception e) { return List.of(); }
    }

    // ══════════════════════════════════════════════════════════════════════
    //  Informes fiscales y financieros (agregado de nota; cifras derivadas)
    // ══════════════════════════════════════════════════════════════════════

    /** IGV del período: débito (ventas) vs. crédito (compras recibidas). */
    public static class InformeIgv {
        public final BigDecimal debitoFiscal;    // IGV de las ventas cobradas
        public final BigDecimal creditoFiscal;   // IGV de las compras recibidas
        public final BigDecimal tasa;
        /** Positivo: IGV a pagar; negativo: saldo a favor. */
        public BigDecimal saldo() { return debitoFiscal.subtract(creditoFiscal); }
        InformeIgv(BigDecimal debito, BigDecimal credito, BigDecimal tasa) {
            this.debitoFiscal = debito; this.creditoFiscal = credito; this.tasa = tasa;
        }
    }

    public static InformeIgv informeIgv(String token, String periodo) {
        List<LineaLibro> ventas  = libroVentas(token, periodo);
        List<LineaLibro> compras = libroCompras(token, periodo);
        BigDecimal debito  = ventas.stream().map(l -> l.igv).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credito = compras.stream().map(l -> l.igv).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new InformeIgv(debito, credito, tasaIgv());
    }

    /**
     * Indicadores financieros simplificados del período. Balance mínimo y honesto
     * con lo que el sistema conoce: Activo = inventario a costo promedio; Pasivo =
     * saldo de cuentas por pagar; Patrimonio = Activo − Pasivo. La utilidad neta
     * descuenta la renta estimada del resultado operativo (RF-FIN-01).
     */
    public static class IndicadoresFinancieros {
        public final BigDecimal activoInventario;
        public final BigDecimal pasivoCxP;
        public final BigDecimal resultadoOperativo;   // margen bruto − gastos (del período)
        public final BigDecimal rentaEstimada;        // solo si el resultado es positivo
        public final BigDecimal utilidadNeta;         // resultado − renta
        public final BigDecimal tasaRenta;

        public BigDecimal patrimonio() { return activoInventario.subtract(pasivoCxP); }
        /** ROI = utilidad neta / activo (%); null si el activo es 0. */
        public BigDecimal roi() {
            if (activoInventario.signum() == 0) return null;
            return utilidadNeta.multiply(new BigDecimal("100"))
                .divide(activoInventario, 1, RoundingMode.HALF_UP);
        }
        /** ROE = utilidad neta / patrimonio (%); null si el patrimonio es <= 0. */
        public BigDecimal roe() {
            if (patrimonio().signum() <= 0) return null;
            return utilidadNeta.multiply(new BigDecimal("100"))
                .divide(patrimonio(), 1, RoundingMode.HALF_UP);
        }

        IndicadoresFinancieros(BigDecimal activo, BigDecimal pasivo,
                               BigDecimal resultado, BigDecimal renta,
                               BigDecimal tasaRenta) {
            this.activoInventario = activo; this.pasivoCxP = pasivo;
            this.resultadoOperativo = resultado; this.rentaEstimada = renta;
            this.utilidadNeta = resultado.subtract(renta); this.tasaRenta = tasaRenta;
        }
    }

    public static IndicadoresFinancieros indicadoresFinancieros(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return null;
        EstadoResultados er = obtenerEstadoResultados(token, periodo);
        if (er == null) return null;
        BigDecimal tasa = tasaRenta();
        try {
            return BaseDAO.enTransaccion(conn -> {
                BigDecimal activo = prodDAO.valorTotalInventario(conn);
                BigDecimal pasivo = finDAO.saldoTotalCxP(conn);
                // Renta estimada solo sobre resultado positivo (no hay crédito fiscal de pérdidas).
                BigDecimal renta = er.resultado.signum() > 0
                    ? er.resultado.multiply(tasa).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
                return new IndicadoresFinancieros(activo, pasivo, er.resultado, renta, tasa);
            });
        } catch (Exception e) { return null; }
    }
}

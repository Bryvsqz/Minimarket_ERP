package galax.erp.controlador;

import galax.erp.dominio.Gasto;
import galax.erp.dominio.Presupuesto;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.FinanzasDAO;
import galax.erp.persistencia.dao.GastoDAO;
import galax.erp.persistencia.dao.PresupuestoDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * FinanzasController — lógica de negocio del módulo Finanzas / Contabilidad (M4).
 * Cubre: estado de resultados (RF-FIN-01), gastos operativos (RF-FIN-02),
 * flujo de caja (RF-FIN-03) y presupuesto vs. ejecución (RF-FIN-04).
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
                                                   String descripcion) {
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
        public final BigDecimal egresosGastos;

        public BigDecimal totalIngresos() { return ingresosEfectivo.add(ingresosDigital); }
        public BigDecimal totalEgresosCompras() {
            return egresosComprasEfectivo.add(egresosComprasTransferencia);
        }
        public BigDecimal totalEgresos() { return totalEgresosCompras().add(egresosGastos); }
        public BigDecimal saldoNeto()    { return totalIngresos().subtract(totalEgresos()); }

        FlujoCaja(BigDecimal ie, BigDecimal id,
                  BigDecimal ece, BigDecimal ect, BigDecimal eg) {
            ingresosEfectivo             = ie;
            ingresosDigital              = id;
            egresosComprasEfectivo       = ece;
            egresosComprasTransferencia  = ect;
            egresosGastos                = eg;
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
                // Egresos por gastos operativos (total, sin desglose de método)
                BigDecimal eg = gastoDAO.totalPorPeriodo(conn, periodo);
                return new FlujoCaja(ie, id, ece, ect, eg);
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
}

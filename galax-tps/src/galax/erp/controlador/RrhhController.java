package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * RrhhController — lógica de negocio del módulo Recursos Humanos (M5).
 * Cubre: empleados (RF-RH-01), asistencia (RF-RH-02), planilla (RF-RH-03),
 * evaluación de desempeño (RF-RH-04).
 */
public class RrhhController {

    // ── Resultado genérico ────────────────────────────────────────────────────

    public static class ResultadoRRHH {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, CONFLICTO, ERROR_SISTEMA }
        private final Estado estado;
        private final String mensaje;
        private final Object datos;

        ResultadoRRHH(Estado e, String m, Object d) { estado = e; mensaje = m; datos = d; }

        public Estado getEstado()   { return estado; }
        public String getMensaje()  { return mensaje; }
        public Object getDatos()    { return datos; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }

        static ResultadoRRHH ok(String m)           { return new ResultadoRRHH(Estado.EXITO, m, null); }
        static ResultadoRRHH ok(String m, Object d) { return new ResultadoRRHH(Estado.EXITO, m, d); }
        static ResultadoRRHH error(Estado e, String m) { return new ResultadoRRHH(e, m, null); }
    }

    // ── DAOs ─────────────────────────────────────────────────────────────────

    private static final EmpleadoDAO   empleadoDAO   = new EmpleadoDAO();
    private static final AsistenciaDAO asistenciaDAO = new AsistenciaDAO();
    private static final PlanillaDAO   planillaDAO   = new PlanillaDAO();
    private static final EvaluacionDAO evaluacionDAO = new EvaluacionDAO();
    private static final GastoDAO      gastoDAO      = new GastoDAO();   // gasto PERSONAL al pagar planilla
    private static final UsuarioDAO    usuarioDAO    = new UsuarioDAO(); // cuenta vinculada / evaluador

    // ── Períodos ─────────────────────────────────────────────────────────────

    public static List<String> periodosRecientes(int cantidad) {
        List<String> lista = new ArrayList<>();
        YearMonth actual = YearMonth.now();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        for (int i = 0; i < cantidad; i++)
            lista.add(actual.minusMonths(i).format(fmt));
        return lista;
    }

    public static String periodoActual() {
        return YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));
    }

    /** Períodos disponibles para evaluación ('YYYY-S1', 'YYYY-S2' últimos 4 semestres). */
    public static List<String> periodosEvaluacion() {
        List<String> lista = new ArrayList<>();
        int anio = LocalDate.now().getYear();
        int semestre = LocalDate.now().getMonthValue() <= 6 ? 1 : 2;
        for (int i = 0; i < 4; i++) {
            lista.add(anio + "-S" + semestre);
            semestre--;
            if (semestre < 1) { semestre = 2; anio--; }
        }
        return lista;
    }

    // =========================================================================
    //   RF-RH-01: Gestión de empleados
    // =========================================================================

    public static List<Empleado> listarEmpleados(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> empleadoDAO.listarTodos(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static List<Empleado> listarEmpleadosActivos(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> empleadoDAO.listarActivos(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static int contarEmpleadosActivos(String token) {
        if (!GestorSesion.esValido(token)) return 0;
        try {
            return BaseDAO.enTransaccion(conn -> empleadoDAO.contarActivos(conn));
        } catch (Exception e) { return 0; }
    }

    public static ResultadoRRHH crearEmpleado(String token,
                                               String dni, String nombres, String apellidos,
                                               String cargo, String tipoContrato,
                                               LocalDate fechaIngreso, BigDecimal remuneracion,
                                               Integer idUsuario) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede gestionar empleados.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                if (empleadoDAO.buscarPorDni(conn, dni) != null)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.CONFLICTO,
                        "Ya existe un empleado con DNI " + dni + ".");
                Empleado e = new Empleado();
                e.setDni(dni);
                e.setNombres(nombres);
                e.setApellidos(apellidos);
                e.setCargo(cargo);
                e.setTipoContrato(tipoContrato);
                e.setFechaIngreso(fechaIngreso);
                e.setRemuneracionBase(remuneracion);
                e.setIdUsuario(idUsuario);
                empleadoDAO.crear(conn, e);
                return ResultadoRRHH.ok("Empleado registrado correctamente.", e);
            });
        } catch (IllegalArgumentException ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, ex.getMessage());
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al crear empleado: " + ex.getMessage());
        }
    }

    public static ResultadoRRHH actualizarEmpleado(String token, Empleado empleado) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede modificar empleados.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                empleadoDAO.actualizar(conn, empleado);
                return ResultadoRRHH.ok("Empleado actualizado correctamente.");
            });
        } catch (IllegalArgumentException ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, ex.getMessage());
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al actualizar empleado: " + ex.getMessage());
        }
    }

    /** Baja lógica (INACTIVO) o reactivación (ACTIVO) del empleado. */
    public static ResultadoRRHH cambiarEstadoEmpleado(String token, int idEmpleado, String estado) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede cambiar el estado de empleados.");
        if (!"ACTIVO".equals(estado) && !"INACTIVO".equals(estado))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                "Estado inválido: " + estado);
        try {
            return BaseDAO.enTransaccion(conn -> {
                empleadoDAO.cambiarEstado(conn, idEmpleado, estado);
                return ResultadoRRHH.ok("INACTIVO".equals(estado)
                    ? "Empleado dado de baja correctamente."
                    : "Empleado reactivado correctamente.");
            });
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al cambiar el estado: " + ex.getMessage());
        }
    }

    /** Cuenta de acceso vinculada al empleado (sección solo lectura del diálogo). */
    /**
     * Usuarios que se pueden vincular a un empleado (RF-RH-01 c2): cuentas activas no
     * tomadas por OTRO empleado (relación 1:0..1). Incluye la cuenta ya vinculada al
     * empleado en edición (idUsuarioActual) para poder preseleccionarla.
     */
    public static List<Usuario> listarUsuariosVinculables(String token, Integer idUsuarioActual) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Integer> tomados = new ArrayList<>();
                for (Empleado e : empleadoDAO.listarTodos(conn))
                    if (e.getIdUsuario() != null) tomados.add(e.getIdUsuario());
                List<Usuario> vinculables = new ArrayList<>();
                for (Usuario u : usuarioDAO.listar(conn)) {
                    if (!u.estaActivo()) continue;
                    boolean tomadoPorOtro = tomados.contains(u.getId())
                        && !(idUsuarioActual != null && u.getId() == idUsuarioActual);
                    if (!tomadoPorOtro) vinculables.add(u);
                }
                return vinculables;
            });
        } catch (Exception e) { return List.of(); }
    }

    public static Usuario obtenerUsuarioDeEmpleado(String token, int idUsuario) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> usuarioDAO.obtenerPorId(conn, idUsuario));
        } catch (Exception e) { return null; }
    }

    // =========================================================================
    //   RF-RH-02: Control de asistencia
    // =========================================================================

    public static List<Asistencia> listarAsistenciaPeriodo(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> asistenciaDAO.listarPorPeriodo(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    /** Registros de asistencia del período enriquecidos con nombre del empleado. */
    public static List<Object[]> listarAsistenciaConNombre(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Empleado> empleados = empleadoDAO.listarActivos(conn);
                List<Asistencia> asistencias = asistenciaDAO.listarPorPeriodo(conn, periodo);
                List<Object[]> filas = new ArrayList<>();
                for (Asistencia a : asistencias) {
                    String nombre = empleados.stream()
                        .filter(e -> e.getId() == a.getIdEmpleado())
                        .map(e -> e.getNombres() + " " + e.getApellidos())
                        .findFirst().orElse("(ID " + a.getIdEmpleado() + ")");
                    filas.add(new Object[]{
                        a.getId(), nombre, a.getFecha(), a.getEstado(),
                        a.getHoraEntrada(), a.getHoraSalida()
                    });
                }
                return filas;
            });
        } catch (Exception e) { return List.of(); }
    }

    public static int pctAsistenciaMes(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return 0;
        try {
            return BaseDAO.enTransaccion(conn -> asistenciaDAO.pctAsistenciaPeriodo(conn, periodo));
        } catch (Exception e) { return 0; }
    }

    /** Resumen por estado del período: [{estado, cantidad}] (tarjeta "Asistencia del mes"). */
    public static List<Object[]> resumenAsistenciaMes(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> asistenciaDAO.resumenPorEstado(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    public static ResultadoRRHH registrarAsistencia(String token, int idEmpleado,
                                                     LocalDate fecha, String estado,
                                                     java.time.LocalTime horaEntrada,
                                                     java.time.LocalTime horaSalida) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede registrar asistencia.");
        if (fecha == null || fecha.isAfter(LocalDate.now()))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                "La fecha de asistencia no puede ser futura.");
        if (horaEntrada != null && horaSalida != null && !horaSalida.isAfter(horaEntrada))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                "La hora de salida debe ser posterior a la hora de entrada.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Asistencia a = new Asistencia();
                a.setIdEmpleado(idEmpleado);
                a.setFecha(fecha);
                a.setEstado(estado);
                a.setHoraEntrada(horaEntrada);
                a.setHoraSalida(horaSalida);
                asistenciaDAO.registrar(conn, a);
                return ResultadoRRHH.ok("Asistencia registrada.");
            });
        } catch (IllegalArgumentException ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, ex.getMessage());
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al registrar asistencia: " + ex.getMessage());
        }
    }

    // =========================================================================
    //   RF-RH-03: Planilla
    // =========================================================================

    /**
     * Genera la planilla de un período.
     * Regla: neto = sueldo_base × (diasAsistidos / diasHabilesDelMes).
     * Simplificación deliberada del TPS: sin ONP/AFP ni gratificaciones.
     */
    public static ResultadoRRHH generarPlanilla(String token, String periodo) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede generar la planilla.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                // Verificar si ya existe planilla para este período
                if (planillaDAO.buscarPorPeriodo(conn, periodo) != null)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.CONFLICTO,
                        "Ya existe una planilla para el período " + periodo + ".");

                List<Empleado> activos = empleadoDAO.listarActivos(conn);
                if (activos.isEmpty())
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                        "No hay empleados activos para generar la planilla.");

                // Días hábiles del mes (simplificación: 26 días estándar)
                int diasHabiles = 26;

                List<DetallePlanilla> detalles = new ArrayList<>();
                for (Empleado emp : activos) {
                    // Cap a los días hábiles usados como divisor: el neto nunca supera el sueldo base.
                    int diasAsistidos = Math.min(
                        asistenciaDAO.contarDiasAsistidos(conn, emp.getId(), periodo), diasHabiles);
                    BigDecimal sueldoBase = emp.getRemuneracionBase();
                    // Proporcional por asistencia
                    BigDecimal neto = sueldoBase
                        .multiply(BigDecimal.valueOf(diasAsistidos))
                        .divide(BigDecimal.valueOf(diasHabiles), 2, RoundingMode.HALF_UP);

                    DetallePlanilla d = new DetallePlanilla();
                    d.setIdEmpleado(emp.getId());
                    d.setSueldoBase(sueldoBase);
                    d.setDiasAsistidos(diasAsistidos);
                    d.setDescuentos(BigDecimal.ZERO);
                    d.setAdicionales(BigDecimal.ZERO);
                    d.setNeto(neto);
                    detalles.add(d);
                }

                Planilla planilla = new Planilla();
                planilla.setPeriodo(periodo);
                planilla.setIdUsuario(GestorSesion.getUsuario(token).getId());
                planillaDAO.crearConDetalle(conn, planilla, detalles);
                return ResultadoRRHH.ok("Planilla del período " + periodo + " generada.", planilla);
            });
        } catch (IllegalArgumentException ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, ex.getMessage());
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al generar planilla: " + ex.getMessage());
        }
    }

    /**
     * Marca la planilla como PAGADA y registra AUTOMÁTICAMENTE el gasto PERSONAL
     * por el total neto (descripción "Planilla YYYY-MM") en la misma transacción,
     * para que el pago de sueldos entre solo al flujo de caja (RF-FIN-02/03).
     * Re-marcar una planilla ya pagada no duplica el gasto.
     */
    public static ResultadoRRHH marcarPlanillaPagada(String token, int idPlanilla) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede marcar la planilla como pagada.");
        try {
            int idUsuario = GestorSesion.getUsuario(token).getId();
            return BaseDAO.enTransaccion(conn -> {
                Planilla p = planillaDAO.buscarPorId(conn, idPlanilla);
                if (p == null)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                        "Planilla no encontrada.");
                if (Planilla.PAGADA.equals(p.getEstado()))
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.CONFLICTO,
                        "La planilla " + p.getPeriodo() + " ya está marcada como PAGADA.");

                planillaDAO.marcarPagada(conn, idPlanilla);

                String descripcion = "Planilla " + p.getPeriodo();
                boolean conMonto = p.getTotalNeto() != null && p.getTotalNeto().signum() > 0;
                if (conMonto && !gastoDAO.existePorDescripcion(conn, "PERSONAL", descripcion)) {
                    Gasto g = new Gasto();
                    g.setCategoria("PERSONAL");
                    g.setMonto(p.getTotalNeto());
                    g.setFecha(LocalDate.now());
                    g.setDescripcion(descripcion);
                    g.setIdUsuario(idUsuario);
                    gastoDAO.crear(conn, g);
                    return ResultadoRRHH.ok("Planilla marcada como PAGADA. Gasto PERSONAL registrado: S/ "
                        + p.getTotalNeto() + " (" + descripcion + ").");
                }
                return ResultadoRRHH.ok("Planilla marcada como PAGADA.");
            });
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al marcar planilla: " + ex.getMessage());
        }
    }

    public static Planilla obtenerPlanillaPorPeriodo(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> planillaDAO.buscarPorPeriodo(conn, periodo));
        } catch (Exception e) { return null; }
    }

    public static List<Object[]> obtenerDetallePlanilla(String token, int idPlanilla) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn ->
                planillaDAO.obtenerDetallesConNombre(conn, idPlanilla));
        } catch (Exception e) { return List.of(); }
    }

    /**
     * Ajusta descuentos/adicionales de un empleado en una planilla CALCULADA (RF-RH-03 c2)
     * y recalcula su neto ( = base·días/26 − descuentos + adicionales ) y el total de la planilla.
     * No se puede ajustar una planilla ya PAGADA.
     */
    public static ResultadoRRHH ajustarDetallePlanilla(String token, int idPlanilla, int idEmpleado,
            BigDecimal descuentos, BigDecimal adicionales) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede ajustar la planilla.");
        if (descuentos == null || descuentos.signum() < 0 || adicionales == null || adicionales.signum() < 0)
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                "Descuentos y adicionales no pueden ser negativos.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Planilla p = planillaDAO.buscarPorId(conn, idPlanilla);
                if (p == null)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, "Planilla no encontrada.");
                if (Planilla.PAGADA.equals(p.getEstado()))
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.CONFLICTO,
                        "No se puede ajustar una planilla ya PAGADA.");

                DetallePlanilla objetivo = null;
                for (DetallePlanilla d : planillaDAO.obtenerDetalles(conn, idPlanilla))
                    if (d.getIdEmpleado() == idEmpleado) { objetivo = d; break; }
                if (objetivo == null)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                        "El empleado no está en esta planilla.");

                int diasHabiles = 26;   // mismo divisor que en generarPlanilla
                BigDecimal base = objetivo.getSueldoBase()
                    .multiply(BigDecimal.valueOf(objetivo.getDiasAsistidos()))
                    .divide(BigDecimal.valueOf(diasHabiles), 2, RoundingMode.HALF_UP);
                BigDecimal neto = base.subtract(descuentos).add(adicionales);
                // El descuento no puede dejar el neto en negativo: en planilla real el
                // exceso no se "absorbe" en silencio (topándolo a 0), se rechaza y el
                // saldo se difiere al período siguiente si corresponde.
                if (neto.signum() < 0)
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                        "El descuento supera lo que el empleado percibe este período: "
                        + "base S/ " + base + " + adicionales S/ " + adicionales
                        + " admiten como máximo S/ " + base.add(adicionales) + " de descuento. "
                        + "Registre el exceso en la planilla del período siguiente.");

                planillaDAO.actualizarDetalleAjuste(conn, objetivo.getId(), descuentos, adicionales, neto);
                planillaDAO.recalcularTotal(conn, idPlanilla);
                return ResultadoRRHH.ok("Ajuste aplicado al empleado en la planilla " + p.getPeriodo() + ".");
            });
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al ajustar la planilla: " + ex.getMessage());
        }
    }

    public static BigDecimal costoUltimaPlanilla(String token) {
        if (!GestorSesion.esValido(token)) return BigDecimal.ZERO;
        try {
            return BaseDAO.enTransaccion(conn -> planillaDAO.totalUltimaPlanilla(conn));
        } catch (Exception e) { return BigDecimal.ZERO; }
    }

    /** Serie de costo de planilla (últimas N, ordenadas de más antigua a más reciente). */
    public static List<Planilla> serieCostoPlanilla(String token, int cantidad) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            List<Planilla> recientes = BaseDAO.enTransaccion(conn -> planillaDAO.listarRecientes(conn, cantidad));
            List<Planilla> ordenada = new ArrayList<>(recientes);
            java.util.Collections.reverse(ordenada);
            return ordenada;
        } catch (Exception e) { return List.of(); }
    }

    /** Costo de la última planilla por cargo (dona "Planilla por cargo" del dashboard). */
    public static List<Object[]> planillaPorCargo(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> planillaDAO.costoPorCargoUltima(conn));
        } catch (Exception e) { return List.of(); }
    }

    // =========================================================================
    //   RF-RH-04: Evaluación de desempeño
    // =========================================================================

    /** Criterios estándar de evaluación para el minimarket Galax
     *  (espejo de galax_evaluacion_desempeno.html). */
    public static final String[] CRITERIOS = {
        "PUNTUALIDAD_ASISTENCIA", "ATENCION_CLIENTE", "TRABAJO_EQUIPO_ACTITUD",
        "RESPONSABILIDAD_NORMAS", "HONESTIDAD_INTEGRIDAD",
        "MANEJO_INVENTARIO_ORDEN", "EXACTITUD_CAJA"
    };

    /** Etiquetas de UI por código de criterio. Incluye los códigos legados que ya
     *  quedaron persistidos en detalle_evaluacion antes del rediseño del mockup. */
    private static final Map<String, String> ETIQUETAS_CRITERIO = Map.ofEntries(
        Map.entry("PUNTUALIDAD_ASISTENCIA",  "Puntualidad y asistencia"),
        Map.entry("ATENCION_CLIENTE",        "Atención al cliente"),
        Map.entry("TRABAJO_EQUIPO_ACTITUD",  "Trabajo en equipo y actitud"),
        Map.entry("RESPONSABILIDAD_NORMAS",  "Responsabilidad y cumplimiento de normas"),
        Map.entry("HONESTIDAD_INTEGRIDAD",   "Honestidad e integridad"),
        Map.entry("MANEJO_INVENTARIO_ORDEN", "Manejo de inventario y orden"),
        Map.entry("EXACTITUD_CAJA",          "Exactitud en caja (solo Cajero)"),
        Map.entry("PUNTUALIDAD",             "Puntualidad"),
        Map.entry("TRABAJO_EN_EQUIPO",       "Trabajo en equipo"),
        Map.entry("PRODUCTIVIDAD",           "Productividad"),
        Map.entry("INICIATIVA",              "Iniciativa"),
        Map.entry("PRESENTACION",            "Presentación")
    );

    /** Etiqueta legible de un criterio, con fallback genérico para códigos desconocidos. */
    public static String etiquetaCriterio(String codigo) {
        String etiqueta = ETIQUETAS_CRITERIO.get(codigo);
        if (etiqueta != null) return etiqueta;
        String s = codigo.replace('_', ' ').toLowerCase();
        return s.isEmpty() ? codigo : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    public static List<Object[]> listarEvaluaciones(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn ->
                evaluacionDAO.listarPorPeriodoConNombre(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    public static List<Object[]> listarEvaluacionesPendientes(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> evaluacionDAO.listarPendientes(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static int contarEvaluacionesPendientes(String token) {
        if (!GestorSesion.esValido(token)) return 0;
        try {
            return BaseDAO.enTransaccion(conn -> evaluacionDAO.contarPendientes(conn));
        } catch (Exception e) { return 0; }
    }

    /** Promedio de puntaje entre evaluaciones aprobadas (KPI "Evaluaciones de desempeño"). */
    public static BigDecimal promedioEvaluaciones(String token) {
        if (!GestorSesion.esValido(token)) return BigDecimal.ZERO;
        try {
            return BaseDAO.enTransaccion(conn -> evaluacionDAO.promedioPuntaje(conn));
        } catch (Exception e) { return BigDecimal.ZERO; }
    }

    public static ResultadoRRHH registrarEvaluacion(String token,
                                                      int idEmpleado, String periodo,
                                                      int[] puntajesCriterios,
                                                      String comentarios) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Administrador puede registrar evaluaciones.");
        if (puntajesCriterios.length != CRITERIOS.length)
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO,
                "Se requieren puntajes para los " + CRITERIOS.length + " criterios.");
        try {
            int idEvaluador = GestorSesion.getUsuario(token).getId();
            return BaseDAO.enTransaccion(conn -> {
                if (evaluacionDAO.existeParaEmpleadoPeriodo(conn, idEmpleado, periodo))
                    return ResultadoRRHH.error(ResultadoRRHH.Estado.CONFLICTO,
                        "Ya existe una evaluación de este empleado para el período " + periodo + ".");
                List<DetalleEvaluacion> detalles = new ArrayList<>();
                for (int i = 0; i < CRITERIOS.length; i++) {
                    DetalleEvaluacion d = new DetalleEvaluacion();
                    d.setCriterio(CRITERIOS[i]);
                    d.setPuntaje(puntajesCriterios[i]);
                    detalles.add(d);
                }
                Evaluacion ev = new Evaluacion();
                ev.setIdEmpleado(idEmpleado);
                ev.setPeriodo(periodo);
                ev.setComentarios(comentarios);
                ev.setIdEvaluador(idEvaluador);
                evaluacionDAO.crearConDetalles(conn, ev, detalles);
                return ResultadoRRHH.ok("Evaluación registrada correctamente.", ev);
            });
        } catch (IllegalArgumentException ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.DATO_INVALIDO, ex.getMessage());
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al registrar evaluación: " + ex.getMessage());
        }
    }

    public static ResultadoRRHH aprobarEvaluacion(String token, int idEvaluacion) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        var usuario = GestorSesion.getUsuario(token);
        if (!usuario.esGerente())
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Gerente puede aprobar evaluaciones.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                evaluacionDAO.aprobar(conn, idEvaluacion, usuario.getId());
                return ResultadoRRHH.ok("Evaluación aprobada correctamente.");
            });
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al aprobar evaluación: " + ex.getMessage());
        }
    }

    public static ResultadoRRHH devolverEvaluacion(String token, int idEvaluacion) {
        if (!GestorSesion.esValido(token))
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO, "Sesión inválida.");
        if (!GestorSesion.getUsuario(token).esGerente())
            return ResultadoRRHH.error(ResultadoRRHH.Estado.NO_AUTORIZADO,
                "Solo el Gerente puede devolver evaluaciones.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                evaluacionDAO.devolver(conn, idEvaluacion);
                return ResultadoRRHH.ok("Evaluación devuelta para corrección.");
            });
        } catch (Exception ex) {
            return ResultadoRRHH.error(ResultadoRRHH.Estado.ERROR_SISTEMA,
                "Error al devolver evaluación: " + ex.getMessage());
        }
    }

    public static List<DetalleEvaluacion> obtenerCriteriosEvaluacion(String token, int idEvaluacion) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> evaluacionDAO.obtenerDetalles(conn, idEvaluacion));
        } catch (Exception e) { return List.of(); }
    }

    /** Cabecera de una evaluación + nombre del evaluador (diálogo de detalle).
     *  Devuelve {Evaluacion, String usuarioEvaluador} o null si no existe. */
    public static Object[] obtenerEvaluacion(String token, int idEvaluacion) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> {
                Evaluacion ev = evaluacionDAO.buscarPorId(conn, idEvaluacion);
                if (ev == null) return null;
                Usuario evaluador = usuarioDAO.obtenerPorId(conn, ev.getIdEvaluador());
                return new Object[]{ev, evaluador != null ? evaluador.getUsuario() : "—"};
            });
        } catch (Exception e) { return null; }
    }
}

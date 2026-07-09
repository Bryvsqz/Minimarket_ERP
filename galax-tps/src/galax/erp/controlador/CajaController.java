package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * CajaController (ERP) — gestión de turnos y cierre de caja.
 * Porta la lógica del TPS CajaController con DAOs JDBC y BigDecimal.
 */
public class CajaController {

    public static class ResumenTurno {
        public final int idTurno;
        public final int numeroVentas;
        public final BigDecimal totalEfectivo;
        public final BigDecimal totalDigital;
        public final BigDecimal totalGeneral;
        public final int numeroReembolsos;
        public final BigDecimal totalReembolsosEfectivo;
        public final BigDecimal totalReembolsosDigital;
        public final BigDecimal netoEfectivo;
        public final BigDecimal netoDigital;
        public final BigDecimal netoGeneral;

        public ResumenTurno(int idTurno, int numeroVentas,
                            BigDecimal totalEfectivo, BigDecimal totalDigital,
                            int numeroReembolsos,
                            BigDecimal totalReembolsosEfectivo,
                            BigDecimal totalReembolsosDigital) {
            this.idTurno = idTurno;
            this.numeroVentas = numeroVentas;
            this.totalEfectivo = totalEfectivo;
            this.totalDigital  = totalDigital;
            this.totalGeneral  = totalEfectivo.add(totalDigital);
            this.numeroReembolsos = numeroReembolsos;
            this.totalReembolsosEfectivo = totalReembolsosEfectivo;
            this.totalReembolsosDigital  = totalReembolsosDigital;
            this.netoEfectivo = totalEfectivo.subtract(totalReembolsosEfectivo);
            this.netoDigital  = totalDigital.subtract(totalReembolsosDigital);
            this.netoGeneral  = netoEfectivo.add(netoDigital);
        }
    }

    public static class ResultadoCaja {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA, SIN_TURNO }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoCaja(Estado estado, String mensaje, Object dato) {
            this.estado = estado; this.mensaje = mensaje; this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    private static final VentaDAO      ventaDAO      = new VentaDAO();
    private static final TurnoDAO      turnoDAO      = new TurnoDAO();
    private static final DevolucionDAO devDAO        = new DevolucionDAO();
    private static final EmpleadoDAO   empleadoDAO   = new EmpleadoDAO();
    private static final AsistenciaDAO asistenciaDAO = new AsistenciaDAO();

    // ── Asistencia derivada del turno (RF-RH-02) ─────────────────────────────
    /**
     * Marca la hora de entrada del empleado vinculado a esta cuenta, si existe el vínculo
     * (RF-RH-02: la asistencia del cajero se deriva de su turno de caja, no se registra a
     * mano). Si la cuenta no está vinculada a ningún empleado, no hace nada — el admin sigue
     * pudiendo registrarla manualmente en la pestaña Asistencia.
     *
     * Package-visible: la invoca VentaController dentro de la transacción del cobro
     * que abre el turno. Si el día ya tiene entrada (p. ej. un segundo turno el mismo
     * día), se conserva la PRIMERA entrada.
     */
    static void marcarEntradaPorTurno(Connection conn, int idUsuario) throws SQLException {
        Empleado emp = empleadoDAO.buscarPorIdUsuario(conn, idUsuario);
        if (emp == null) return;
        LocalDate hoy = LocalDate.now();
        Asistencia existente = asistenciaDAO.buscarPorEmpleadoYFecha(conn, emp.getId(), hoy);
        Asistencia a = new Asistencia();
        a.setIdEmpleado(emp.getId());
        a.setFecha(hoy);
        a.setHoraEntrada(existente != null && existente.getHoraEntrada() != null
            ? existente.getHoraEntrada() : LocalTime.now());
        a.setHoraSalida(existente != null ? existente.getHoraSalida() : null);
        a.setEstado(existente != null ? existente.getEstado() : Asistencia.PRESENTE);
        asistenciaDAO.registrar(conn, a);
    }

    /** Marca la hora de salida del empleado vinculado a esta cuenta (cierre de caja = salida). */
    private static void marcarSalidaPorTurno(Connection conn, int idUsuario) throws SQLException {
        Empleado emp = empleadoDAO.buscarPorIdUsuario(conn, idUsuario);
        if (emp == null) return;
        LocalDate hoy = LocalDate.now();
        Asistencia existente = asistenciaDAO.buscarPorEmpleadoYFecha(conn, emp.getId(), hoy);
        Asistencia a = new Asistencia();
        a.setIdEmpleado(emp.getId());
        a.setFecha(hoy);
        a.setHoraEntrada(existente != null ? existente.getHoraEntrada() : null);
        a.setHoraSalida(LocalTime.now());
        a.setEstado(existente != null ? existente.getEstado() : Asistencia.PRESENTE);
        asistenciaDAO.registrar(conn, a);
    }

    // ── Resumen del turno ───────────────────────────────────────────────────
    /**
     * Ventas: las cobradas dentro del turno (como siempre). Reembolsos: atribuidos
     * al turno EN CUYA VENTANA salió el efectivo (por fecha de la devolución, no por
     * el turno de la venta original) — así un reembolso de una venta de un turno
     * anterior se descuenta del turno en curso, que es de donde realmente salió la
     * plata, y no del turno original (que ya cerró y no puede corregirse).
     */
    public static ResumenTurno calcularResumen(int idTurno) {
        try {
            return BaseDAO.enTransaccion(conn -> {
                Turno turno = turnoDAO.buscarPorId(conn, idTurno);
                List<Venta> ventas = ventaDAO.listarPorTurno(conn, idTurno);
                BigDecimal efectivo = BigDecimal.ZERO, digital = BigDecimal.ZERO;
                int n = 0;
                java.util.Map<Integer, String> metodoPorVenta = new java.util.HashMap<>();

                for (Venta v : ventas) {
                    if (!Venta.ESTADO_COBRADA.equals(v.getEstado())) continue;
                    n++;
                    metodoPorVenta.put(v.getId(), v.getMetodoPago());
                    if (Venta.PAGO_EFECTIVO.equalsIgnoreCase(v.getMetodoPago()))
                        efectivo = efectivo.add(v.getTotal());
                    else
                        digital = digital.add(v.getTotal());
                }

                BigDecimal reembolsoEfec = BigDecimal.ZERO, reembolsoDig = BigDecimal.ZERO;
                int nReembolsos = 0;
                LocalDateTime desde = turno != null ? turno.getFechaApertura() : null;
                LocalDateTime hasta = turno != null ? turno.getFechaCierre() : null; // null = turno en curso
                if (desde != null) {
                    for (Devolucion d : devDAO.listarTodas(conn)) {
                        if (!Devolucion.TIPO_REEMBOLSO.equals(d.getTipoResolucion())) continue;
                        if (d.getFechaHora().isBefore(desde)) continue;
                        if (hasta != null && !d.getFechaHora().isBefore(hasta)) continue;
                        nReembolsos++;
                        String metodo = metodoPorVenta.get(d.getIdVentaOriginal());
                        if (metodo == null) {
                            // Venta de un turno anterior: buscar su método de pago aparte.
                            Venta original = ventaDAO.buscarPorId(conn, d.getIdVentaOriginal());
                            metodo = original != null ? original.getMetodoPago() : null;
                        }
                        if (Venta.PAGO_EFECTIVO.equalsIgnoreCase(metodo))
                            reembolsoEfec = reembolsoEfec.add(d.getMontoDevolver());
                        else
                            reembolsoDig = reembolsoDig.add(d.getMontoDevolver());
                    }
                }
                return new ResumenTurno(idTurno, n, efectivo, digital, nReembolsos, reembolsoEfec, reembolsoDig);
            });
        } catch (Exception e) {
            System.err.println("[CajaController] Error calculando resumen: " + e.getMessage());
            return new ResumenTurno(idTurno, 0, BigDecimal.ZERO, BigDecimal.ZERO, 0, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }

    // ── HU-14 — Cerrar caja ─────────────────────────────────────────────────
    public static ResultadoCaja cerrarCaja(String token, BigDecimal efectivoContado, String observaciones) {
        // El cierre de caja lo ejecuta quien opera la caja (el cajero) desde el POS;
        // administrador y gerente también pueden. Basta con una sesión válida (M1-POS).
        if (!GestorSesion.esValido(token))
            return new ResultadoCaja(ResultadoCaja.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        if (efectivoContado == null || efectivoContado.signum() < 0)
            return new ResultadoCaja(ResultadoCaja.Estado.DATO_INVALIDO,
                "El efectivo contado no puede ser negativo.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Turno turno = turnoDAO.obtenerAbierto(conn);
                if (turno == null)
                    return new ResultadoCaja(ResultadoCaja.Estado.SIN_TURNO,
                        "No hay un turno abierto para cerrar.", null);

                ResumenTurno r = calcularResumen(turno.getId());
                BigDecimal diferencia = efectivoContado.subtract(r.netoEfectivo);

                turno.setFechaCierre(LocalDateTime.now());
                turno.setIdUsuarioCierre(GestorSesion.getUsuario(token).getId());
                turno.setTotalEfectivoCalc(r.netoEfectivo);
                turno.setTotalDigitalCalc(r.netoDigital);
                turno.setTotalEfectivoContado(efectivoContado);
                turno.setDiferencia(diferencia);
                turno.setNumVentas(r.numeroVentas);
                turno.setObservaciones(observaciones);
                turno.setEstado(diferencia.abs().compareTo(new BigDecimal("0.005")) < 0
                    ? Turno.ESTADO_CERRADO : Turno.ESTADO_CON_DIFERENCIA);

                turnoDAO.actualizar(conn, turno);
                // Cerrar turno = marcar salida (RF-RH-02) de quien lo abrió (el cajero cuyo
                // día se está cerrando), aunque el cierre físico lo confirme otro rol.
                marcarSalidaPorTurno(conn, turno.getIdUsuarioApertura());

                String msg = Turno.ESTADO_CERRADO.equals(turno.getEstado())
                    ? "Caja cerrada correctamente."
                    : "Caja cerrada con diferencia de S/ " + String.format("%.2f", diferencia);
                return new ResultadoCaja(ResultadoCaja.Estado.EXITO, msg, turno);
            });
        } catch (Exception e) {
            System.err.println("[CajaController] Error al cerrar caja: " + e.getMessage());
            return new ResultadoCaja(ResultadoCaja.Estado.ERROR_SISTEMA,
                "Error al generar el cierre de caja. Intente nuevamente.", null);
        }
    }

    // ── Consultas auxiliares ────────────────────────────────────────────────
    public static Turno obtenerTurnoAbierto(String token) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> turnoDAO.obtenerAbierto(conn));
        } catch (Exception e) { return null; }
    }

    public static List<Turno> listarHistorico(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> turnoDAO.listarTodos(conn));
        } catch (Exception e) { return new ArrayList<>(); }
    }
}

package galax.controller;

import galax.model.dao.TurnoDAO;
import galax.model.dao.VentaDAO;
import galax.model.entities.Turno;
import galax.model.entities.Usuario;
import galax.model.entities.Venta;
import galax.util.BackupManager;
import galax.util.TokenManager;

import java.util.List;

/**
 * CajaController - Gestión de turnos y cierre de caja (HU-GALAX-14).
 *
 * Responsabilidades:
 *   - Abrir / asegurar un turno activo al iniciar operaciones
 *   - Calcular el resumen del turno (ventas efectivo + digital)
 *   - Cerrar el turno comparando el efectivo físico con el calculado
 *   - Marcar el turno con diferencia cuando hay descuadre
 *
 * Cubre los 3 escenarios de HU-14:
 *   esc.1 Positivo : cierre con cuadre exacto
 *   esc.2 Negativo : diferencia detectada >> guarda con marca y observación
 *   esc.3 Fallo    : error al generar reporte >> turno permanece abierto
 */
public class CajaController {

    /**
     * Resumen del turno actual o de un turno específico.
     * Lo usa la vista para mostrar el panel de cierre y los reportes.
     *
     * Los campos de devolución reflejan los reembolsos hechos a ventas
     * de ESTE turno (las que se cobraron y luego se devolvieron). Como
     * el reembolso resta dinero de la caja, los totales "netos" son los
     * que la vista del cierre y el arqueo realmente comparan con el
     * efectivo físico.
     */
    public static class ResumenTurno {
        public final int idTurno;
        public final int numeroVentas;
        public final double totalEfectivo;       // bruto cobrado en efectivo
        public final double totalDigital;        // bruto cobrado en digital
        public final double totalGeneral;        // bruto general

        public final int numeroReembolsos;       // cuántos reembolsos del turno
        public final double totalReembolsosEfectivo;
        public final double totalReembolsosDigital;

        public final double netoEfectivo;        // totalEfectivo - reembolsosEfectivo
        public final double netoDigital;         // totalDigital  - reembolsosDigital
        public final double netoGeneral;         // suma neta

        public ResumenTurno(int idTurno, int numeroVentas,
                            double totalEfectivo, double totalDigital,
                            int numeroReembolsos,
                            double totalReembolsosEfectivo,
                            double totalReembolsosDigital) {
            this.idTurno = idTurno;
            this.numeroVentas = numeroVentas;
            this.totalEfectivo = totalEfectivo;
            this.totalDigital = totalDigital;
            this.totalGeneral = totalEfectivo + totalDigital;

            this.numeroReembolsos = numeroReembolsos;
            this.totalReembolsosEfectivo = totalReembolsosEfectivo;
            this.totalReembolsosDigital = totalReembolsosDigital;

            this.netoEfectivo = totalEfectivo - totalReembolsosEfectivo;
            this.netoDigital  = totalDigital  - totalReembolsosDigital;
            this.netoGeneral  = this.netoEfectivo + this.netoDigital;
        }
    }

    public static class ResultadoCaja {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA, SIN_TURNO }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoCaja(Estado estado, String mensaje, Object dato) {
            this.estado = estado;
            this.mensaje = mensaje;
            this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    // ====================================================================
    //   Obtener o crear el turno activo
    // ====================================================================

    /**
     * Retorna el turno actualmente abierto. Si no existe, lo crea
     * automáticamente con el administrador en sesión como responsable.
     *
     * Este método es invocado por VentaController al cerrar cada cobro
     * para asociar la venta al turno vigente.
     *
     * @return el turno abierto (nunca null si la operación es exitosa)
     */
    public static Turno asegurarTurnoActivo(int idAdminApertura) {
        Turno abierto = TurnoDAO.obtenerAbierto();
        if (abierto != null) return abierto;

        Turno nuevo = new Turno();
        nuevo.setIdAdminApertura(idAdminApertura);
        nuevo.setEstado(Turno.ESTADO_ABIERTO);
        TurnoDAO.crear(nuevo);
        return nuevo;
    }

    // ====================================================================
    //   Calcular resumen de un turno
    // ====================================================================

    /**
     * Calcula el resumen de ventas del turno indicado leyendo las ventas
     * COBRADAS asociadas a su ID. Resta los reembolsos hechos a esas
     * mismas ventas (las devoluciones de tipo REEMBOLSO descuentan dinero
     * de la caja; los CAMBIOS no, porque la venta sigue intacta).
     */
    public static ResumenTurno calcularResumen(int idTurno) {
        List<Venta> ventas = VentaDAO.listarPorTurno(idTurno);
        double efectivo = 0, digital = 0;
        int n = 0;
        java.util.Set<Integer> idsVentasDelTurno = new java.util.HashSet<>();
        // Necesitamos saber con qué método se pagó cada venta, para devolverle
        // el reembolso por ese mismo método al neto correspondiente.
        java.util.Map<Integer, String> metodoPorVenta = new java.util.HashMap<>();
        for (Venta v : ventas) {
            if (!v.estaCobrada()) continue;
            n++;
            idsVentasDelTurno.add(v.getId());
            metodoPorVenta.put(v.getId(), v.getMetodoPago());
            if (Venta.PAGO_EFECTIVO.equalsIgnoreCase(v.getMetodoPago())) {
                efectivo += v.getTotal();
            } else {
                digital += v.getTotal();
            }
        }
        // Sumar reembolsos asociados a ventas de este turno
        double reembolsoEfec = 0, reembolsoDig = 0;
        int nReembolsos = 0;
        try {
            for (galax.model.entities.Devolucion d :
                    galax.model.dao.DevolucionDAO.listarTodas()) {
                if (!galax.model.entities.Devolucion.TIPO_REEMBOLSO
                        .equals(d.getTipoResolucion())) continue;
                if (!idsVentasDelTurno.contains(d.getIdVentaOriginal())) continue;
                nReembolsos++;
                String metodo = metodoPorVenta.get(d.getIdVentaOriginal());
                if (Venta.PAGO_EFECTIVO.equalsIgnoreCase(metodo)) {
                    reembolsoEfec += d.getMontoDevolver();
                } else {
                    reembolsoDig += d.getMontoDevolver();
                }
            }
        } catch (Exception ex) {
            // Si no hay archivo de devoluciones aún, ignoramos
        }
        return new ResumenTurno(idTurno, n, efectivo, digital,
            nReembolsos, reembolsoEfec, reembolsoDig);
    }

    // ====================================================================
    //   HU-14 - Cerrar caja
    // ====================================================================

    /**
     * Cierra el turno actualmente abierto comparando el efectivo físico
     * contado por el administrador con el total calculado por el sistema.
     *
     * @param token             sesión del administrador
     * @param efectivoContado   monto físico contado en la caja
     * @param observaciones     opcional: nota explicativa si hay descuadre
     * @return resultado con el Turno cerrado en .dato
     */
    public static ResultadoCaja cerrarCaja(String token, double efectivoContado, String observaciones) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoCaja(ResultadoCaja.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }

        if (efectivoContado < 0) {
            return new ResultadoCaja(ResultadoCaja.Estado.DATO_INVALIDO,
                "El efectivo contado no puede ser negativo.", null);
        }

        try {
            Turno turno = TurnoDAO.obtenerAbierto();
            if (turno == null) {
                return new ResultadoCaja(ResultadoCaja.Estado.SIN_TURNO,
                    "No hay un turno abierto para cerrar.", null);
            }

            ResumenTurno r = calcularResumen(turno.getId());
            // Comparar el efectivo físico contra el NETO de efectivo
            // (bruto cobrado - reembolsos pagados en efectivo). El dinero
            // devuelto al cliente por reembolso ya no debe estar en la caja.
            double diferencia = efectivoContado - r.netoEfectivo;

            turno.setFechaCierre(java.time.LocalDateTime.now());
            turno.setIdAdminCierre(TokenManager.getUsuario(token).getId());
            // Guardamos los NETOS en el turno: son los importes que reflejan
            // lo realmente disponible al cierre. El bruto se puede recalcular
            // desde el detalle de ventas si alguna vez hace falta.
            turno.setTotalEfectivoCalculado(r.netoEfectivo);
            turno.setTotalDigitalCalculado(r.netoDigital);
            turno.setTotalEfectivoContado(efectivoContado);
            turno.setDiferencia(diferencia);
            turno.setNumeroVentas(r.numeroVentas);
            turno.setObservaciones(observaciones == null ? "" : observaciones);

            // HU-14 esc.1 vs esc.2: con o sin diferencia
            if (Math.abs(diferencia) < 0.005) {
                turno.setEstado(Turno.ESTADO_CERRADO);
            } else {
                turno.setEstado(Turno.ESTADO_CON_DIFERENCIA);
            }

            // Persistir: si falla, el turno queda ABIERTO (HU-14 esc.3)
            if (!TurnoDAO.actualizar(turno)) {
                return new ResultadoCaja(ResultadoCaja.Estado.ERROR_SISTEMA,
                    "Error al generar el cierre de caja. Intente nuevamente.", null);
            }

            // Backup automático al cerrar caja: protege los datos del día
            // Si falla no interrumpimos el cierre (el backup es complementario)
            BackupManager.realizarBackup();

            String msg = turno.estaCerrado()
                ? "Caja cerrada correctamente."
                : "Caja cerrada con diferencia de S/ " + String.format("%.2f", diferencia);
            return new ResultadoCaja(ResultadoCaja.Estado.EXITO, msg, turno);

        } catch (Exception e) {
            // HU-14 esc.3
            System.err.println("[CajaController] Error al cerrar caja: " + e.getMessage());
            return new ResultadoCaja(ResultadoCaja.Estado.ERROR_SISTEMA,
                "Error al generar el cierre de caja. Intente nuevamente.", null);
        }
    }

    // ====================================================================
    //   Consultas auxiliares
    // ====================================================================

    public static List<Turno> listarHistorico(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new java.util.ArrayList<>();
        }
        return TurnoDAO.listarTodos();
    }

    public static Turno obtenerAbierto(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) return null;
        return TurnoDAO.obtenerAbierto();
    }
}

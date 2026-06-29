package galax.erp.controlador;

import galax.erp.dominio.Cliente;
import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ClienteDAO;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ClienteController (ERP) — CRUD de clientes y consultas CRM (RF-VEN-01/03).
 */
public class ClienteController {

    public static class ResultadoCliente {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, DUPLICADO, NO_ENCONTRADO, ERROR_SISTEMA }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoCliente(Estado estado, String mensaje, Object dato) {
            this.estado = estado; this.mensaje = mensaje; this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /** Ficha CRM completa para la ventana de detalle del cliente. */
    public static class FichaCRM {
        public final Cliente cliente;
        public final BigDecimal totalAcumulado;
        public final int numCompras;
        public final BigDecimal ticketPromedio;
        public final List<CompraConPuntos> compras;
        public FichaCRM(Cliente cliente, BigDecimal totalAcumulado, int numCompras,
                        BigDecimal ticketPromedio, List<CompraConPuntos> compras) {
            this.cliente = cliente; this.totalAcumulado = totalAcumulado;
            this.numCompras = numCompras; this.ticketPromedio = ticketPromedio; this.compras = compras;
        }
    }

    /** Una compra del historial con los puntos ganados. */
    public static class CompraConPuntos {
        public final LocalDateTime fecha;
        public final String correlativo;
        public final String metodoPago;
        public final BigDecimal monto;
        public final int puntos;
        public CompraConPuntos(LocalDateTime fecha, String correlativo, String metodoPago,
                               BigDecimal monto, int puntos) {
            this.fecha = fecha; this.correlativo = correlativo; this.metodoPago = metodoPago;
            this.monto = monto; this.puntos = puntos;
        }
    }

    private static final ClienteDAO clienteDAO = new ClienteDAO();
    private static final ParametroDAO parametroDAO = new ParametroDAO();

    // ── Lectura ─────────────────────────────────────────────────────────────
    public static List<Cliente> listar(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> clienteDAO.listarTodos(conn));
        } catch (Exception e) { return new ArrayList<>(); }
    }

    /** Lista de clientes con sus métricas CRM (última compra, total acumulado). */
    public static List<ClienteDAO.FilaClienteCRM> listarConMetricas(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> clienteDAO.listarConMetricas(conn));
        } catch (Exception e) { return new ArrayList<>(); }
    }

    /**
     * Ficha CRM completa de un cliente: datos + métricas (acumulado, nº compras,
     * ticket promedio) + historial de últimas compras con los puntos ganados en cada
     * una (derivados de la tasa 'puntos_por_sol' vigente).
     */
    public static FichaCRM fichaCRM(String token, int idCliente) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> {
                Cliente c = clienteDAO.buscarPorId(conn, idCliente);
                if (c == null) return null;
                ClienteDAO.FilaClienteCRM m = clienteDAO.metricasDe(conn, c);
                BigDecimal ticketProm = m.numCompras == 0 ? BigDecimal.ZERO
                    : m.totalAcumulado.divide(BigDecimal.valueOf(m.numCompras), 2, RoundingMode.HALF_UP);

                BigDecimal puntosPorSol;
                try { puntosPorSol = parametroDAO.buscarDecimal(conn, "puntos_por_sol"); }
                catch (Exception ignore) { puntosPorSol = BigDecimal.ONE; }

                List<CompraConPuntos> compras = new ArrayList<>();
                for (ClienteDAO.CompraReciente cr : clienteDAO.comprasRecientes(conn, idCliente, 8)) {
                    int pts = cr.monto.multiply(puntosPorSol).setScale(0, RoundingMode.DOWN).intValue();
                    compras.add(new CompraConPuntos(cr.fecha, cr.correlativo, cr.metodoPago, cr.monto, pts));
                }
                return new FichaCRM(c, m.totalAcumulado, m.numCompras, ticketProm, compras);
            });
        } catch (Exception e) {
            System.err.println("[ClienteController] fichaCRM: " + e.getMessage());
            return null;
        }
    }

    /** Busca un cliente por DNI para asociarlo a una venta en el POS. */
    public static ResultadoCliente buscarPorDni(String token, String dni) {
        if (!GestorSesion.esValido(token))
            return new ResultadoCliente(ResultadoCliente.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (dni == null || !dni.trim().matches("^[0-9]{8}$"))
            return new ResultadoCliente(ResultadoCliente.Estado.DATO_INVALIDO, "El DNI debe tener 8 dígitos.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Cliente c = clienteDAO.buscarPorDni(conn, dni.trim());
                if (c == null)
                    return new ResultadoCliente(ResultadoCliente.Estado.NO_ENCONTRADO,
                        "Cliente no registrado.", null);
                return new ResultadoCliente(ResultadoCliente.Estado.EXITO,
                    "Cliente encontrado: " + c.getNombresApellidos(), c);
            });
        } catch (Exception e) {
            return new ResultadoCliente(ResultadoCliente.Estado.ERROR_SISTEMA, "Error al buscar el cliente.", null);
        }
    }

    // ── Alta ─────────────────────────────────────────────────────────────────
    public static ResultadoCliente crear(String token, String dni, String nombresApellidos) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR)
                && !GestorSesion.tieneRol(token, Usuario.ROL_CAJERO))
            return new ResultadoCliente(ResultadoCliente.Estado.NO_AUTORIZADO,
                "No tiene permisos para crear clientes.", null);
        if (nombresApellidos == null || nombresApellidos.isBlank())
            return new ResultadoCliente(ResultadoCliente.Estado.DATO_INVALIDO, "El nombre es obligatorio.", null);
        if (dni != null && !dni.isBlank() && !dni.trim().matches("^[0-9]{8}$"))
            return new ResultadoCliente(ResultadoCliente.Estado.DATO_INVALIDO, "El DNI debe tener 8 dígitos.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                if (dni != null && !dni.isBlank()) {
                    Cliente exist = clienteDAO.buscarPorDni(conn, dni.trim());
                    if (exist != null)
                        return new ResultadoCliente(ResultadoCliente.Estado.DUPLICADO,
                            "Ya existe un cliente con ese DNI.", exist);
                }
                Cliente c = new Cliente();
                c.setDni(dni);
                c.setNombresApellidos(nombresApellidos.trim());
                clienteDAO.crearConIdGenerado(conn, c);
                return new ResultadoCliente(ResultadoCliente.Estado.EXITO,
                    "Cliente registrado correctamente.", c);
            });
        } catch (Exception e) {
            System.err.println("[ClienteController] crear: " + e.getMessage());
            return new ResultadoCliente(ResultadoCliente.Estado.ERROR_SISTEMA, "Error al registrar el cliente.", null);
        }
    }

    // ── Actualización ─────────────────────────────────────────────────────
    public static ResultadoCliente actualizar(String token, int idCliente, String dni,
                                               String nombresApellidos, String segmento) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return new ResultadoCliente(ResultadoCliente.Estado.NO_AUTORIZADO, "Se requiere rol Administrador.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Cliente c = clienteDAO.buscarPorId(conn, idCliente);
                if (c == null)
                    return new ResultadoCliente(ResultadoCliente.Estado.NO_ENCONTRADO, "Cliente no encontrado.", null);
                if (dni != null && !dni.isBlank()) {
                    Cliente dup = clienteDAO.buscarPorDni(conn, dni.trim());
                    if (dup != null && dup.getId() != idCliente)
                        return new ResultadoCliente(ResultadoCliente.Estado.DUPLICADO,
                            "Otro cliente ya tiene ese DNI.", null);
                }
                if (nombresApellidos != null && !nombresApellidos.isBlank())
                    c.setNombresApellidos(nombresApellidos.trim());
                if (dni != null) c.setDni(dni.isBlank() ? null : dni.trim());
                if (segmento != null && !segmento.isBlank()) c.setSegmento(segmento.trim());
                clienteDAO.actualizar(conn, c);
                return new ResultadoCliente(ResultadoCliente.Estado.EXITO, "Cliente actualizado.", c);
            });
        } catch (IllegalArgumentException ex) {
            return new ResultadoCliente(ResultadoCliente.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoCliente(ResultadoCliente.Estado.ERROR_SISTEMA, "Error al actualizar.", null);
        }
    }
}

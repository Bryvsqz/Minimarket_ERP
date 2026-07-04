package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DevolucionController (ERP) — procesamiento de devoluciones reconectado a BD.
 * Porta la lógica del TPS DevolucionController con DAOs JDBC, BigDecimal y ACID.
 */
public class DevolucionController {

    public static class ResultadoDevolucion {
        public enum Estado { EXITO, NO_AUTORIZADO, NO_ENCONTRADO, DATO_INVALIDO, ERROR_SISTEMA }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoDevolucion(Estado estado, String mensaje, Object dato) {
            this.estado = estado; this.mensaje = mensaje; this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /** Wrapper de ítem del ticket para mostrar en la vista de devoluciones. */
    public static class ItemTicket {
        public final int idProducto;
        public final String nombreProducto;
        public final int cantidad;
        public final BigDecimal precioUnitario;
        public final BigDecimal subtotal;

        public ItemTicket(int idProducto, String nombre, int cantidad,
                          BigDecimal precioUnitario, BigDecimal subtotal) {
            this.idProducto = idProducto; this.nombreProducto = nombre;
            this.cantidad = cantidad; this.precioUnitario = precioUnitario;
            this.subtotal = subtotal;
        }
    }

    private static final TicketDAO    ticketDAO  = new TicketDAO();
    private static final VentaDAO     ventaDAO   = new VentaDAO();
    private static final ItemVentaDAO itemDAO    = new ItemVentaDAO();
    private static final DevolucionDAO devDAO    = new DevolucionDAO();
    private static final ProductoDAO  productoDAO = new ProductoDAO();
    private static final MovimientoStockDAO movDAO = new MovimientoStockDAO();
    private static final LoteDAO      loteDAO    = new LoteDAO();   // FEFO en cambios de perecibles

    // ── HU-19 — Buscar ticket ───────────────────────────────────────────────
    public static ResultadoDevolucion buscarTicket(String token, String correlativo) {
        // Las devoluciones las opera el cajero desde el POS (admin/gerente también).
        // El campo idAdmin de la devolución guarda quién la procesó (puede ser el cajero).
        if (!GestorSesion.esValido(token))
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        if (correlativo == null || correlativo.isBlank())
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                "Ingrese el correlativo del ticket.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Ticket ticket = ticketDAO.buscarPorCorrelativo(conn, correlativo.trim());
                if (ticket == null)
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                        "Ticket no encontrado. Verifique el número.", null);
                if (!ticket.getFechaHora().toLocalDate().equals(LocalDate.now()))
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                        "Solo se permiten devoluciones del mismo día de compra.", null);

                Venta venta = ventaDAO.buscarPorId(conn, ticket.getIdVenta());
                if (venta == null || !Venta.ESTADO_COBRADA.equals(venta.getEstado()))
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                        "La venta asociada no existe o no fue cobrada.", null);

                List<ItemVenta> items = itemDAO.listarPorVenta(conn, venta.getId());
                // Agrupar líneas del mismo producto
                LinkedHashMap<Integer, ItemTicket> agrupado = new LinkedHashMap<>();
                for (ItemVenta i : items) {
                    ItemTicket ex = agrupado.get(i.getIdProducto());
                    BigDecimal precioEfectivo = VentaController.subtotal(i)
                        .divide(BigDecimal.valueOf(i.getCantidad()), 4, RoundingMode.HALF_UP);
                    BigDecimal sub = VentaController.subtotal(i);
                    if (ex == null) {
                        agrupado.put(i.getIdProducto(),
                            new ItemTicket(i.getIdProducto(), i.getNombreProducto(),
                                           i.getCantidad(), precioEfectivo, sub));
                    } else {
                        int nc = ex.cantidad + i.getCantidad();
                        BigDecimal ns = ex.subtotal.add(sub);
                        agrupado.put(i.getIdProducto(),
                            new ItemTicket(ex.idProducto, ex.nombreProducto, nc,
                                           ns.divide(BigDecimal.valueOf(nc), 4, RoundingMode.HALF_UP), ns));
                    }
                }
                // Descontar lo ya devuelto
                Map<Integer, Integer> yaDevuelto = new java.util.HashMap<>();
                for (Devolucion d : devDAO.listarPorVenta(conn, venta.getId()))
                    yaDevuelto.merge(d.getIdProducto(), d.getCantidad(), Integer::sum);

                List<ItemTicket> filas = new ArrayList<>();
                for (ItemTicket it : agrupado.values()) {
                    int pendiente = it.cantidad - yaDevuelto.getOrDefault(it.idProducto, 0);
                    if (pendiente <= 0) continue;
                    BigDecimal subPend = it.precioUnitario.multiply(BigDecimal.valueOf(pendiente))
                        .setScale(2, RoundingMode.HALF_UP);
                    filas.add(new ItemTicket(it.idProducto, it.nombreProducto,
                                             pendiente, it.precioUnitario, subPend));
                }
                if (filas.isEmpty())
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                        "Todos los productos de este ticket ya fueron devueltos.", null);

                return new ResultadoDevolucion(ResultadoDevolucion.Estado.EXITO,
                    "Ticket " + ticket.getCorrelativo() + " — " + filas.size() + " producto(s) disponibles.",
                    new Object[]{ticket, venta, filas});
            });
        } catch (Exception e) {
            System.err.println("[DevolucionController] buscarTicket: " + e.getMessage());
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                "No se pudo recuperar el ticket. Intente nuevamente.", null);
        }
    }

    // ── HU-19 — Procesar devolución (ACID) ─────────────────────────────────
    public static ResultadoDevolucion procesarDevolucion(String token,
                                                          int idVentaOriginal,
                                                          String correlativoTicket,
                                                          int idProducto,
                                                          String nombreProducto,
                                                          int cantidad,
                                                          BigDecimal montoDevolver,
                                                          String tipoResolucion,
                                                          String motivo) {
        // Las devoluciones las opera el cajero desde el POS (admin/gerente también).
        // El campo idAdmin de la devolución guarda quién la procesó (puede ser el cajero).
        if (!GestorSesion.esValido(token))
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        if (cantidad <= 0)
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                "La cantidad a devolver debe ser > 0.", null);
        if (montoDevolver == null || montoDevolver.signum() < 0)
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                "El monto a devolver no puede ser negativo.", null);
        try {
            Usuario admin = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                // Verificar cantidad vendida vs ya devuelta
                List<ItemVenta> items = itemDAO.listarPorVenta(conn, idVentaOriginal);
                int vendido = items.stream()
                    .filter(i -> i.getIdProducto() == idProducto)
                    .mapToInt(ItemVenta::getCantidad).sum();
                if (vendido == 0)
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                        "Ese producto no figura en el ticket original.", null);
                int yaDevuelto = devDAO.listarPorVenta(conn, idVentaOriginal).stream()
                    .filter(d -> d.getIdProducto() == idProducto)
                    .mapToInt(Devolucion::getCantidad).sum();
                int pendiente = vendido - yaDevuelto;
                if (cantidad > pendiente)
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                        "Cantidad excedida: quedan " + pendiente + " unidad(es) disponibles.", null);

                Producto producto = productoDAO.buscarPorId(conn, idProducto);
                if (producto == null)
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                        "Producto no encontrado en el catálogo.", null);

                boolean esCambio = Devolucion.TIPO_CAMBIO.equals(tipoResolucion);
                // Un perecible con lotes entrega por FEFO: el disponible real es el stock
                // vendible (no vencido), no el stock global del producto.
                boolean usaLotesFEFO = esCambio && producto.isEsPerecible()
                    && loteDAO.stockEnLotes(conn, idProducto) > 0;
                if (esCambio) {
                    int disponible = usaLotesFEFO ? loteDAO.stockVendible(conn, idProducto)
                                                  : producto.getStock();
                    if (disponible < cantidad)
                        return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                            "Stock insuficiente para el cambio. Disponible: " + disponible, null);
                }

                // 1. Registrar devolución
                Devolucion dev = new Devolucion();
                dev.setIdVentaOriginal(idVentaOriginal);
                dev.setCorrelativoTicket(correlativoTicket);
                dev.setIdProducto(idProducto);
                dev.setNombreProducto(nombreProducto);
                dev.setCantidad(cantidad);
                dev.setMontoDevolver(montoDevolver);
                dev.setTipoResolucion(tipoResolucion);
                dev.setMotivo(motivo);
                dev.setIdAdmin(admin.getId());
                dev.setNombreAdmin(admin.getUsuario());
                devDAO.crearConIdGenerado(conn, dev);

                // 2. Ajustar stock: CAMBIO descuenta (entrega nuevas unidades), REEMBOLSO no toca
                int stockAnt = producto.getStock();
                int stockNvo = stockAnt;
                String tipoMov;
                String refMov;
                if (esCambio) {
                    productoDAO.descontarStock(conn, idProducto, cantidad);
                    // Las unidades entregadas salen del lote que vence primero (FEFO),
                    // igual que en el cobro del POS — los lotes no quedan inflados.
                    if (usaLotesFEFO) {
                        int restante = cantidad;
                        for (Lote l : loteDAO.listarVendiblesFEFO(conn, idProducto)) {
                            if (restante <= 0) break;
                            int tomar = Math.min(restante, l.getStockLote());
                            if (tomar <= 0) continue;
                            loteDAO.descontarStock(conn, l.getId(), tomar);
                            restante -= tomar;
                        }
                        if (restante > 0)
                            throw new java.sql.SQLException(
                                "Stock FEFO insuficiente para " + producto.getNombre());
                    }
                    stockNvo = stockAnt - cantidad;
                    tipoMov = MovimientoStock.TIPO_VENTA;
                    refMov  = "Cambio ticket " + correlativoTicket;
                } else {
                    tipoMov = MovimientoStock.TIPO_DEVOLUCION;
                    refMov  = "Reembolso ticket " + correlativoTicket + " (producto retenido)";
                }

                // 3. Movimiento de auditoría
                MovimientoStock mov = new MovimientoStock();
                mov.setIdProducto(idProducto);
                mov.setNombreProducto(nombreProducto);
                mov.setTipo(tipoMov);
                mov.setStockAnterior(stockAnt);
                mov.setStockNuevo(stockNvo);
                mov.setPrecioCompraUnit(null);
                mov.setIdUsuario(admin.getId());
                mov.setNombreUsuario(admin.getUsuario());
                mov.setReferencia(refMov);
                movDAO.crear(conn, mov);

                return new ResultadoDevolucion(ResultadoDevolucion.Estado.EXITO,
                    String.format("Devolución procesada: %s x%d — S/ %.2f",
                        nombreProducto, cantidad, montoDevolver), dev);
            });
        } catch (Exception e) {
            System.err.println("[DevolucionController] procesarDevolucion: " + e.getMessage());
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                "Error al procesar la devolución. Los datos NO fueron guardados.", null);
        }
    }

    public static List<Devolucion> listarTodas(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> devDAO.listarTodas(conn));
        } catch (Exception e) { return new ArrayList<>(); }
    }
}

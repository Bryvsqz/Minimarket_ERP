package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * VentaController (ERP) — lógica de ventas reconectada a PostgreSQL.
 *
 * Diferencias clave frente al TPS:
 *   - Montos en BigDecimal (nunca double).
 *   - El cobro es completamente ACID: venta + ítems + stock + movimiento + ticket
 *     se escriben en un único enTransaccion. Si algo falla, el rollback es automático.
 *   - La vista mantiene en memoria Venta + List<ItemVenta>; el controlador recibe
 *     ambas listas como parámetros y opera sobre ellas (MVC estricto).
 *   - Se valida GestorSesion (ERP) en lugar del TokenManager del TPS.
 */
public class VentaController {

    public static class ResultadoOperacion {
        public enum Estado {
            EXITO, NO_AUTORIZADO, DATO_INVALIDO, NO_ENCONTRADO, ERROR_SISTEMA
        }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoOperacion(Estado estado, String mensaje, Object dato) {
            this.estado = estado;
            this.mensaje = mensaje;
            this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    // DAOs de instancia (se instancian una vez: son stateless, thread-safe)
    private static final ProductoDAO  productoDAO  = new ProductoDAO();
    private static final VentaDAO     ventaDAO     = new VentaDAO();
    private static final ItemVentaDAO itemDAO      = new ItemVentaDAO();
    private static final TicketDAO    ticketDAO    = new TicketDAO();
    private static final TurnoDAO     turnoDAO     = new TurnoDAO();
    private static final MovimientoStockDAO movDAO = new MovimientoStockDAO();

    // ====================================================================
    //   Helpers de cálculo (sin BD — operan solo en memoria)
    // ====================================================================

    /** Subtotal de un ítem = precio * cantidad * (1 - descuento/100). */
    public static BigDecimal subtotal(ItemVenta item) {
        BigDecimal factor = BigDecimal.ONE.subtract(
            item.getDescuento().divide(new BigDecimal("100"), 4, RoundingMode.HALF_UP));
        return item.getPrecioUnitario()
            .multiply(BigDecimal.valueOf(item.getCantidad()))
            .multiply(factor)
            .setScale(2, RoundingMode.HALF_UP);
    }

    /** Total acumulado de la lista de ítems en memoria. */
    public static BigDecimal calcularTotal(List<ItemVenta> items) {
        return items.stream().map(VentaController::subtotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Cuántas unidades del producto dado ya están en el ticket (en memoria). */
    public static int cantidadEnTicket(List<ItemVenta> items, int idProducto) {
        return items.stream()
            .filter(i -> i.getIdProducto() == idProducto)
            .mapToInt(ItemVenta::getCantidad).sum();
    }

    // ====================================================================
    //   HU-02 — Escanear producto por código de barras
    // ====================================================================
    public static ResultadoOperacion escanearProducto(String token, Venta venta,
                                                       List<ItemVenta> items, String codigoBarras) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Producto p = productoDAO.buscarPorCodigoBarras(conn, codigoBarras);
                if (p == null || !Producto.ESTADO_ACTIVO.equals(p.getEstado()))
                    return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                        "Producto no encontrado. Use búsqueda manual (F4).", null);
                if (p.getPrecioVenta() == null)
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Precio no configurado para este producto.", null);
                int yaEnTicket = cantidadEnTicket(items, p.getId());
                if (p.getStock() - yaEnTicket <= 0)
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Sin stock disponible para " + p.getNombre()
                        + ". Stock: " + p.getStock() + ", en ticket: " + yaEnTicket, null);

                ItemVenta item = crearItem(p, 1);
                agregarOAcumularItem(items, item);
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    p.getNombre() + " agregado.", item);
            });
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al escanear el producto. Intente de nuevo.", null);
        }
    }

    // ====================================================================
    //   HU-03 — Búsqueda manual por nombre
    // ====================================================================
    public static ResultadoOperacion buscarProductoManual(String token, String texto) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Producto> lista = productoDAO.buscarPorNombre(conn, texto);
                if (lista.isEmpty())
                    return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                        "No se encontraron productos.", null);
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    lista.size() + " resultado(s).", lista);
            });
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA, "Error al buscar.", null);
        }
    }

    public static ResultadoOperacion agregarProductoManual(String token, List<ItemVenta> items,
                                                            int idProducto, int cantidad) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (cantidad <= 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "La cantidad debe ser > 0.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Producto p = productoDAO.buscarPorId(conn, idProducto);
                if (p == null || !Producto.ESTADO_ACTIVO.equals(p.getEstado()))
                    return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO, "Producto no disponible.", null);
                int yaEnTicket = cantidadEnTicket(items, p.getId());
                int disponible = p.getStock() - yaEnTicket;
                if (cantidad > disponible)
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Stock insuficiente. Disponible: " + disponible, null);

                ItemVenta item = crearItem(p, cantidad);
                agregarOAcumularItem(items, item);
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    p.getNombre() + " x" + cantidad + " agregado.", item);
            });
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA, "Error al agregar.", null);
        }
    }

    // ====================================================================
    //   Cambio de cantidad y eliminación de ítems en el ticket
    // ====================================================================
    public static ResultadoOperacion cambiarCantidadItem(String token, List<ItemVenta> items,
                                                          int indice, int nuevaCantidad) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (indice < 0 || indice >= items.size())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ítem no encontrado.", null);
        if (nuevaCantidad <= 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "La cantidad debe ser > 0. Para eliminar use F3.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                ItemVenta item = items.get(indice);
                Producto p = productoDAO.buscarPorId(conn, item.getIdProducto());
                if (p == null)
                    return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                        "El producto ya no existe.", null);
                int enOtras = cantidadEnTicket(items, p.getId()) - item.getCantidad();
                if (enOtras + nuevaCantidad > p.getStock())
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Stock insuficiente. Disponible: " + (p.getStock() - enOtras), null);
                item.setCantidad(nuevaCantidad);
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    p.getNombre() + " → " + nuevaCantidad + " und.", item);
            });
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA, "Error al cambiar cantidad.", null);
        }
    }

    public static ResultadoOperacion aplicarDescuento(String token, List<ItemVenta> items,
                                                       int[] indices, double porcentaje) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (porcentaje < 0 || porcentaje > 100)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "El descuento debe estar entre 0 y 100.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket vacío.", null);

        int[] idx = (indices == null || indices.length == 0)
            ? indicesTodos(items) : indices;
        BigDecimal desc = BigDecimal.valueOf(porcentaje);
        for (int i : idx) {
            if (i >= 0 && i < items.size()) items.get(i).setDescuento(desc);
        }
        String msg = (indices == null || indices.length == 0)
            ? String.format("Descuento %.0f%% aplicado al ticket.", porcentaje)
            : String.format("Descuento %.0f%% en %d ítem(s).", porcentaje, idx.length);
        return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO, msg, null);
    }

    public static ResultadoOperacion eliminarProductos(String token, List<ItemVenta> items, int[] indices) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket ya vacío.", null);
        if (indices == null || indices.length == 0) {
            items.clear();
            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO, "Venta cancelada.", null);
        }
        int[] copia = indices.clone();
        Arrays.sort(copia);
        for (int i = copia.length - 1; i >= 0; i--) {
            if (copia[i] >= 0 && copia[i] < items.size()) items.remove(copia[i]);
        }
        return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
            copia.length + " ítem(s) eliminado(s).", null);
    }

    // ====================================================================
    //   HU-05/06/07 — Cobro (ACID completo)
    // ====================================================================
    public static ResultadoOperacion cobrarEfectivo(String token, Venta venta,
                                                     List<ItemVenta> items, BigDecimal montoRecibido) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket vacío.", null);
        if (montoRecibido == null || montoRecibido.signum() <= 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "El monto recibido debe ser > 0.", null);
        BigDecimal total = calcularTotal(items);
        if (montoRecibido.compareTo(total) < 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                String.format("Monto insuficiente. Faltan S/ %.2f.", total.subtract(montoRecibido)), null);

        BigDecimal vuelto = montoRecibido.subtract(total).setScale(2, RoundingMode.HALF_UP);
        venta.setMetodoPago(Venta.PAGO_EFECTIVO);
        venta.setTotal(total);
        return finalizarCobro(venta, items, montoRecibido, vuelto,
            GestorSesion.getUsuario(token));
    }

    public static ResultadoOperacion cobrarDigital(String token, Venta venta,
                                                    List<ItemVenta> items, String metodo) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket vacío.", null);
        String m = metodo.toUpperCase().trim();
        if (!m.equals(Venta.PAGO_YAPE) && !m.equals(Venta.PAGO_PLIN))
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Método de pago inválido.", null);

        BigDecimal total = calcularTotal(items);
        venta.setMetodoPago(m);
        venta.setTotal(total);
        return finalizarCobro(venta, items, total, BigDecimal.ZERO,
            GestorSesion.getUsuario(token));
    }

    // ── Núcleo transaccional del cobro ──────────────────────────────────────
    private static ResultadoOperacion finalizarCobro(Venta venta, List<ItemVenta> items,
                                                      BigDecimal montoPagado, BigDecimal vuelto,
                                                      Usuario cajero) {
        try {
            return BaseDAO.enTransaccion(conn -> {
                // 1. Asegurar turno activo
                Turno turno = turnoDAO.obtenerAbierto(conn);
                if (turno == null) {
                    Turno nuevo = new Turno();
                    nuevo.setIdUsuarioApertura(cajero.getId());
                    turnoDAO.crearConIdGenerado(conn, nuevo);
                    turno = nuevo;
                }
                venta.setIdTurno(turno.getId());
                venta.setEstado(Venta.ESTADO_COBRADA);

                // 2. Persistir cabecera de venta
                int idVenta = ventaDAO.crearConIdGenerado(conn, venta);

                // 3. Asignar idVenta a cada item y persistir el lote
                for (ItemVenta i : items) i.setIdVenta(idVenta);
                itemDAO.crearLote(conn, items);

                // 4. Descontar stock y registrar movimientos de auditoría
                for (ItemVenta item : items) {
                    Producto p = productoDAO.buscarPorId(conn, item.getIdProducto());
                    if (p == null) continue;
                    int stockAnt = p.getStock();
                    productoDAO.descontarStock(conn, item.getIdProducto(), item.getCantidad());
                    int stockNvo = stockAnt - item.getCantidad();

                    MovimientoStock mov = new MovimientoStock();
                    mov.setIdProducto(p.getId());
                    mov.setNombreProducto(p.getNombre());
                    mov.setTipo(MovimientoStock.TIPO_VENTA);
                    mov.setStockAnterior(stockAnt);
                    mov.setStockNuevo(stockNvo);
                    mov.setPrecioCompraUnit(null);
                    mov.setIdUsuario(cajero.getId());
                    mov.setNombreUsuario(cajero.getUsuario());
                    mov.setReferencia("Venta #" + idVenta);
                    movDAO.crear(conn, mov);
                }

                // 5. Emitir ticket
                int numCorr = ticketDAO.siguienteNumeroCorrelativo(conn);
                Ticket ticket = new Ticket();
                ticket.setCorrelativo(Ticket.generarCorrelativo(numCorr));
                ticket.setIdVenta(idVenta);
                ticket.setTotalCobrado(venta.getTotal());
                ticket.setMontoPagado(montoPagado);
                ticket.setVuelto(vuelto);
                ticket.setImpreso(true);
                ticketDAO.crearConIdGenerado(conn, ticket);

                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    String.format("Cobro exitoso. Total: S/ %.2f — Vuelto: S/ %.2f",
                        venta.getTotal(), vuelto), ticket);
            });
        } catch (Exception e) {
            System.err.println("[VentaController] Error en cobro: " + e.getMessage());
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al procesar el cobro. La venta NO fue guardada.", null);
        }
    }

    // ── Helpers internos ────────────────────────────────────────────────────
    private static ItemVenta crearItem(Producto p, int cantidad) {
        ItemVenta item = new ItemVenta();
        item.setIdProducto(p.getId());
        item.setNombreProducto(p.getNombre());
        item.setCantidad(cantidad);
        item.setPrecioUnitario(p.getPrecioVenta());
        item.setDescuento(BigDecimal.ZERO);
        return item;
    }

    /** Si ya existe un ítem del mismo producto en el ticket, suma la cantidad; si no, agrega. */
    private static void agregarOAcumularItem(List<ItemVenta> items, ItemVenta nuevoItem) {
        for (ItemVenta existente : items) {
            if (existente.getIdProducto() == nuevoItem.getIdProducto()) {
                existente.setCantidad(existente.getCantidad() + nuevoItem.getCantidad());
                return;
            }
        }
        items.add(nuevoItem);
    }

    private static int[] indicesTodos(List<ItemVenta> items) {
        int[] r = new int[items.size()];
        for (int i = 0; i < r.length; i++) r[i] = i;
        return r;
    }
}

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
    private static final ParametroDAO        parametroDAO = new ParametroDAO();
    private static final ClienteDAO          clienteDAO   = new ClienteDAO();
    private static final MovimientoPuntosDAO movPuntosDAO = new MovimientoPuntosDAO();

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

    /**
     * Lista los productos activos para la búsqueda manual EN VIVO del POS: la vista
     * los carga una vez y filtra en memoria mientras el cajero escribe.
     * (El descuento manual del cajero se retiró: los descuentos por línea vienen de
     * las promociones automáticas (RF-VEN-02) o del canje de puntos (RF-VEN-01).)
     */
    public static List<Producto> listarProductosActivos(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(productoDAO::listarActivos);
        } catch (Exception e) { return new ArrayList<>(); }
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
    public static ResultadoOperacion cobrarEfectivo(String token, Venta venta, List<ItemVenta> items,
                                                     BigDecimal montoRecibido,
                                                     int puntosCanje, BigDecimal descuentoCanje) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket vacío.", null);

        BigDecimal desc = normalizarCanje(descuentoCanje);
        BigDecimal bruto = calcularTotal(items);
        if (desc.compareTo(bruto) > 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "El canje de puntos no puede superar el total del ticket.", null);
        BigDecimal total = bruto.subtract(desc);

        if (montoRecibido == null || montoRecibido.signum() < 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "El monto recibido no es válido.", null);
        if (total.signum() > 0 && montoRecibido.compareTo(total) < 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                String.format("Monto insuficiente. Faltan S/ %.2f.", total.subtract(montoRecibido)), null);

        BigDecimal vuelto = montoRecibido.subtract(total).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        venta.setMetodoPago(Venta.PAGO_EFECTIVO);
        venta.setTotal(total);
        return finalizarCobro(venta, items, montoRecibido, vuelto,
            GestorSesion.getUsuario(token), puntosCanje, desc);
    }

    public static ResultadoOperacion cobrarDigital(String token, Venta venta, List<ItemVenta> items,
                                                    String metodo,
                                                    int puntosCanje, BigDecimal descuentoCanje) {
        if (!GestorSesion.esValido(token))
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO, "Sesión no válida.", null);
        if (items.isEmpty())
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Ticket vacío.", null);
        String m = metodo.toUpperCase().trim();
        if (!m.equals(Venta.PAGO_YAPE) && !m.equals(Venta.PAGO_PLIN))
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, "Método de pago inválido.", null);

        BigDecimal desc = normalizarCanje(descuentoCanje);
        BigDecimal bruto = calcularTotal(items);
        if (desc.compareTo(bruto) > 0)
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "El canje de puntos no puede superar el total del ticket.", null);
        BigDecimal total = bruto.subtract(desc);

        venta.setMetodoPago(m);
        venta.setTotal(total);
        return finalizarCobro(venta, items, total, BigDecimal.ZERO,
            GestorSesion.getUsuario(token), puntosCanje, desc);
    }

    /** Datos del cobro para construir el comprobante: ticket + fidelización (RF-VEN-01). */
    public static class ResultadoCobro {
        public final Ticket ticket;
        public final int puntosGanados;
        public final int puntosCanjeados;
        public final BigDecimal descuentoCanje;
        public final int saldoFinal;
        public ResultadoCobro(Ticket ticket, int puntosGanados, int puntosCanjeados,
                              BigDecimal descuentoCanje, int saldoFinal) {
            this.ticket = ticket; this.puntosGanados = puntosGanados;
            this.puntosCanjeados = puntosCanjeados; this.descuentoCanje = descuentoCanje;
            this.saldoFinal = saldoFinal;
        }
    }

    // ── Núcleo transaccional del cobro ──────────────────────────────────────
    private static ResultadoOperacion finalizarCobro(Venta venta, List<ItemVenta> items,
                                                      BigDecimal montoPagado, BigDecimal vuelto,
                                                      Usuario cajero,
                                                      int puntosCanje, BigDecimal descuentoCanje) {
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

                // 6. Fidelización (RF-VEN-01) — solo si la venta tiene cliente:
                //    primero se descuenta el canje (ya reflejado en el total) y luego
                //    se acumulan puntos sobre el total efectivamente cobrado.
                int puntosGanados = 0, saldoFinal = 0;
                Integer idCliente = venta.getIdCliente();
                if (idCliente != null) {
                    if (puntosCanje > 0 && descuentoCanje != null && descuentoCanje.signum() > 0) {
                        clienteDAO.actualizarPuntos(conn, idCliente, -puntosCanje);
                        MovimientoPuntos mc = new MovimientoPuntos();
                        mc.setIdCliente(idCliente);
                        mc.setTipo(MovimientoPuntos.CANJE);
                        mc.setPuntos(puntosCanje);
                        mc.setEquivalenteSoles(descuentoCanje);
                        mc.setIdVenta(idVenta);
                        movPuntosDAO.crear(conn, mc);
                    }
                    BigDecimal tasa = leerTasaPuntos(conn);
                    puntosGanados = venta.getTotal().multiply(tasa).setScale(0, RoundingMode.DOWN).intValue();
                    if (puntosGanados > 0) {
                        clienteDAO.actualizarPuntos(conn, idCliente, puntosGanados);
                        MovimientoPuntos ma = new MovimientoPuntos();
                        ma.setIdCliente(idCliente);
                        ma.setTipo(MovimientoPuntos.ACUMULA);
                        ma.setPuntos(puntosGanados);
                        ma.setIdVenta(idVenta);
                        movPuntosDAO.crear(conn, ma);
                    }
                    saldoFinal = movPuntosDAO.saldoDe(conn, idCliente);
                }

                ResultadoCobro datos = new ResultadoCobro(ticket, puntosGanados,
                    puntosCanje, descuentoCanje == null ? BigDecimal.ZERO : descuentoCanje, saldoFinal);
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    String.format("Cobro exitoso. Total: S/ %.2f — Vuelto: S/ %.2f",
                        venta.getTotal(), vuelto), datos);
            });
        } catch (Exception e) {
            System.err.println("[VentaController] Error en cobro: " + e.getMessage());
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al procesar el cobro. La venta NO fue guardada.", null);
        }
    }

    /** El canje nunca es negativo; null se trata como 0. */
    private static BigDecimal normalizarCanje(BigDecimal desc) {
        if (desc == null || desc.signum() < 0) return BigDecimal.ZERO;
        return desc.setScale(2, RoundingMode.HALF_UP);
    }

    /** Tasa de acumulación (puntos por sol); 1.0 si el parámetro falta o es inválido. */
    private static BigDecimal leerTasaPuntos(java.sql.Connection conn) throws java.sql.SQLException {
        String v = parametroDAO.buscarValor(conn, FidelizacionController.K_PUNTOS_POR_SOL);
        try { return (v == null) ? BigDecimal.ONE : new BigDecimal(v.trim()); }
        catch (NumberFormatException e) { return BigDecimal.ONE; }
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

}

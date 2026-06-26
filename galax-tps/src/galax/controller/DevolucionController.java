package galax.controller;

import galax.model.dao.DevolucionDAO;
import galax.model.dao.ItemVentaDAO;
import galax.model.dao.MovimientoStockDAO;
import galax.model.dao.ProductoDAO;
import galax.model.dao.TicketDAO;
import galax.model.dao.VentaDAO;
import galax.model.entities.Devolucion;
import galax.model.entities.ItemVenta;
import galax.model.entities.MovimientoStock;
import galax.model.entities.Producto;
import galax.model.entities.Ticket;
import galax.model.entities.Usuario;
import galax.model.entities.Venta;
import galax.util.TokenManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * DevolucionController - Procesamiento de devoluciones (HU-GALAX-19).
 *
 * Cubre los 3 escenarios de HU-19:
 *   esc.1 Positivo : devolución procesada con ticket válido. El impacto
 *                    en stock depende del tipo: REEMBOLSO no toca el stock
 *                    (defectuoso retenido); CAMBIO descuenta las unidades
 *                    nuevas entregadas al cliente.
 *   esc.2 Negativo : ticket no encontrado en el sistema -> rechazo
 *   esc.3 Fallo    : error al guardar -> ningún cambio queda parcial
 *
 * Toda devolución requiere rol ADMINISTRADOR. Al procesarse:
 *   - Se registra una entrada en data/devoluciones.txt con los datos completos
 *   - Se aumenta el stock del producto devuelto
 *   - Se crea un movimiento de stock tipo DEVOLUCION para la auditoría
 *
 * No modificamos la venta original ni el ticket: la devolución es un
 * registro adicional que el reporte de ventas puede cruzar para mostrar
 * el neto.
 */
public class DevolucionController {

    public static class ResultadoDevolucion {
        public enum Estado { EXITO, NO_AUTORIZADO, NO_ENCONTRADO, DATO_INVALIDO, ERROR_SISTEMA }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoDevolucion(Estado estado, String mensaje, Object dato) {
            this.estado = estado;
            this.mensaje = mensaje;
            this.dato = dato;
        }

        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /**
     * Wrapper que la vista usa para mostrar los items de un ticket
     * y dejar que el admin elija cuál devolver.
     */
    public static class ItemTicket {
        public final int idProducto;
        public final String nombreProducto;
        public final int cantidad;
        public final double precioUnitario;
        public final double subtotal;

        public ItemTicket(int idProducto, String nombreProducto, int cantidad,
                          double precioUnitario, double subtotal) {
            this.idProducto = idProducto;
            this.nombreProducto = nombreProducto;
            this.cantidad = cantidad;
            this.precioUnitario = precioUnitario;
            this.subtotal = subtotal;
        }
    }

    // ====================================================================
    //   Búsqueda del ticket original
    // ====================================================================

    /**
     * Busca un ticket por su correlativo (ej. "GLX-000023") y, si existe,
     * retorna sus items para que el admin elija cuáles devolver.
     *
     * @return ResultadoDevolucion con un List<ItemTicket> en .dato si fue exitoso
     */
    public static ResultadoDevolucion buscarTicket(String token, String correlativo) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }
        if (correlativo == null || correlativo.trim().isEmpty()) {
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                "Ingrese el correlativo del ticket.", null);
        }
        try {
            // HU-19 esc.2: si el ticket no existe, rechazar
            Ticket ticket = TicketDAO.buscarPorCorrelativo(correlativo.trim().toUpperCase());
            if (ticket == null) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                    "No se encontró registro de la venta. No es posible procesar la devolución sin comprobante.",
                    null);
            }
            // Solo se permiten devoluciones del mismo día de compra
            if (!ticket.getFechaHora().toLocalDate().equals(LocalDate.now())) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "Solo se permiten devoluciones de compras realizadas el mismo día. "
                    + "Este ticket fue emitido el "
                    + ticket.getFechaHora().format(
                        java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) + ".",
                    null);
            }
            // Cargar la venta y sus items
            Venta venta = VentaDAO.buscarPorId(ticket.getIdVenta());
            if (venta == null || !venta.estaCobrada()) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                    "La venta asociada no existe o no fue cobrada.", null);
            }
            List<ItemVenta> items = ItemVentaDAO.listarPorVenta(venta.getId());

            // HU-19 ampliación: agrupar varias líneas del mismo producto en
            // una sola fila con la cantidad sumada. Antes, si una venta tenía
            // 3 unidades de un mismo producto, aparecían 3 filas separadas
            // y el admin no podía devolver de un solo paso.
            java.util.LinkedHashMap<Integer, ItemTicket> agrupado = new java.util.LinkedHashMap<>();
            for (ItemVenta i : items) {
                ItemTicket existente = agrupado.get(i.getIdProducto());
                if (existente == null) {
                    // El precio unitario que guardamos es el EFECTIVO (ya con el
                    // descuento aplicado), no el precio de lista. Así el monto a
                    // reembolsar = precioUnitario x cantidad coincide con lo que
                    // el cliente realmente pagó. Si la línea no tuvo descuento,
                    // subtotal/cantidad == precio de lista.
                    agrupado.put(i.getIdProducto(), new ItemTicket(
                        i.getIdProducto(),
                        i.getNombreProducto(),
                        i.getCantidad(),
                        i.getSubtotal() / i.getCantidad(),
                        i.getSubtotal()
                    ));
                } else {
                    // Acumular cantidades y subtotales. Si los precios unitarios
                    // difieren (por descuento aplicado a una línea pero no a otra),
                    // promediamos para que el monto de devolución mantenga coherencia.
                    int nuevaCant = existente.cantidad + i.getCantidad();
                    double nuevoSubtotal = existente.subtotal + i.getSubtotal();
                    double precioProm = nuevoSubtotal / nuevaCant;
                    agrupado.put(i.getIdProducto(), new ItemTicket(
                        existente.idProducto,
                        existente.nombreProducto,
                        nuevaCant,
                        precioProm,
                        nuevoSubtotal
                    ));
                }
            }

            // Descontar las unidades ya devueltas (REEMBOLSO o CAMBIO) de
            // este ticket para que el admin no pueda devolver dos veces lo
            // mismo. Si para un producto ya se devolvió todo, se omite.
            java.util.Map<Integer, Integer> yaDevueltoPorProducto = new java.util.HashMap<>();
            for (Devolucion d : DevolucionDAO.listarPorVenta(venta.getId())) {
                yaDevueltoPorProducto.merge(d.getIdProducto(), d.getCantidad(), Integer::sum);
            }

            List<ItemTicket> filas = new ArrayList<>();
            for (ItemTicket it : agrupado.values()) {
                int yaDevueltas = yaDevueltoPorProducto.getOrDefault(it.idProducto, 0);
                int disponible = it.cantidad - yaDevueltas;
                if (disponible <= 0) continue; // ya se devolvieron todas
                // Reconstruir el ItemTicket con la cantidad y subtotal pendientes
                double subtotalPendiente = it.precioUnitario * disponible;
                filas.add(new ItemTicket(
                    it.idProducto, it.nombreProducto,
                    disponible, it.precioUnitario, subtotalPendiente));
            }

            // Empaquetamos: ticket + venta + items para la vista
            Object[] data = new Object[]{ticket, venta, filas};
            String mensajeExtra = "";
            int totalDevueltas = yaDevueltoPorProducto.values().stream()
                .mapToInt(Integer::intValue).sum();
            if (totalDevueltas > 0) {
                mensajeExtra = " (" + totalDevueltas + " unidad(es) ya devueltas previamente)";
            }
            if (filas.isEmpty()) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "Todos los productos de este ticket ya fueron devueltos." + mensajeExtra,
                    null);
            }
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.EXITO,
                "Ticket " + ticket.getCorrelativo() + " encontrado con "
                + filas.size() + " producto(s) disponible(s) para devolución" + mensajeExtra + ".",
                data);
        } catch (Exception e) {
            System.err.println("[DevolucionController] Error al buscar ticket: " + e.getMessage());
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                "No se pudo recuperar el ticket. Intente nuevamente.", null);
        }
    }

    // ====================================================================
    //   HU-19 esc.1 - Procesar devolución
    // ====================================================================

    /**
     * Procesa la devolución de un producto. Crea el registro de devolución,
     * suma el stock devuelto al inventario y deja constancia del movimiento.
     *
     * El monto a devolver se calcula en la vista como (precio unitario
     * EFECTIVO) x (cantidad), donde el precio efectivo ya incluye el descuento
     * que se aplicó en la venta original (ver buscarTicket). De este modo el
     * reembolso devuelve exactamente lo que el cliente pagó, no el precio de
     * lista. El controller recibe ese monto ya calculado y solo valida que no
     * sea negativo.
     */
    public static ResultadoDevolucion procesarDevolucion(String token,
                                                          int idVentaOriginal,
                                                          String correlativoTicket,
                                                          int idProducto,
                                                          String nombreProducto,
                                                          int cantidad,
                                                          double montoDevolver,
                                                          String tipoResolucion,
                                                          String motivo) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }
        try {
            // Validaciones de entrada
            if (cantidad <= 0) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "La cantidad a devolver debe ser mayor a 0.", null);
            }
            if (montoDevolver < 0) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "El monto a devolver no puede ser negativo.", null);
            }

            // Verificar cuánto se vendió originalmente y cuánto ya se devolvió
            // de este producto en este ticket. La nueva cantidad no puede
            // superar el saldo pendiente (cubre el caso de doble devolución).
            int vendidoOriginal = 0;
            for (galax.model.entities.ItemVenta i :
                    galax.model.dao.ItemVentaDAO.listarPorVenta(idVentaOriginal)) {
                if (i.getIdProducto() == idProducto) vendidoOriginal += i.getCantidad();
            }
            int yaDevuelto = 0;
            for (Devolucion d : DevolucionDAO.listarPorVenta(idVentaOriginal)) {
                if (d.getIdProducto() == idProducto) yaDevuelto += d.getCantidad();
            }
            int pendiente = vendidoOriginal - yaDevuelto;
            if (vendidoOriginal == 0) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "Ese producto no figura en el ticket original.", null);
            }
            if (cantidad > pendiente) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "Cantidad excedida: del ticket quedan " + pendiente + " unidad(es) "
                    + "disponibles para devolución (" + yaDevuelto + " ya devuelta(s) de "
                    + vendidoOriginal + ").", null);
            }

            // Localizar el producto vigente del catálogo para impactar stock
            Producto producto = ProductoDAO.buscarPorId(idProducto);
            if (producto == null) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.NO_ENCONTRADO,
                    "El producto ya no existe en el catálogo.", null);
            }

            // Validación de stock para CAMBIO: el cambio entrega unidades
            // nuevas al cliente, así que requiere stock disponible suficiente
            // en este momento. Sin esta verificación, el sistema permitía
            // procesar cambios que dejaban el stock en 0 con clamping silencioso
            // (ej. 8 disponibles, "cambio" de 9 -> stock = max(0, 8-9) = 0).
            if (Devolucion.TIPO_CAMBIO.equals(tipoResolucion)
                    && producto.getStock() < cantidad) {
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                    "Stock insuficiente para realizar el cambio de '" + nombreProducto
                    + "': se solicitan " + cantidad + " unidad(es) pero solo hay "
                    + producto.getStock() + " disponible(s) en inventario.", null);
            }

            Usuario admin = TokenManager.getUsuario(token);

            // Crear el registro de devolución
            Devolucion dev = new Devolucion();
            dev.setIdVentaOriginal(idVentaOriginal);
            dev.setCorrelativoTicket(correlativoTicket);
            dev.setIdProducto(idProducto);
            dev.setNombreProducto(nombreProducto);
            dev.setCantidad(cantidad);
            dev.setMontoDevolver(montoDevolver);
            dev.setTipoResolucion(tipoResolucion);
            dev.setMotivo(motivo == null ? "" : motivo);
            dev.setIdAdminAutoriza(admin.getId());
            dev.setNombreAdmin(admin.getUsuario());

            // Cálculo del impacto en stock según el tipo (HU-19 ampliación):
            //   REEMBOLSO: el producto devuelto está defectuoso, NO se
            //              reingresa al stock hasta una revisión manual.
            //              El stock se mantiene igual.
            //   CAMBIO:    el cliente devuelve el defectuoso PERO se le
            //              entregan unidades nuevas del mismo producto. La
            //              salida neta es 'cantidad' unidades del stock
            //              (las defectuosas no vuelven hasta revisión).
            int stockAnterior = producto.getStock();
            int stockNuevo;
            String tipoMovimiento;
            String refMovimiento;
            if (Devolucion.TIPO_CAMBIO.equals(tipoResolucion)) {
                // Ya validamos arriba que hay stock suficiente. Aquí no clamp:
                // si por alguna razón quedara negativo, abortamos en vez de
                // ocultarlo con Math.max(0, ...).
                if (stockAnterior < cantidad) {
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO,
                        "Stock insuficiente para realizar el cambio de '" + nombreProducto
                        + "': hay " + stockAnterior + " disponible(s) y se solicitan "
                        + cantidad + ".", null);
                }
                stockNuevo = stockAnterior - cantidad;
                producto.setStock(stockNuevo);
                tipoMovimiento = MovimientoStock.TIPO_VENTA; // salida por cambio
                refMovimiento  = "Cambio por devolución ticket " + correlativoTicket;
            } else {
                // REEMBOLSO: ningún cambio en stock
                stockNuevo = stockAnterior;
                tipoMovimiento = MovimientoStock.TIPO_DEVOLUCION;
                refMovimiento  = "Reembolso ticket " + correlativoTicket
                    + " (producto defectuoso retenido)";
            }

            // 1) Persistir devolución
            if (!DevolucionDAO.crear(dev)) {
                producto.setStock(stockAnterior); // rollback en memoria
                return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                    "Error al procesar la devolución. Los datos no fueron guardados. Intente nuevamente.",
                    null);
            }
            // 2) Persistir nuevo stock solo si cambió
            if (stockNuevo != stockAnterior) {
                if (!ProductoDAO.actualizar(producto)) {
                    producto.setStock(stockAnterior); // rollback en memoria
                    return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                        "Devolución registrada pero no se pudo actualizar el inventario. Notifique al soporte.",
                        null);
                }
            }
            // 3) Registrar movimiento de auditoría (no aborta si falla).
            //    Para REEMBOLSO el movimiento es informativo (stockAnt = stockNvo).
            try {
                MovimientoStock mov = new MovimientoStock();
                mov.setIdProducto(idProducto);
                mov.setNombreProducto(nombreProducto);
                mov.setTipo(tipoMovimiento);
                mov.setStockAnterior(stockAnterior);
                mov.setStockNuevo(stockNuevo);
                mov.setPrecioCompraUnit(0);
                mov.setIdUsuario(admin.getId());
                mov.setNombreUsuario(admin.getUsuario());
                mov.setReferencia(refMovimiento);
                MovimientoStockDAO.crear(mov);
            } catch (Exception e) {
                System.err.println("[DevolucionController] Aviso: no se pudo registrar el movimiento de stock: "
                    + e.getMessage());
            }

            return new ResultadoDevolucion(ResultadoDevolucion.Estado.EXITO,
                String.format("Devolución procesada: %s x%d - Monto: S/ %.2f",
                    nombreProducto, cantidad, montoDevolver), dev);

        } catch (IllegalArgumentException ex) {
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[DevolucionController] Error: " + e.getMessage());
            return new ResultadoDevolucion(ResultadoDevolucion.Estado.ERROR_SISTEMA,
                "Error al procesar la devolución. Los datos no fueron guardados. Intente nuevamente.",
                null);
        }
    }

    /**
     * Lista todas las devoluciones registradas para consulta del admin.
     */
    public static List<Devolucion> listarTodas(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ArrayList<>();
        }
        return DevolucionDAO.listarTodas();
    }
}

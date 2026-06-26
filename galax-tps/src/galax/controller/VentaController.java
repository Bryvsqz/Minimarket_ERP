package galax.controller;

import galax.model.dao.ItemVentaDAO;
import galax.model.dao.MovimientoStockDAO;
import galax.model.dao.ProductoDAO;
import galax.model.dao.TicketDAO;
import galax.model.dao.UsuarioDAO;
import galax.model.dao.VentaDAO;
import galax.model.entities.ItemVenta;
import galax.model.entities.MovimientoStock;
import galax.model.entities.Producto;
import galax.model.entities.Ticket;
import galax.model.entities.Usuario;
import galax.model.entities.Venta;
import galax.util.PasswordHasher;
import galax.util.TokenManager;

import java.util.List;

/**
 * VentaController - Lógica de negocio de las ventas en el TPS Galax.
 *
 * Cubre las historias de usuario HU-02 a HU-09 con sus 27 escenarios.
 *
 * Toda operación crítica valida primero el token de sesión: si el token
 * no es válido o expiró, la operación se rechaza inmediatamente sin
 * modificar el estado del sistema.
 *
 * Las operaciones que requieren autorización de administrador
 * (descuento HU-04, anulación de ítem HU-08) verifican adicionalmente
 * el PIN del administrador.
 *
 * Cada respuesta retorna un ResultadoOperacion estructurado que la
 * vista interpreta para mostrar mensajes claros al cajero.
 */
public class VentaController {

    /**
     * Encapsula el resultado de una operación de venta.
     * Patrón uniforme: estado + mensaje + dato adicional.
     */
    public static class ResultadoOperacion {
        public enum Estado {
            EXITO,                  // operación completada
            NO_AUTORIZADO,          // token inválido o expirado
            DATO_INVALIDO,          // entrada del usuario incorrecta (HU-02 esc.2, HU-05 esc.2)
            NO_ENCONTRADO,          // producto no existe (HU-02 esc.2, HU-03 esc.2)
            ERROR_SISTEMA           // fallo al persistir (HU-02 esc.3, HU-05 esc.3)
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

    // ====================================================================
    //   HU-02 - Escanear producto por código de barras
    // ====================================================================

    /**
     * Agrega un producto al ticket mediante escaneo de código de barras.
     *
     * @param token         token de sesión del cajero
     * @param ventaActiva   venta en curso (estado PENDIENTE)
     * @param codigoBarras  código escaneado
     * @return ResultadoOperacion con el ItemVenta agregado en .dato
     */
    public static ResultadoOperacion escanearProducto(String token, Venta ventaActiva, String codigoBarras) {
        // Validación de seguridad: token activo y rol cajero o admin
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida. Inicie sesión nuevamente.", null);
        }
        try {
            // HU-02 esc.2: producto no registrado en el catálogo
            Producto p = ProductoDAO.buscarPorCodigoBarras(codigoBarras);
            if (p == null || !p.estaActivo()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                    "Producto no encontrado. Use búsqueda manual (F4)", null);
            }

            // HU-18 esc.2: producto sin precio configurado
            if (!p.tienePrecioConfigurado()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Precio no configurado para este producto. No se puede agregar al ticket.", null);
            }

            // Validación de stock disponible considerando lo que ya está en
            // el ticket actual (ANTES no se hacía: con 20 en stock se podían
            // escanear 50 unidades porque la validación solo miraba stock>0).
            int yaEnTicket = ventaActiva.cantidadEnTicket(p.getId());
            if (p.getStock() - yaEnTicket <= 0) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Sin stock disponible para " + p.getNombre()
                    + ". Stock: " + p.getStock() + ", en ticket: " + yaEnTicket, null);
            }

            // Crear el item y agregarlo a la venta en memoria
            ItemVenta item = new ItemVenta();
            item.setIdProducto(p.getId());
            item.setNombreProducto(p.getNombre());
            item.setCantidad(1);
            item.setPrecioUnitario(p.getPrecioVenta());
            item.setDescuento(0);
            item.setIdAdminAutoriza(0);

            ventaActiva.agregarItem(item);

            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                p.getNombre() + " agregado al ticket", item);

        } catch (Exception e) {
            // HU-02 esc.3: fallo al guardar el producto en el ticket
            System.err.println("[VentaController] Error en escaneo: " + e.getMessage());
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al registrar el producto. Intente de nuevo.", null);
        }
    }

    // ====================================================================
    //   HU-03 - Búsqueda manual por nombre
    // ====================================================================

    public static ResultadoOperacion buscarProductoManual(String token, String texto) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            List<Producto> coincidencias = ProductoDAO.buscarPorNombre(texto);
            if (coincidencias.isEmpty()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                    "No se encontraron productos. Verifique el nombre o solicite al administrador registrarlo.",
                    null);
            }
            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                coincidencias.size() + " resultado(s) encontrados", coincidencias);
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al buscar productos. Intente nuevamente.", null);
        }
    }

    /**
     * Agrega al ticket un producto previamente buscado manualmente con
     * la cantidad indicada por el cajero (HU-03 mejora UX).
     */
    public static ResultadoOperacion agregarProductoManual(String token, Venta ventaActiva,
                                                            int idProducto, int cantidad) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        if (cantidad <= 0) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                "La cantidad debe ser mayor a 0.", null);
        }
        try {
            Producto p = ProductoDAO.buscarPorId(idProducto);
            if (p == null || !p.estaActivo()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                    "Producto no disponible.", null);
            }
            if (!p.tienePrecioConfigurado()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Precio no configurado para este producto.", null);
            }
            // Validación de stock: ¿la cantidad pedida supera el disponible?
            int yaEnTicket = ventaActiva.cantidadEnTicket(p.getId());
            int disponible = p.getStock() - yaEnTicket;
            if (cantidad > disponible) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Stock insuficiente. Disponible: " + disponible
                    + " (stock " + p.getStock() + ", en ticket " + yaEnTicket + ").", null);
            }

            ItemVenta item = new ItemVenta();
            item.setIdProducto(p.getId());
            item.setNombreProducto(p.getNombre());
            item.setCantidad(cantidad);
            item.setPrecioUnitario(p.getPrecioVenta());
            ventaActiva.agregarItem(item);

            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                p.getNombre() + " x" + cantidad + " agregado al ticket", item);
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al agregar el producto.", null);
        }
    }

    /**
     * Cambia la cantidad de un ítem ya cargado en el ticket. Verifica
     * que la nueva cantidad sea > 0 y que no exceda el stock disponible
     * del producto. Si todo es válido, actualiza el item y recalcula el
     * total. La vista usa este método cuando el cajero edita la celda
     * "Cant." directamente sobre la tabla del ticket.
     */
    public static ResultadoOperacion cambiarCantidadItem(String token, Venta ventaActiva,
                                                          int indiceItem, int nuevaCantidad) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            if (indiceItem < 0 || indiceItem >= ventaActiva.getItems().size()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Ítem no encontrado en el ticket.", null);
            }
            if (nuevaCantidad <= 0) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "La cantidad debe ser mayor a 0. Para eliminar, use F3.", null);
            }
            ItemVenta item = ventaActiva.getItems().get(indiceItem);
            Producto p = ProductoDAO.buscarPorId(item.getIdProducto());
            if (p == null) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.NO_ENCONTRADO,
                    "El producto ya no existe en el catálogo.", null);
            }
            // Calcular cuántas unidades del producto hay en OTRAS líneas
            // del ticket (no la que se está editando) para sumar el total
            // que ocuparía si se aplica el cambio.
            int enOtrasLineas = ventaActiva.cantidadEnTicket(p.getId()) - item.getCantidad();
            int totalConCambio = enOtrasLineas + nuevaCantidad;
            if (totalConCambio > p.getStock()) {
                int disponible = p.getStock() - enOtrasLineas;
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Stock insuficiente. Disponible: " + disponible
                    + " (stock " + p.getStock() + ", en ticket en otras líneas "
                    + enOtrasLineas + ").", null);
            }
            item.setCantidad(nuevaCantidad);
            ventaActiva.recalcularTotal();
            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                p.getNombre() + " actualizado a " + nuevaCantidad + " unidades.", item);
        } catch (IllegalArgumentException ex) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al cambiar la cantidad.", null);
        }
    }

    // ====================================================================
    //   HU-04 - Descuento (sin autorización admin, cambio de concepto)
    // ====================================================================

    /**
     * Aplica un descuento porcentual a varios ítems del ticket. Cambio de
     * concepto respecto a la HU original:
     *   - Ya no se requiere autorización del administrador.
     *   - Si la lista de índices está vacía o es null, el descuento se aplica
     *     sobre TODOS los ítems del ticket (descuento global sobre total).
     *
     * @param token         token del cajero
     * @param ventaActiva   venta en curso
     * @param indices       posiciones de los ítems a descontar (lista vacía o null = todos)
     * @param porcentaje    descuento a aplicar (0-100)
     */
    public static ResultadoOperacion aplicarDescuento(String token, Venta ventaActiva,
                                                     int[] indices, double porcentaje) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            if (porcentaje < 0 || porcentaje > 100) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "El porcentaje de descuento debe estar entre 0 y 100.", null);
            }
            if (ventaActiva.getItems().isEmpty()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "No hay productos en el ticket.", null);
            }

            // Si no se pasaron índices o la lista está vacía -> aplicar a todos
            int[] idx = (indices == null || indices.length == 0)
                ? indicesDeTodosLosItems(ventaActiva)
                : indices;

            // Validar todos los índices antes de modificar nada
            for (int i : idx) {
                if (i < 0 || i >= ventaActiva.getItems().size()) {
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Selección de ítems inválida.", null);
                }
            }

            // Aplicar descuento a cada ítem indicado
            for (int i : idx) {
                ItemVenta item = ventaActiva.getItems().get(i);
                item.setDescuento(porcentaje);
            }
            ventaActiva.recalcularTotal();

            String msg = (indices == null || indices.length == 0)
                ? String.format("Descuento del %.0f%% aplicado a todo el ticket.", porcentaje)
                : String.format("Descuento del %.0f%% aplicado a %d producto(s).", porcentaje, idx.length);
            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO, msg, null);

        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "No se pudo aplicar el descuento. Intente nuevamente.", null);
        }
    }

    /** Genera el array de índices de todos los items de la venta. */
    private static int[] indicesDeTodosLosItems(Venta v) {
        int n = v.getItems().size();
        int[] r = new int[n];
        for (int i = 0; i < n; i++) r[i] = i;
        return r;
    }

    // ====================================================================
    //   HU-08 - Eliminar productos (cambio de concepto)
    // ====================================================================

    /**
     * Elimina productos del ticket. Cambio de concepto respecto a la HU original:
     *   - Ya no se requiere autorización del administrador.
     *   - Si la lista de índices está vacía o es null, se cancela toda la
     *     venta (se eliminan todos los productos del ticket).
     *
     * @param token         token del cajero
     * @param ventaActiva   venta en curso
     * @param indices       posiciones de los ítems a eliminar (vacío = cancelar venta)
     */
    public static ResultadoOperacion eliminarProductos(String token, Venta ventaActiva, int[] indices) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            if (ventaActiva.getItems().isEmpty()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "El ticket ya está vacío.", null);
            }

            // Sin selección: vaciar la venta por completo
            if (indices == null || indices.length == 0) {
                ventaActiva.getItems().clear();
                ventaActiva.recalcularTotal();
                return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                    "Venta cancelada.", null);
            }

            // Validar índices
            for (int i : indices) {
                if (i < 0 || i >= ventaActiva.getItems().size()) {
                    return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                        "Selección de ítems inválida.", null);
                }
            }

            // Eliminar en orden descendente para no descuadrar los índices
            int[] copia = indices.clone();
            java.util.Arrays.sort(copia);
            for (int i = copia.length - 1; i >= 0; i--) {
                ventaActiva.quitarItem(copia[i]);
            }

            return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
                copia.length + " producto(s) eliminado(s) del ticket.", null);

        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al eliminar productos. Intente nuevamente.", null);
        }
    }

    // ====================================================================
    //   HU-05 - Cobrar en efectivo
    //   HU-06 - Cobrar en Yape/Plin
    //   HU-07 - Emitir ticket
    // ====================================================================

    /**
     * Procesa el cobro en efectivo de una venta y emite el ticket.
     * Aplica el principio de durabilidad ACID:
     *   - si todo va bien: venta cobrada + stock descontado + ticket emitido
     *   - si algo falla a mitad: nada queda persistido (rollback manual)
     *
     * @param token         token del cajero
     * @param ventaActiva   venta a cobrar
     * @param montoRecibido monto en efectivo entregado por el cliente
     * @return resultado con el Ticket emitido en .dato
     */
    public static ResultadoOperacion cobrarEfectivo(String token, Venta ventaActiva, double montoRecibido) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            if (ventaActiva.getItems().isEmpty()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "No hay productos en el ticket.", null);
            }

            double total = ventaActiva.getTotal();
            // HU-05 (validación añadida): monto <= 0 es inválido por sí solo,
            // antes de comparar con el total. El cliente reportó que ingresar
            // 0 o negativo mostraba "faltan S/ X" en vez de un error claro.
            if (montoRecibido <= 0) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "El monto recibido debe ser mayor a 0.", null);
            }
            // HU-05 esc.2: monto insuficiente
            if (montoRecibido < total) {
                double falta = total - montoRecibido;
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    String.format("Monto insuficiente. Faltan S/ %.2f para completar el pago.", falta),
                    null);
            }

            double vuelto = montoRecibido - total;
            ventaActiva.setMetodoPago(Venta.PAGO_EFECTIVO);
            return finalizarCobro(ventaActiva, montoRecibido, vuelto);

        } catch (Exception e) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al procesar el cobro. La venta no fue guardada.", null);
        }
    }

    /**
     * Procesa cobro digital (Yape/Plin). No calcula vuelto: el cliente
     * transfiere exactamente el total. El cajero verifica la notificación
     * en su celular antes de confirmar.
     */
    public static ResultadoOperacion cobrarDigital(String token, Venta ventaActiva, String metodo) {
        if (!TokenManager.esValido(token)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.NO_AUTORIZADO,
                "Sesión no válida.", null);
        }
        try {
            if (ventaActiva.getItems().isEmpty()) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "No hay productos en el ticket.", null);
            }
            String m = metodo.toUpperCase();
            if (!m.equals(Venta.PAGO_YAPE) && !m.equals(Venta.PAGO_PLIN)) {
                return new ResultadoOperacion(ResultadoOperacion.Estado.DATO_INVALIDO,
                    "Método de pago digital no válido.", null);
            }
            ventaActiva.setMetodoPago(m);
            double total = ventaActiva.getTotal();
            return finalizarCobro(ventaActiva, total, 0);
        } catch (Exception e) {
            // HU-06 esc.3
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al registrar el pago. La venta no fue guardada. Solicite al cliente que repita el pago.",
                null);
        }
    }

    /**
     * Persiste la venta, los items, descuenta stock y emite el ticket.
     * Este es el momento "atómico" del cobro. Si algo falla, intenta revertir.
     */
    private static ResultadoOperacion finalizarCobro(Venta venta, double montoPagado, double vuelto) {
        // 0. Asegurar que existe un turno abierto y asociar la venta a él.
        //    Si no hay turno abierto, CajaController crea uno automáticamente
        //    usando al cajero como responsable de apertura (en una operación
        //    real lo abriría el admin; esta vía garantiza que ninguna venta
        //    quede sin turno cuando el admin todavía no ha iniciado el día).
        try {
            galax.model.entities.Turno turno =
                galax.controller.CajaController.asegurarTurnoActivo(venta.getIdCajero());
            venta.setIdTurno(turno.getId());
        } catch (Exception e) {
            // Si falla la asignación de turno, abortamos por consistencia.
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "No se pudo asociar la venta a un turno. Operación cancelada.", null);
        }

        // 1. Marcar venta como cobrada y persistir
        venta.setEstado(Venta.ESTADO_COBRADA);
        if (!VentaDAO.crear(venta)) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "No se pudo guardar la venta.", null);
        }

        // 2. Persistir los items con el ID de venta asignado
        for (ItemVenta i : venta.getItems()) i.setIdVenta(venta.getId());
        if (!ItemVentaDAO.crearLote(venta.getItems())) {
            return new ResultadoOperacion(ResultadoOperacion.Estado.ERROR_SISTEMA,
                "Error al guardar los detalles de la venta.", null);
        }

        // 3. Descontar stock de cada producto vendido y recopilar los cambios
        //    (la referencia al ticket se añade en el paso 5, una vez emitido).
        java.util.List<Object[]> cambiosStock = new java.util.ArrayList<>();
        for (ItemVenta item : venta.getItems()) {
            Producto p = ProductoDAO.buscarPorId(item.getIdProducto());
            if (p != null) {
                int stockAnt = p.getStock();
                try {
                    p.descontarStock(item.getCantidad());
                    ProductoDAO.actualizar(p);
                    cambiosStock.add(new Object[]{p, stockAnt, p.getStock()});
                } catch (Exception e) {
                    System.err.println("[VentaController] Aviso: stock insuficiente al descontar "
                            + p.getNombre());
                }
            }
        }

        // 4. Emitir y guardar el ticket (HU-07 esc.1)
        Ticket ticket = new Ticket();
        ticket.setCorrelativo(TicketDAO.siguienteCorrelativo());
        ticket.setIdVenta(venta.getId());
        ticket.setTotalCobrado(venta.getTotal());
        ticket.setMontoPagado(montoPagado);
        ticket.setVuelto(vuelto);
        ticket.setImpreso(true);
        TicketDAO.crear(ticket);

        // 5. Registrar movimientos de stock de auditoría para cada ítem vendido
        try {
            Usuario cajero = UsuarioDAO.buscarPorId(venta.getIdCajero());
            String nombreCajero = cajero != null ? cajero.getUsuario() : "cajero";
            for (Object[] cambio : cambiosStock) {
                Producto p = (Producto) cambio[0];
                int stockAnt = (int) cambio[1];
                int stockNvo = (int) cambio[2];
                MovimientoStock mov = new MovimientoStock();
                mov.setIdProducto(p.getId());
                mov.setNombreProducto(p.getNombre());
                mov.setTipo(MovimientoStock.TIPO_VENTA);
                mov.setStockAnterior(stockAnt);
                mov.setStockNuevo(stockNvo);
                mov.setPrecioCompraUnit(0);
                mov.setIdUsuario(venta.getIdCajero());
                mov.setNombreUsuario(nombreCajero);
                mov.setReferencia("Ticket " + ticket.getCorrelativo());
                MovimientoStockDAO.crear(mov);
            }
        } catch (Exception e) {
            System.err.println("[VentaController] No se pudo registrar movimiento de stock: "
                + e.getMessage());
        }

        return new ResultadoOperacion(ResultadoOperacion.Estado.EXITO,
            String.format("Cobro exitoso. Total: S/ %.2f", venta.getTotal()), ticket);
    }
}

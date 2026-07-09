package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * ComprasController — lógica de negocio del módulo Compras / Aprovisionamiento (M3).
 * Cubre: maestro de proveedores, órdenes de compra con aprobación del Gerente sobre
 * umbral, recepción transaccional (stock + lote + detalle OC + CxP) y pagos de CxP.
 */
public class ComprasController {

    // ── Resultado genérico ────────────────────────────────────────────────────

    public static class ResultadoCompras {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, NO_ENCONTRADO, ERROR_SISTEMA }
        private final Estado estado;
        private final String mensaje;
        private final Object datos;

        ResultadoCompras(Estado estado, String mensaje, Object datos) {
            this.estado  = estado;
            this.mensaje = mensaje;
            this.datos   = datos;
        }

        public Estado getEstado()   { return estado; }
        public String getMensaje()  { return mensaje; }
        public Object getDatos()    { return datos; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }

        static ResultadoCompras ok(String msg)           { return new ResultadoCompras(Estado.EXITO, msg, null); }
        static ResultadoCompras ok(String msg, Object d) { return new ResultadoCompras(Estado.EXITO, msg, d); }
        static ResultadoCompras error(Estado e, String msg) { return new ResultadoCompras(e, msg, null); }
    }

    // ── DAOs ─────────────────────────────────────────────────────────────────

    private static final ProveedorDAO         provDAO   = new ProveedorDAO();
    private static final ProductoProveedorDAO ppDAO     = new ProductoProveedorDAO();
    private static final OrdenCompraDAO       ocDAO     = new OrdenCompraDAO();
    private static final DetalleOrdenCompraDAO docDAO   = new DetalleOrdenCompraDAO();
    private static final RecepcionDAO         recDAO    = new RecepcionDAO();
    private static final DetalleRecepcionDAO  drecDAO   = new DetalleRecepcionDAO();
    private static final CuentaPorPagarDAO    cxpDAO    = new CuentaPorPagarDAO();
    private static final PagoDAO              pagoDAO   = new PagoDAO();
    private static final ProductoDAO          prodDAO   = new ProductoDAO();
    private static final ParametroDAO         paramDAO  = new ParametroDAO();

    // ── Parámetro: umbral de aprobación de OC ────────────────────────────────

    private static final String CLAVE_UMBRAL = "umbral_aprobacion_oc";
    private static final BigDecimal UMBRAL_DEFAULT = new BigDecimal("1000.00");

    private static BigDecimal obtenerUmbral() {
        try {
            return BaseDAO.enTransaccion(conn -> paramDAO.buscarDecimal(conn, CLAVE_UMBRAL));
        } catch (Exception e) {
            return UMBRAL_DEFAULT;
        }
    }

    // ── PROVEEDORES ───────────────────────────────────────────────────────────

    public static List<Proveedor> listarProveedores(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> provDAO.listarTodos(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static List<Proveedor> buscarProveedores(String token, String texto) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> provDAO.buscarPorNombre(conn, texto));
        } catch (Exception e) { return List.of(); }
    }

    /** Solo ADMINISTRADOR puede crear o editar proveedores. */
    public static ResultadoCompras crearProveedor(String token,
            String ruc, String razonSocial, String contacto, String telefono,
            String condicionPago) {

        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el administrador puede crear proveedores.");
        if (ruc == null || !ruc.trim().matches("^[0-9]{11}$"))
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El RUC debe tener exactamente 11 dígitos numéricos.");
        ResultadoCompras invalido = validarDatosProveedor(razonSocial, contacto, telefono);
        if (invalido != null) return invalido;
        try {
            return BaseDAO.enTransaccion(conn -> {
                Proveedor existente = provDAO.buscarPorRuc(conn, ruc.trim());
                if (existente != null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Ya existe un proveedor con ese RUC.");
                Proveedor p = new Proveedor();
                p.setRuc(ruc.trim());
                p.setRazonSocial(razonSocial.trim());
                p.setContacto(contacto.trim());
                p.setTelefono(telefono.trim());
                if (condicionPago != null) p.setCondicionPago(condicionPago);
                provDAO.crear(conn, p);
                return ResultadoCompras.ok("Proveedor creado (ID " + p.getId() + ").", p);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al crear proveedor: " + e.getMessage());
        }
    }

    public static ResultadoCompras actualizarProveedor(String token,
            int idProveedor, String razonSocial, String contacto, String telefono,
            String condicionPago, String estado) {

        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el administrador puede editar proveedores.");
        ResultadoCompras invalido = validarDatosProveedor(razonSocial, contacto, telefono);
        if (invalido != null) return invalido;
        try {
            return BaseDAO.enTransaccion(conn -> {
                Proveedor p = provDAO.buscarPorId(conn, idProveedor);
                if (p == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Proveedor no encontrado.");
                p.setRazonSocial(razonSocial.trim());
                p.setContacto(contacto.trim());
                p.setTelefono(telefono.trim());
                if (condicionPago != null) p.setCondicionPago(condicionPago);
                if (estado != null) p.setEstado(estado);
                provDAO.actualizar(conn, p);
                return ResultadoCompras.ok("Proveedor actualizado.", p);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al actualizar proveedor: " + e.getMessage());
        }
    }

    /** Reglas de datos del proveedor: todos los campos obligatorios, teléfono de 9 dígitos. */
    private static ResultadoCompras validarDatosProveedor(String razonSocial, String contacto, String telefono) {
        if (razonSocial == null || razonSocial.isBlank())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "La razón social es obligatoria.");
        if (contacto == null || contacto.isBlank())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "La persona de contacto es obligatoria.");
        if (telefono == null || !telefono.trim().matches("^[0-9]{9}$"))
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El teléfono debe tener exactamente 9 dígitos.");
        return null;
    }

    /** Cambia solo el estado (inactivar / reactivar desde el maestro; borrado lógico). */
    public static ResultadoCompras cambiarEstadoProveedor(String token, int idProveedor, String estado) {
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el administrador puede inactivar o reactivar proveedores.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Proveedor p = provDAO.buscarPorId(conn, idProveedor);
                if (p == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Proveedor no encontrado.");
                p.setEstado(estado);
                provDAO.actualizar(conn, p);
                return ResultadoCompras.ok("Proveedor "
                    + (Proveedor.ESTADO_ACTIVO.equals(estado) ? "reactivado." : "inactivado."), p);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al cambiar el estado: " + e.getMessage());
        }
    }

    /** true si ya existe un proveedor con ese RUC (validación en vivo del editor). */
    public static boolean existeProveedorConRuc(String token, String ruc) {
        if (!GestorSesion.esValido(token)) return false;
        try {
            return BaseDAO.enTransaccion(conn -> provDAO.buscarPorRuc(conn, ruc) != null);
        } catch (Exception e) { return false; }
    }

    /** Conteo de productos vinculados por proveedor (columna "Prod." del maestro). */
    public static Map<Integer, Integer> contarProductosPorProveedor(String token) {
        if (!GestorSesion.esValido(token)) return Map.of();
        try {
            return BaseDAO.enTransaccion(conn -> ppDAO.contarPorProveedor(conn));
        } catch (Exception e) { return Map.of(); }
    }

    /** Productos que suministra un proveedor (tabla del editor). */
    public static List<ProductoProveedor> listarProductosDeProveedor(String token, int idProveedor) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> ppDAO.listarPorProveedor(conn, idProveedor));
        } catch (Exception e) { return List.of(); }
    }

    /** Proveedor preferido de un producto (el de menor precio de costo de referencia), o null
     *  si el producto no tiene proveedor asignado. Usado por "Generar OC" desde Reposición (INV-04). */
    public static Integer proveedorPreferido(String token, int idProducto) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> {
                Integer mejor = null;
                BigDecimal min = null;
                for (ProductoProveedor pp : ppDAO.listarPorProducto(conn, idProducto)) {
                    if (min == null || pp.getPrecioCostoRef().compareTo(min) < 0) {
                        min = pp.getPrecioCostoRef();
                        mejor = pp.getIdProveedor();
                    }
                }
                return mejor;
            });
        } catch (Exception e) { return null; }
    }

    /** Vincula (o actualiza el costo de referencia de) un producto al proveedor. */
    public static ResultadoCompras vincularProductoProveedor(String token,
            int idProducto, int idProveedor, BigDecimal costoRef) {
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el administrador puede editar proveedores.");
        if (costoRef == null || costoRef.signum() < 0)
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El costo de referencia no puede ser negativo.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                ProductoProveedor pp = new ProductoProveedor();
                pp.setIdProducto(idProducto);
                pp.setIdProveedor(idProveedor);
                pp.setPrecioCostoRef(costoRef);
                ppDAO.vincular(conn, pp);
                return ResultadoCompras.ok("Producto vinculado al proveedor.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al vincular el producto: " + e.getMessage());
        }
    }

    /** Quita un producto de la lista que suministra el proveedor. */
    public static ResultadoCompras desvincularProductoProveedor(String token,
            int idProducto, int idProveedor) {
        if (!GestorSesion.tieneCapacidadAdmin(token))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el administrador puede editar proveedores.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                ppDAO.desvincular(conn, idProducto, idProveedor);
                return ResultadoCompras.ok("Producto quitado del proveedor.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al quitar el producto: " + e.getMessage());
        }
    }

    /** Nº de órdenes del proveedor (activa el aviso "no puede eliminarse, solo inactivarse"). */
    public static int contarOrdenesDeProveedor(String token, int idProveedor) {
        if (!GestorSesion.esValido(token)) return 0;
        try {
            return BaseDAO.enTransaccion(conn -> ocDAO.contarPorProveedor(conn, idProveedor));
        } catch (Exception e) { return 0; }
    }

    // ── ÓRDENES DE COMPRA ─────────────────────────────────────────────────────

    public static List<OrdenCompra> listarOrdenes(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> ocDAO.listarTodas(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static List<OrdenCompra> listarOrdenesPendientesAprobacion(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> ocDAO.listarPorEstado(conn, OrdenCompra.PENDIENTE_APROBACION));
        } catch (Exception e) { return List.of(); }
    }

    public static List<DetalleOrdenCompra> listarDetallesOrden(String token, int idOrden) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> docDAO.listarPorOrden(conn, idOrden));
        } catch (Exception e) { return List.of(); }
    }

    /** Línea de una orden de compra: producto, cantidad y costo unitario PACTADO
     *  con el proveedor (el precio lo pone el proveedor, no el costo promedio propio). */
    public static class LineaOC {
        public final int idProducto;
        public final int cantidad;
        public final BigDecimal costoUnitario;
        public LineaOC(int idProducto, int cantidad, BigDecimal costoUnitario) {
            this.idProducto    = idProducto;
            this.cantidad      = cantidad;
            this.costoUnitario = costoUnitario;
        }
    }

    /**
     * Crea (idOrden == null) o actualiza (BORRADOR existente) el borrador de una OC
     * con sus líneas al costo pactado con el proveedor (la vista lo prellena con el
     * costo promedio como sugerencia). NO aplica el umbral: la orden queda en
     * BORRADOR hasta enviarla con {@link #enviarOrden} (flujo del mockup:
     * "Guardar borrador" · "Enviar").
     */
    public static ResultadoCompras guardarBorrador(String token, Integer idOrden,
            int idProveedor, List<LineaOC> lineas) {

        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden crear órdenes.");
        if (lineas == null || lineas.isEmpty())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "La orden debe tener al menos una línea.");
        // Ninguna línea inválida se descarta en silencio: se rechaza la operación.
        for (int i = 0; i < lineas.size(); i++) {
            LineaOC l = lineas.get(i);
            if (l.cantidad <= 0)
                return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                    "Línea " + (i + 1) + ": la cantidad debe ser al menos 1.");
            if (l.costoUnitario == null || l.costoUnitario.signum() <= 0)
                return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                    "Línea " + (i + 1) + ": el costo unitario debe ser mayor a 0.");
        }
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                Proveedor prov = provDAO.buscarPorId(conn, idProveedor);
                if (prov == null || prov.getEstado().equals(Proveedor.ESTADO_INACTIVO))
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Proveedor no encontrado o inactivo.");

                OrdenCompra oc;
                if (idOrden == null) {
                    oc = new OrdenCompra();
                    oc.setIdProveedor(idProveedor);
                    oc.setIdUsuarioCrea(usuario.getId());
                    oc.setEstado(OrdenCompra.BORRADOR);
                    ocDAO.crear(conn, oc);
                } else {
                    oc = ocDAO.buscarPorId(conn, idOrden);
                    if (oc == null)
                        return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                            "Orden no encontrada.");
                    if (!oc.getEstado().equals(OrdenCompra.BORRADOR))
                        return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                            "Solo se pueden editar órdenes en estado BORRADOR.");
                    docDAO.eliminarPorOrden(conn, oc.getId());
                }

                BigDecimal total = insertarLineas(conn, oc.getId(), lineas);
                oc.setTotal(total);
                ocDAO.actualizarTotal(conn, oc.getId(), total);
                return ResultadoCompras.ok("OC-" + oc.getId() + " guardada como borrador (total S/ "
                    + total.setScale(2) + ").", oc);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al guardar el borrador: " + e.getMessage());
        }
    }

    /**
     * Envía un BORRADOR aplicando la regla del umbral (RF-COM-02):
     *   total >  umbral → PENDIENTE_APROBACION (la resuelve el Gerente)
     *   total <= umbral → APROBADA automáticamente. El CHECK del esquema exige
     *   quién y cuándo en toda OC APROBADA: la auto-aprobación registra al creador.
     */
    public static ResultadoCompras enviarOrden(String token, int idOrden) {
        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden enviar órdenes.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            BigDecimal umbral = obtenerUmbral();
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                if (!oc.getEstado().equals(OrdenCompra.BORRADOR))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Solo se pueden enviar órdenes en estado BORRADOR.");
                if (oc.getTotal() == null || oc.getTotal().signum() <= 0)
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "La orden no tiene líneas válidas.");

                String estadoFinal = oc.getTotal().compareTo(umbral) > 0
                    ? OrdenCompra.PENDIENTE_APROBACION
                    : OrdenCompra.APROBADA;
                if (estadoFinal.equals(OrdenCompra.APROBADA))
                    ocDAO.registrarResolucion(conn, oc.getId(), estadoFinal, usuario.getId(),
                        "Aprobación automática (total dentro del umbral)");
                else
                    ocDAO.actualizarEstado(conn, oc.getId(), estadoFinal);
                oc.setEstado(estadoFinal);

                String msg = estadoFinal.equals(OrdenCompra.PENDIENTE_APROBACION)
                    ? "OC-" + oc.getId() + " enviada (total S/ " + oc.getTotal().setScale(2)
                        + " supera el umbral — pendiente de aprobación del Gerente)."
                    : "OC-" + oc.getId() + " aprobada automáticamente (total S/ "
                        + oc.getTotal().setScale(2) + ", dentro del umbral).";
                return ResultadoCompras.ok(msg, oc);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al enviar la orden: " + e.getMessage());
        }
    }

    /** Inserta las líneas de la orden con el costo pactado; devuelve el total.
     *  El costo digitado viaja al detalle, al total, al umbral y a la recepción. */
    private static BigDecimal insertarLineas(Connection conn, int idOrden, List<LineaOC> lineas)
            throws SQLException {
        BigDecimal total = BigDecimal.ZERO;
        for (LineaOC linea : lineas) {
            Producto prod = prodDAO.buscarPorId(conn, linea.idProducto);
            if (prod == null) continue;   // producto inexistente: la vista no lo permite
            DetalleOrdenCompra det = new DetalleOrdenCompra();
            det.setIdOrden(idOrden);
            det.setIdProducto(linea.idProducto);
            det.setCantidad(linea.cantidad);
            det.setCostoUnitario(linea.costoUnitario);
            docDAO.crear(conn, det);
            total = total.add(linea.costoUnitario.multiply(BigDecimal.valueOf(linea.cantidad)));
        }
        return total;
    }

    /** GERENTE aprueba o rechaza una OC pendiente. */
    public static ResultadoCompras resolverOrden(String token, int idOrden,
            boolean aprobar, String observacion) {

        if (!GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo el Gerente puede aprobar o rechazar órdenes.");
        if (!aprobar && (observacion == null || observacion.isBlank()))
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El motivo de rechazo es obligatorio.");
        try {
            Usuario gerente = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                if (!oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Solo se pueden resolver órdenes en estado PENDIENTE_APROBACION.");
                String nuevoEstado = aprobar ? OrdenCompra.APROBADA : OrdenCompra.RECHAZADA;
                ocDAO.registrarResolucion(conn, idOrden, nuevoEstado, gerente.getId(), observacion);
                return ResultadoCompras.ok("Orden " + (aprobar ? "aprobada" : "rechazada") + " correctamente.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al resolver la orden: " + e.getMessage());
        }
    }

    /**
     * ANULA una orden que aún no movió mercadería (ciclo de vida RF-COM-02).
     * Permitido sobre BORRADOR / PENDIENTE_APROBACION / APROBADA / ENVIADA y solo
     * si no registra recepciones. El motivo (obligatorio) queda en 'observacion'.
     */
    public static ResultadoCompras anularOrden(String token, int idOrden, String motivo) {
        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden anular órdenes.");
        if (motivo == null || motivo.isBlank())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El motivo de anulación es obligatorio.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                boolean anulable = oc.getEstado().equals(OrdenCompra.BORRADOR)
                    || oc.getEstado().equals(OrdenCompra.PENDIENTE_APROBACION)
                    || oc.getEstado().equals(OrdenCompra.APROBADA)
                    || oc.getEstado().equals(OrdenCompra.ENVIADA);
                if (!anulable)
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Solo se anulan órdenes en BORRADOR, PENDIENTE, APROBADA o ENVIADA.");
                if (!recDAO.listarPorOrden(conn, idOrden).isEmpty())
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "La orden ya registra recepciones de mercadería: no puede anularse.");
                String obs = "Anulada por " + usuario.getUsuario() + ": " + motivo.trim();
                ocDAO.anular(conn, idOrden, obs.length() > 200 ? obs.substring(0, 200) : obs);
                return ResultadoCompras.ok("OC-" + idOrden + " anulada.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al anular la orden: " + e.getMessage());
        }
    }

    /** Elimina físicamente un BORRADOR (nunca llegó a ser documento hacia el proveedor). */
    public static ResultadoCompras eliminarBorrador(String token, int idOrden) {
        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden eliminar borradores.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                if (!oc.getEstado().equals(OrdenCompra.BORRADOR))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Solo se eliminan órdenes en estado BORRADOR (use Anular para el resto).");
                ocDAO.eliminar(conn, idOrden);   // el detalle cae por ON DELETE CASCADE
                return ResultadoCompras.ok("Borrador OC-" + idOrden + " eliminado.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al eliminar el borrador: " + e.getMessage());
        }
    }

    /**
     * Marca la OC como ENVIADA al proveedor. Se invoca al exportar el PDF de una
     * OC APROBADA: el PDF es el documento operativo que se entrega al proveedor.
     */
    public static ResultadoCompras marcarEnviada(String token, int idOrden) {
        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden enviar órdenes al proveedor.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                if (!oc.getEstado().equals(OrdenCompra.APROBADA))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "Solo una orden APROBADA puede marcarse como enviada.");
                ocDAO.actualizarEstado(conn, idOrden, OrdenCompra.ENVIADA);
                return ResultadoCompras.ok("OC-" + idOrden + " marcada como ENVIADA al proveedor.");
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al marcar la orden como enviada: " + e.getMessage());
        }
    }

    // ── RECEPCIÓN DE MERCADERÍA ───────────────────────────────────────────────

    /**
     * Registra la recepción de mercadería contra una OC aprobada/enviada.
     * Transaccional (RF-COM-03):
     *   1. Crea cabecera de recepción.
     *   2. Por cada línea: crea detalle_recepcion, incrementa stock, actualiza
     *      costo promedio, crea lote si perecible, registra movimiento_stock,
     *      actualiza cantidad_recibida en detalle_oc.
     *   3. Actualiza estado de la OC (RECIBIDA_PARCIAL / RECIBIDA_TOTAL).
     *   4. Crea la cuenta_por_pagar por el monto de LO RECIBIDO en esta recepción
     *      (también en parciales). Crédito → PENDIENTE; contado → auto-pagada
     *      (pago EFECTIVO inmediato: el egreso queda en el flujo de caja solo).
     *
     * @param lineasRecepcion cada int[] = {idDetallOC, idProducto, cantidadRecibida,
     *                                      esPerecible(1/0), (si perecible: numeroLote, fechaVencStr)}
     *        Se usa List&lt;LineaRecepcion&gt; para mayor claridad.
     */
    public static ResultadoCompras registrarRecepcion(String token, int idOrden,
            String observacion, List<LineaRecepcion> lineas,
            LocalDate fechaVencimientoCxP, java.time.LocalDateTime fechaRecepcion) {

        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden registrar recepciones.");
        if (lineas == null || lineas.isEmpty())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "Debe seleccionar al menos una línea a recibir.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                OrdenCompra oc = ocDAO.buscarPorId(conn, idOrden);
                if (oc == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Orden no encontrada.");
                if (!oc.getEstado().equals(OrdenCompra.APROBADA) &&
                    !oc.getEstado().equals(OrdenCompra.ENVIADA) &&
                    !oc.getEstado().equals(OrdenCompra.RECIBIDA_PARCIAL))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "La orden debe estar en estado APROBADA, ENVIADA o RECIBIDA_PARCIAL.");

                // 1. Cabecera recepción (fecha retroactiva opcional; null = now())
                Recepcion rec = new Recepcion();
                rec.setIdOrden(idOrden);
                rec.setIdUsuario(usuario.getId());
                rec.setFechaHora(fechaRecepcion);
                if (observacion != null && !observacion.isBlank())
                    rec.setObservacion(observacion.trim());
                recDAO.crear(conn, rec);

                int totalRecibido = 0;
                BigDecimal montoRecibido = BigDecimal.ZERO;
                for (LineaRecepcion lr : lineas) {
                    if (lr.cantidadRecibida <= 0) continue;
                    Producto prod = prodDAO.buscarPorId(conn, lr.idProducto);
                    if (prod == null) continue;

                    // 2a. Núcleo compartido de entrada de stock (lote si perecible +
                    //     stock + costo promedio + movimiento_stock): mismo efecto que
                    //     el ingreso directo de M2 (InventarioController).
                    Integer idLote = InventarioController.aplicarEntradaStock(conn, prod,
                        lr.cantidadRecibida, lr.costoUnitario, lr.numeroLote,
                        lr.fechaVencimiento, usuario, "OC-" + idOrden);

                    // 2b. Detalle recepción
                    DetalleRecepcion dr = new DetalleRecepcion();
                    dr.setIdRecepcion(rec.getId());
                    dr.setIdProducto(lr.idProducto);
                    dr.setIdLote(idLote);
                    dr.setCantidadRecibida(lr.cantidadRecibida);
                    dr.setCostoUnitario(lr.costoUnitario);
                    drecDAO.crear(conn, dr);

                    // 2c. Actualizar cantidad_recibida en detalle_oc
                    docDAO.incrementarCantidadRecibida(conn, lr.idDetalleOC, lr.cantidadRecibida);
                    totalRecibido += lr.cantidadRecibida;
                    montoRecibido = montoRecibido.add(
                        lr.costoUnitario.multiply(BigDecimal.valueOf(lr.cantidadRecibida)));
                }
                montoRecibido = montoRecibido.setScale(2, java.math.RoundingMode.HALF_UP);

                // 3. Estado de la OC: ¿todas las líneas completas?
                List<DetalleOrdenCompra> detalles = docDAO.listarPorOrden(conn, idOrden);
                boolean total = detalles.stream().allMatch(d -> d.getCantidadRecibida() >= d.getCantidad());
                String nuevoEstadoOC = total ? OrdenCompra.RECIBIDA_TOTAL : OrdenCompra.RECIBIDA_PARCIAL;
                ocDAO.actualizarEstado(conn, idOrden, nuevoEstadoOC);

                // 4. Obligación de pago por LO RECIBIDO en ESTA recepción (RF-COM-04):
                //    cada recepción (parcial o total) genera su propia CxP por el monto
                //    efectivamente recibido. Crédito → queda PENDIENTE hasta pagarla;
                //    contado → se auto-paga aquí mismo, de modo que el egreso entra al
                //    flujo de caja (tabla 'pago') sin ningún registro manual.
                Proveedor prov = provDAO.buscarPorId(conn, oc.getIdProveedor());
                String notaDinero = "";
                if (montoRecibido.signum() > 0 && prov != null) {
                    boolean contado = !prov.getCondicionPago().equals(Proveedor.COND_CREDITO);
                    LocalDate fechaRecep = fechaRecepcion != null
                        ? fechaRecepcion.toLocalDate() : LocalDate.now();
                    CuentaPorPagar cxp = new CuentaPorPagar();
                    cxp.setIdOrden(idOrden);
                    cxp.setIdRecepcion(rec.getId());
                    cxp.setMonto(montoRecibido);
                    cxp.setSaldo(montoRecibido);
                    cxp.setFechaEmision(fechaRecep);
                    cxp.setFechaVencimiento(contado ? fechaRecep
                        : (fechaVencimientoCxP != null ? fechaVencimientoCxP : LocalDate.now().plusDays(30)));
                    cxpDAO.crear(conn, cxp);

                    if (contado) {
                        Pago pago = new Pago();
                        pago.setIdCxp(cxp.getId());
                        pago.setMonto(montoRecibido);
                        pago.setMetodo(Pago.EFECTIVO);
                        pago.setFecha(fechaRecep);
                        pago.setIdUsuario(usuario.getId());
                        pagoDAO.crear(conn, pago);
                        cxpDAO.registrarPago(conn, cxp.getId(), montoRecibido);
                        notaDinero = " Egreso al contado registrado: S/ " + montoRecibido + ".";
                    } else {
                        notaDinero = " CxP generada por S/ " + montoRecibido + ".";
                    }
                }

                return ResultadoCompras.ok("Recepción registrada (" + totalRecibido + " u.) — OC queda en "
                    + nuevoEstadoOC + "." + notaDinero, rec);
            });
        } catch (Exception e) {
            // La validación de la entrada de stock llega envuelta: recuperar el mensaje limpio.
            if (e.getCause() instanceof InventarioController.EntradaInvalidaException)
                return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                    e.getCause().getMessage());
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al registrar la recepción: " + e.getMessage());
        }
    }

    /** DTO para una línea de recepción. */
    public static class LineaRecepcion {
        public final int idDetalleOC;
        public final int idProducto;
        public final int cantidadRecibida;
        public final BigDecimal costoUnitario;
        public final String numeroLote;         // null si no perecible
        public final LocalDate fechaVencimiento; // null si no perecible

        public LineaRecepcion(int idDetalleOC, int idProducto, int cantidadRecibida,
                BigDecimal costoUnitario, String numeroLote, LocalDate fechaVencimiento) {
            this.idDetalleOC      = idDetalleOC;
            this.idProducto       = idProducto;
            this.cantidadRecibida = cantidadRecibida;
            this.costoUnitario    = costoUnitario;
            this.numeroLote       = numeroLote;
            this.fechaVencimiento = fechaVencimiento;
        }
    }

    // ── CUENTAS POR PAGAR Y PAGOS ─────────────────────────────────────────────

    public static List<CuentaPorPagar> listarCxP(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> cxpDAO.listarTodas(conn));
        } catch (Exception e) { return List.of(); }
    }

    public static List<Pago> listarPagosDeCxP(String token, int idCxp) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> pagoDAO.listarPorCxP(conn, idCxp));
        } catch (Exception e) { return List.of(); }
    }

    /**
     * Registra un pago (total o parcial) de una CxP. Transaccional:
     *   1. Crea el registro en 'pago'.
     *   2. Descuenta el saldo y recalcula el estado de 'cuenta_por_pagar'.
     */
    public static ResultadoCompras registrarPago(String token, int idCxp,
            BigDecimal monto, String metodo, LocalDate fecha) {

        if (!GestorSesion.tieneCapacidadAdmin(token) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoCompras.error(ResultadoCompras.Estado.NO_AUTORIZADO,
                "Solo administrador o gerente pueden registrar pagos.");
        if (monto == null || monto.signum() <= 0)
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "El monto del pago debe ser mayor a 0.");
        if (metodo == null || metodo.isBlank())
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "Seleccione un método de pago.");
        if (fecha != null && fecha.isAfter(LocalDate.now()))
            return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                "La fecha del pago no puede ser futura.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                CuentaPorPagar cxp = cxpDAO.buscarPorId(conn, idCxp);
                if (cxp == null)
                    return ResultadoCompras.error(ResultadoCompras.Estado.NO_ENCONTRADO,
                        "Cuenta por pagar no encontrada.");
                if (cxp.getEstado().equals(CuentaPorPagar.PAGADA))
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "La cuenta ya está completamente pagada.");
                if (monto.compareTo(cxp.getSaldo()) > 0)
                    return ResultadoCompras.error(ResultadoCompras.Estado.DATO_INVALIDO,
                        "El monto supera el saldo pendiente (S/ " + cxp.getSaldo().setScale(2) + ").");

                Pago pago = new Pago();
                pago.setIdCxp(idCxp);
                pago.setMonto(monto);
                pago.setMetodo(metodo.toUpperCase().trim());
                pago.setFecha(fecha);
                pago.setIdUsuario(usuario.getId());
                pagoDAO.crear(conn, pago);
                cxpDAO.registrarPago(conn, idCxp, monto);

                BigDecimal nuevoSaldo = cxp.getSaldo().subtract(monto);
                String msg = "Pago de S/ " + monto.setScale(2) + " registrado. Saldo S/ "
                    + cxp.getSaldo().setScale(2) + " → S/ " + nuevoSaldo.setScale(2)
                    + (nuevoSaldo.signum() == 0 ? " (cuenta Pagada)." : " (cuenta Parcial).");
                return ResultadoCompras.ok(msg);
            });
        } catch (Exception e) {
            return ResultadoCompras.error(ResultadoCompras.Estado.ERROR_SISTEMA,
                "Error al registrar el pago: " + e.getMessage());
        }
    }

    // ── Consultas de apoyo ────────────────────────────────────────────────────

    public static Proveedor buscarProveedorPorId(String token, int id) {
        if (!GestorSesion.esValido(token)) return null;
        try { return BaseDAO.enTransaccion(conn -> provDAO.buscarPorId(conn, id)); }
        catch (Exception e) { return null; }
    }

    public static OrdenCompra buscarOrdenPorId(String token, int id) {
        if (!GestorSesion.esValido(token)) return null;
        try { return BaseDAO.enTransaccion(conn -> ocDAO.buscarPorId(conn, id)); }
        catch (Exception e) { return null; }
    }

    public static CuentaPorPagar buscarCxPPorId(String token, int id) {
        if (!GestorSesion.esValido(token)) return null;
        try { return BaseDAO.enTransaccion(conn -> cxpDAO.buscarPorId(conn, id)); }
        catch (Exception e) { return null; }
    }

    public static BigDecimal obtenerUmbralPublico(String token) {
        if (!GestorSesion.esValido(token)) return UMBRAL_DEFAULT;
        return obtenerUmbral();
    }
}

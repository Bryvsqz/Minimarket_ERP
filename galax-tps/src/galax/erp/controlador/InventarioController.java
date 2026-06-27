package galax.erp.controlador;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * InventarioController — lógica de negocio del módulo Inventario / Almacén (M2).
 * Cubre: catálogo de productos, ingreso de mercadería (con lote FEFO), control de
 * lotes, bajas de inventario y alertas de stock bajo.
 */
public class InventarioController {

    // ── Resultado genérico ────────────────────────────────────────────────────

    public static class ResultadoInventario {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, NO_ENCONTRADO, ERROR_SISTEMA }
        private final Estado estado;
        private final String mensaje;
        private final Object datos;

        ResultadoInventario(Estado estado, String mensaje, Object datos) {
            this.estado  = estado;
            this.mensaje = mensaje;
            this.datos   = datos;
        }

        public Estado getEstado()    { return estado; }
        public String getMensaje()   { return mensaje; }
        public Object getDatos()     { return datos; }
        public boolean fueExitoso()  { return estado == Estado.EXITO; }

        static ResultadoInventario ok(String msg)             { return new ResultadoInventario(Estado.EXITO, msg, null); }
        static ResultadoInventario ok(String msg, Object d)   { return new ResultadoInventario(Estado.EXITO, msg, d); }
        static ResultadoInventario error(Estado e, String msg){ return new ResultadoInventario(e, msg, null); }
    }

    // ── Instancias de DAO ─────────────────────────────────────────────────────

    private static final ProductoDAO       prodDAO  = new ProductoDAO();
    private static final CategoriaDAO      catDAO   = new CategoriaDAO();
    private static final LoteDAO           loteDAO  = new LoteDAO();
    private static final BajaInventarioDAO bajaDAO  = new BajaInventarioDAO();
    private static final MovimientoStockDAO movDAO  = new MovimientoStockDAO();

    // ── Categorías ────────────────────────────────────────────────────────────

    public static List<Categoria> listarCategorias(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> catDAO.listarActivas(conn));
        } catch (Exception e) {
            return List.of();
        }
    }

    // ── Catálogo de productos ─────────────────────────────────────────────────

    public static List<Producto> listarProductos(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> prodDAO.listarTodos(conn));
        } catch (Exception e) {
            return List.of();
        }
    }

    public static List<Producto> buscarProductos(String token, String texto) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> prodDAO.buscarPorNombre(conn, texto));
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Lista productos cuyo stock <= stock_minimo (alertas de reposición). */
    public static List<Producto> listarStockBajo(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Producto> todos = prodDAO.listarActivos(conn);
                return todos.stream()
                    .filter(p -> p.getStock() <= p.getStockMinimo())
                    .collect(java.util.stream.Collectors.toList());
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Solo ADMINISTRADOR puede crear/editar productos. */
    public static ResultadoInventario crearProducto(String token,
            String codigoBarras, String nombre, int idCategoria,
            BigDecimal precioVenta, BigDecimal costoPromedio,
            int stockMinimo, boolean esPerecible) {

        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return ResultadoInventario.error(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Solo el administrador puede crear productos.");
        if (codigoBarras == null || codigoBarras.isBlank())
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "El código de barras es obligatorio.");
        if (nombre == null || nombre.isBlank())
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "El nombre del producto es obligatorio.");
        if (idCategoria <= 0)
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "Seleccione una categoría.");
        if (precioVenta == null || precioVenta.signum() <= 0)
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "El precio de venta debe ser mayor a 0.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Producto existente = prodDAO.buscarPorCodigoBarras(conn, codigoBarras.trim());
                if (existente != null)
                    return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                        "Ya existe un producto con ese código de barras.");
                Producto p = new Producto();
                p.setCodigoBarras(codigoBarras.trim());
                p.setNombre(nombre.trim());
                p.setIdCategoria(idCategoria);
                p.setPrecioVenta(precioVenta);
                p.setCostoPromedio(costoPromedio != null ? costoPromedio : BigDecimal.ZERO);
                p.setStockMinimo(stockMinimo);
                p.setEsPerecible(esPerecible);
                prodDAO.crearConIdGenerado(conn, p);
                return ResultadoInventario.ok("Producto creado (ID " + p.getId() + ").", p);
            });
        } catch (Exception e) {
            return ResultadoInventario.error(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al crear el producto: " + e.getMessage());
        }
    }

    public static ResultadoInventario actualizarProducto(String token,
            int idProducto, String nombre, int idCategoria,
            BigDecimal precioVenta, BigDecimal costoPromedio,
            int stockMinimo, boolean esPerecible, String estado) {

        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return ResultadoInventario.error(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Solo el administrador puede editar productos.");
        try {
            return BaseDAO.enTransaccion(conn -> {
                Producto p = prodDAO.buscarPorId(conn, idProducto);
                if (p == null)
                    return ResultadoInventario.error(ResultadoInventario.Estado.NO_ENCONTRADO,
                        "Producto no encontrado.");
                p.setNombre(nombre.trim());
                p.setIdCategoria(idCategoria);
                p.setPrecioVenta(precioVenta);
                p.setCostoPromedio(costoPromedio != null ? costoPromedio : BigDecimal.ZERO);
                p.setStockMinimo(stockMinimo);
                p.setEsPerecible(esPerecible);
                if (estado != null) p.setEstado(estado);
                prodDAO.actualizar(conn, p);
                return ResultadoInventario.ok("Producto actualizado.");
            });
        } catch (Exception e) {
            return ResultadoInventario.error(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al actualizar el producto: " + e.getMessage());
        }
    }

    // ── Ingreso de mercadería (Must RF-INV-01) ────────────────────────────────

    /**
     * Registra el ingreso de mercadería. Transaccional:
     *  1. Incrementa stock del producto.
     *  2. Si el producto es perecible: crea un lote (numero_lote + fecha_vencimiento).
     *  3. Registra movimiento_stock tipo INGRESO.
     */
    public static ResultadoInventario registrarIngreso(String token,
            int idProducto, int cantidad, BigDecimal costoUnitario,
            String numeroLote, LocalDate fechaVencimiento) {

        if (!GestorSesion.esValido(token))
            return ResultadoInventario.error(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Sesión inválida.");
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoInventario.error(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Solo el administrador o gerente pueden registrar ingresos.");
        if (cantidad <= 0)
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "La cantidad debe ser mayor a 0.");
        if (costoUnitario == null || costoUnitario.signum() < 0)
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "El costo unitario no puede ser negativo.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                Producto p = prodDAO.buscarPorId(conn, idProducto);
                if (p == null)
                    return ResultadoInventario.error(ResultadoInventario.Estado.NO_ENCONTRADO,
                        "Producto no encontrado.");

                // Si es perecible, se requiere número de lote y fecha de vencimiento
                if (p.isEsPerecible()) {
                    if (numeroLote == null || numeroLote.isBlank())
                        return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                            "El producto es perecible: ingrese el número de lote.");
                    if (fechaVencimiento == null)
                        return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                            "El producto es perecible: ingrese la fecha de vencimiento.");
                    if (fechaVencimiento.isBefore(LocalDate.now()))
                        return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                            "La fecha de vencimiento no puede ser pasada.");

                    Lote lote = new Lote();
                    lote.setIdProducto(idProducto);
                    lote.setNumeroLote(numeroLote.trim());
                    lote.setFechaVencimiento(fechaVencimiento);
                    lote.setStockLote(cantidad);
                    lote.setCostoUnitario(costoUnitario);
                    loteDAO.crearConIdGenerado(conn, lote);
                }

                int stockAnterior = p.getStock();
                prodDAO.incrementarStock(conn, idProducto, cantidad);

                // Actualizar costo promedio ponderado
                if (costoUnitario.signum() > 0) {
                    BigDecimal totalAnterior = p.getCostoPromedio()
                        .multiply(BigDecimal.valueOf(stockAnterior));
                    BigDecimal totalNuevo = costoUnitario
                        .multiply(BigDecimal.valueOf(cantidad));
                    int stockTotal = stockAnterior + cantidad;
                    if (stockTotal > 0) {
                        BigDecimal nuevoCosto = totalAnterior.add(totalNuevo)
                            .divide(BigDecimal.valueOf(stockTotal), 4,
                                java.math.RoundingMode.HALF_UP);
                        p.setCostoPromedio(nuevoCosto);
                        p.setStock(stockTotal);
                        prodDAO.actualizar(conn, p);
                    }
                }

                MovimientoStock mov = new MovimientoStock();
                mov.setIdProducto(idProducto);
                mov.setNombreProducto(p.getNombre());
                mov.setTipo(MovimientoStock.TIPO_INGRESO);
                mov.setStockAnterior(stockAnterior);
                mov.setStockNuevo(stockAnterior + cantidad);
                mov.setPrecioCompraUnit(costoUnitario);
                mov.setIdUsuario(usuario.getId());
                mov.setNombreUsuario(usuario.getUsuario());
                movDAO.crear(conn, mov);

                return ResultadoInventario.ok(
                    "Ingreso registrado: +" + cantidad + " u. de \"" + p.getNombre() + "\".");
            });
        } catch (Exception e) {
            return ResultadoInventario.error(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al registrar el ingreso: " + e.getMessage());
        }
    }

    // ── Lotes FEFO ───────────────────────────────────────────────────────────

    public static List<Lote> listarLotesFEFO(String token, int idProducto) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> loteDAO.listarActivosFEFO(conn, idProducto));
        } catch (Exception e) {
            return List.of();
        }
    }

    public static List<Lote> listarTodosLotes(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> loteDAO.listarTodos(conn));
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Lotes activos que vencen en los próximos {@code diasAlerta} días. */
    public static List<Lote> listarLotesProximosVencer(String token, int diasAlerta) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> loteDAO.listarProximosVencer(conn, diasAlerta));
        } catch (Exception e) {
            return List.of();
        }
    }

    // ── Bajas de inventario (Should RF-INV-03) ────────────────────────────────

    /**
     * Registra una baja de inventario. Transaccional:
     *  1. Descuenta stock del producto.
     *  2. Si viene de un lote: descuenta stock del lote.
     *  3. Crea registro en baja_inventario.
     *  4. Registra movimiento_stock tipo BAJA.
     */
    public static ResultadoInventario registrarBaja(String token,
            int idProducto, Integer idLote, int cantidad, String motivo) {

        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR) &&
            !GestorSesion.tieneRol(token, Usuario.ROL_GERENTE))
            return ResultadoInventario.error(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Solo el administrador o gerente pueden registrar bajas.");
        if (cantidad <= 0)
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "La cantidad debe ser mayor a 0.");
        if (motivo == null || motivo.isBlank())
            return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                "El motivo de la baja es obligatorio.");
        try {
            Usuario usuario = GestorSesion.getUsuario(token);
            return BaseDAO.enTransaccion(conn -> {
                Producto p = prodDAO.buscarPorId(conn, idProducto);
                if (p == null)
                    return ResultadoInventario.error(ResultadoInventario.Estado.NO_ENCONTRADO,
                        "Producto no encontrado.");
                if (p.getStock() < cantidad)
                    return ResultadoInventario.error(ResultadoInventario.Estado.DATO_INVALIDO,
                        "Stock insuficiente (disponible: " + p.getStock() + ").");

                int stockAnterior = p.getStock();

                // Descontar stock del lote si viene de uno
                if (idLote != null) {
                    loteDAO.descontarStock(conn, idLote, cantidad);
                    // Marcar lote como agotado si quedó en 0
                    Lote l = loteDAO.buscarPorId(conn, idLote);
                    if (l != null && l.getStockLote() == 0)
                        loteDAO.actualizarEstado(conn, idLote, Lote.ESTADO_AGOTADO);
                }

                prodDAO.descontarStock(conn, idProducto, cantidad);

                BajaInventario baja = new BajaInventario();
                baja.setIdProducto(idProducto);
                baja.setIdLote(idLote);
                baja.setNombreProducto(p.getNombre());
                baja.setCantidad(cantidad);
                baja.setMotivo(motivo.toUpperCase().trim());
                baja.setCostoUnitario(p.getCostoPromedio());
                baja.setIdResponsable(usuario.getId());
                baja.setNombreResponsable(usuario.getUsuario());
                bajaDAO.crearConIdGenerado(conn, baja);

                MovimientoStock mov = new MovimientoStock();
                mov.setIdProducto(idProducto);
                mov.setNombreProducto(p.getNombre());
                mov.setTipo(MovimientoStock.TIPO_BAJA);
                mov.setStockAnterior(stockAnterior);
                mov.setStockNuevo(stockAnterior - cantidad);
                mov.setIdUsuario(usuario.getId());
                mov.setNombreUsuario(usuario.getUsuario());
                mov.setReferencia("BAJA-" + motivo.toUpperCase().trim());
                movDAO.crear(conn, mov);

                return ResultadoInventario.ok(
                    "Baja registrada: -" + cantidad + " u. de \"" + p.getNombre() + "\".");
            });
        } catch (Exception e) {
            return ResultadoInventario.error(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al registrar la baja: " + e.getMessage());
        }
    }

    public static List<BajaInventario> listarBajas(String token) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> bajaDAO.listar(conn));
        } catch (Exception e) {
            return List.of();
        }
    }

}

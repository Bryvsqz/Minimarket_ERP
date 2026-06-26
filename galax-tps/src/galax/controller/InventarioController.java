package galax.controller;

import galax.model.dao.HistorialPrecioDAO;
import galax.model.dao.MovimientoStockDAO;
import galax.model.dao.ProductoDAO;
import galax.model.entities.HistorialPrecio;
import galax.model.entities.MovimientoStock;
import galax.model.entities.Producto;
import galax.model.entities.Usuario;
import galax.util.TokenManager;
import galax.util.Validator;

import java.util.List;

/**
 * InventarioController - Lógica de gestión de inventario del minimarket.
 *
 * Cubre las siguientes historias de usuario:
 *   HU-GALAX-10: Actualización manual de stock tras conteo físico
 *   HU-GALAX-11: Alertas automáticas de stock mínimo
 *   HU-GALAX-12: Registro de ingreso de mercadería del proveedor
 *
 * Todas las operaciones validan el token y exigen rol ADMINISTRADOR:
 * el cajero no puede modificar el inventario (refuerzo de seguridad).
 *
 * Cada cambio queda registrado en MovimientoStock con dato anterior,
 * nuevo valor, usuario y timestamp (HU-10 y HU-12).
 */
public class InventarioController {

    /**
     * Resultado encapsulado de una operación de inventario.
     */
    public static class ResultadoInventario {
        public enum Estado {
            EXITO,
            NO_AUTORIZADO,    // token inválido o rol incorrecto
            DATO_INVALIDO,    // entrada del usuario inválida (HU-10 esc.2)
            NO_ENCONTRADO,    // producto no existe en el catálogo (HU-12 esc.2)
            ERROR_SISTEMA     // fallo al persistir (HU-10/12 esc.3)
        }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoInventario(Estado estado, String mensaje, Object dato) {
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
    //   HU-10 - Actualización manual de stock tras conteo físico
    // ====================================================================

    /**
     * Actualiza el stock de un producto al valor indicado por el administrador
     * tras un conteo físico del almacén. Registra el cambio en MovimientoStock.
     *
     * @param token        token de sesión del administrador
     * @param idProducto   producto a actualizar
     * @param nuevoStock   nueva cantidad física contada
     * @return resultado de la operación con el Producto actualizado en .dato
     */
    public static ResultadoInventario actualizarStock(String token, int idProducto, int nuevoStock) {
        // Validación de seguridad: solo administrador
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }

        // HU-10 esc.2: validar que el valor sea entero >= 0
        // (la validación de tipo "no numérico" se hace en la vista al parsear)
        try {
            Validator.exigirNoNegativo(nuevoStock, "stock");
        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                "El stock debe ser un número entero mayor o igual a cero.", null);
        }

        try {
            Producto producto = ProductoDAO.buscarPorId(idProducto);
            if (producto == null) {
                return new ResultadoInventario(ResultadoInventario.Estado.NO_ENCONTRADO,
                    "Producto no encontrado.", null);
            }

            // Guardamos el valor anterior ANTES de modificar (para auditoría)
            int stockAnterior = producto.getStock();
            if (stockAnterior == nuevoStock) {
                return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                    "El nuevo stock es igual al actual. No se realizó ningún cambio.", null);
            }

            // Aplicar el cambio en el producto
            producto.setStock(nuevoStock);

            // Persistir: si falla NO se aplica el cambio (HU-10 esc.3)
            boolean ok = ProductoDAO.actualizar(producto);
            if (!ok) {
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al actualizar el inventario. Los datos no fueron modificados. Intente nuevamente.",
                    null);
            }

            // Registrar el movimiento de auditoría
            Usuario admin = TokenManager.getUsuario(token);
            registrarMovimiento(producto, MovimientoStock.TIPO_AJUSTE_MANUAL,
                stockAnterior, nuevoStock, 0, admin, "Conteo físico");

            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                String.format("Stock actualizado: %s - %d >> %d unidades",
                    producto.getNombre(), stockAnterior, nuevoStock),
                producto);

        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                ex.getMessage(), null);
        } catch (Exception e) {
            // HU-10 esc.3
            System.err.println("[InventarioController] Error al actualizar stock: " + e.getMessage());
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al actualizar el inventario. Los datos no fueron modificados. Intente nuevamente.",
                null);
        }
    }

    // ====================================================================
    //   HU-11 - Alertas automáticas de stock mínimo
    // ====================================================================

    /**
     * Retorna la lista de productos cuyo stock actual está en o por debajo
     * del umbral mínimo configurado. La vista del administrador usa este
     * método para mostrar el panel de alertas (HU-11 esc.1).
     *
     * Si un producto tiene stock mínimo = 0, no generará alerta (lo que
     * facilita identificar productos sin umbral configurado - HU-11 esc.2).
     */
    public static ResultadoInventario obtenerAlertas(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            List<Producto> conStockBajo = ProductoDAO.listarConStockBajo();
            // Filtramos los que sí tienen umbral configurado (>0) para generar alerta real
            List<Producto> alertas = new java.util.ArrayList<>();
            List<Producto> sinUmbral = new java.util.ArrayList<>();
            for (Producto p : conStockBajo) {
                if (p.getStockMinimo() > 0) alertas.add(p);
                else sinUmbral.add(p);
            }
            // Devolvemos las dos listas: la vista mostrará alertas y recordatorios
            Object[] datos = new Object[]{alertas, sinUmbral};
            String msg = alertas.isEmpty() && sinUmbral.isEmpty()
                ? "Sin productos con stock bajo."
                : alertas.size() + " producto(s) con stock bajo el mínimo.";
            return new ResultadoInventario(ResultadoInventario.Estado.EXITO, msg, datos);
        } catch (Exception e) {
            // HU-11 esc.3: si falla la consulta, el administrador puede revisar manualmente
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "No se pudieron cargar las alertas. Puede consultar el inventario manualmente.",
                null);
        }
    }

    /**
     * Actualiza el umbral mínimo de un producto (HU-11 esc.2: configurar umbral).
     */
    public static ResultadoInventario actualizarStockMinimo(String token, int idProducto, int nuevoMinimo) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Validator.exigirNoNegativo(nuevoMinimo, "stock mínimo");
            Producto p = ProductoDAO.buscarPorId(idProducto);
            if (p == null) {
                return new ResultadoInventario(ResultadoInventario.Estado.NO_ENCONTRADO,
                    "Producto no encontrado.", null);
            }
            p.setStockMinimo(nuevoMinimo);
            if (!ProductoDAO.actualizar(p)) {
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al actualizar el umbral mínimo.", null);
            }
            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                "Umbral mínimo actualizado: " + nuevoMinimo + " unidades", p);
        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al actualizar el umbral mínimo.", null);
        }
    }

    // ====================================================================
    //   HU-12 - Registro de ingreso de mercadería del proveedor
    // ====================================================================

    /**
     * Registra el ingreso de mercadería al inventario después de una compra
     * a proveedor. Aumenta el stock del producto y deja constancia del precio
     * de costo y la cantidad ingresada en el historial de movimientos.
     *
     * HU-12 escenario 2: si el producto no existe en el catálogo, la operación
     * se rechaza y la vista debe ofrecer registrar el producto primero.
     *
     * @param token            sesión del administrador
     * @param idProducto       producto al que ingresa stock
     * @param cantidadIngreso  unidades recibidas (debe ser > 0)
     * @param precioCompraUnit  precio unitario de costo de esta compra
     * @param referencia       opcional: número de factura/guía del proveedor
     */
    public static ResultadoInventario registrarIngreso(String token, int idProducto,
                                                      int cantidadIngreso,
                                                      double precioCompraUnit,
                                                      String referencia) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada. Se requiere rol administrador.", null);
        }

        try {
            // Validaciones de entrada
            if (cantidadIngreso <= 0) {
                return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                    "La cantidad ingresada debe ser mayor a 0.", null);
            }
            if (precioCompraUnit < 0) {
                return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                    "El precio de compra no puede ser negativo.", null);
            }

            // HU-12 esc.2: producto debe existir en el catálogo
            Producto producto = ProductoDAO.buscarPorId(idProducto);
            if (producto == null) {
                return new ResultadoInventario(ResultadoInventario.Estado.NO_ENCONTRADO,
                    "Producto no encontrado. Regístrelo primero en el catálogo antes de ingresar stock.",
                    null);
            }

            // Aplicar el ingreso al producto
            int stockAnterior = producto.getStock();
            producto.aumentarStock(cantidadIngreso);
            producto.setPrecioCompra(precioCompraUnit); // actualizar costo más reciente

            // Persistir: si falla, ningún cambio queda registrado (HU-12 esc.3)
            if (!ProductoDAO.actualizar(producto)) {
                // Revertir el cambio en memoria por consistencia
                producto.setStock(stockAnterior);
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al registrar el ingreso. Los datos no fueron guardados. Intente nuevamente.",
                    null);
            }

            // Registrar el movimiento de auditoría
            Usuario admin = TokenManager.getUsuario(token);
            registrarMovimiento(producto, MovimientoStock.TIPO_INGRESO,
                stockAnterior, producto.getStock(), precioCompraUnit, admin, referencia);

            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                String.format("Ingreso registrado: %s +%d uds. Stock actual: %d",
                    producto.getNombre(), cantidadIngreso, producto.getStock()),
                producto);

        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                ex.getMessage(), null);
        } catch (Exception e) {
            // HU-12 esc.3
            System.err.println("[InventarioController] Error en ingreso: " + e.getMessage());
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al registrar el ingreso. Los datos no fueron guardados. Intente nuevamente.",
                null);
        }
    }

    // ====================================================================
    //   HU-12 rediseño - Editar producto completo y crear nuevo
    // ====================================================================

    /**
     * Edita los atributos editables de un producto: código de barras,
     * nombre, categoría, precio venta, precio compra, stock, stock mínimo.
     * El ID y el margen no son editables (el margen se calcula).
     *
     * Aplica todos los cambios y, si la persistencia falla, no toca
     * el catálogo (rollback en memoria). Cumple HU-10/12/13 con
     * un único punto de entrada unificado.
     */
    public static ResultadoInventario editarProducto(String token, int idProducto,
                                                      String codigoBarras, String nombre,
                                                      String categoria, double precioVenta,
                                                      double precioCompra, int stock, int stockMinimo) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Producto p = ProductoDAO.buscarPorId(idProducto);
            if (p == null) {
                return new ResultadoInventario(ResultadoInventario.Estado.NO_ENCONTRADO,
                    "Producto no encontrado.", null);
            }
            // Snapshot por si hay que revertir
            String cbAnt = p.getCodigoBarras();
            String nomAnt = p.getNombre();
            String catAnt = p.getCategoria();
            double pvAnt = p.getPrecioVenta();
            double pcAnt = p.getPrecioCompra();
            int stAnt = p.getStock();
            int smAnt = p.getStockMinimo();

            // Aplicar cambios usando los setters con validación
            p.setCodigoBarras(codigoBarras);
            p.setNombre(nombre);
            p.setCategoria(categoria);
            p.setPrecioVenta(precioVenta);
            p.setPrecioCompra(precioCompra);
            p.setStock(stock);
            p.setStockMinimo(stockMinimo);

            if (!ProductoDAO.actualizar(p)) {
                // rollback
                p.setCodigoBarras(cbAnt); p.setNombre(nomAnt); p.setCategoria(catAnt);
                p.setPrecioVenta(pvAnt); p.setPrecioCompra(pcAnt);
                p.setStock(stAnt); p.setStockMinimo(smAnt);
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al guardar los cambios. Intente nuevamente.", null);
            }
            Usuario admin = TokenManager.getUsuario(token);

            // Auditoría de stock solo si cambió el stock
            if (stAnt != stock) {
                registrarMovimiento(p, MovimientoStock.TIPO_AJUSTE_MANUAL,
                    stAnt, stock, 0, admin, "Edición manual");
            }
            // Auditoría de precios si cambió alguno de los dos precios
            if (Double.compare(pvAnt, precioVenta) != 0
                    || Double.compare(pcAnt, precioCompra) != 0) {
                registrarCambioPrecio(p, pvAnt, pcAnt, admin);
            }
            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                "Producto '" + p.getNombre() + "' actualizado.", p);

        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al actualizar el producto.", null);
        }
    }

    /**
     * Crea un nuevo producto en el catálogo con todos sus atributos.
     * Se usa desde el módulo de ingreso de mercadería cuando el admin
     * selecciona "Nuevo producto..." en lugar de uno existente (HU-12 rediseño).
     *
     * @return resultado con el Producto creado en .dato
     */
    public static ResultadoInventario crearProducto(String token, String codigoBarras,
                                                     String nombre, String categoria,
                                                     double precioVenta, double precioCompra,
                                                     int stockInicial, int stockMinimo) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            // Detectar duplicados por nombre o código de barras
            if (ProductoDAO.buscarPorNombreExacto(nombre) != null) {
                return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                    "Ya existe un producto con el nombre '" + nombre + "'.", null);
            }
            if (codigoBarras != null && !codigoBarras.trim().isEmpty()) {
                Producto duplicado = ProductoDAO.buscarPorCodigoBarras(codigoBarras.trim());
                if (duplicado != null) {
                    return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO,
                        "Ya existe un producto con ese código de barras: " + duplicado.getNombre(), null);
                }
            }

            Producto nuevo = new Producto();
            nuevo.setCodigoBarras(codigoBarras);
            nuevo.setNombre(nombre);
            nuevo.setCategoria(categoria);
            nuevo.setPrecioVenta(precioVenta);
            nuevo.setPrecioCompra(precioCompra);
            nuevo.setStock(stockInicial);
            nuevo.setStockMinimo(stockMinimo);

            if (!ProductoDAO.crear(nuevo)) {
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al crear el producto. Intente nuevamente.", null);
            }
            // Registrar el stock inicial como ingreso
            if (stockInicial > 0) {
                Usuario admin = TokenManager.getUsuario(token);
                registrarMovimiento(nuevo, MovimientoStock.TIPO_INGRESO,
                    0, stockInicial, precioCompra, admin, "Alta de producto");
            }
            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                "Producto '" + nombre + "' creado correctamente.", nuevo);

        } catch (IllegalArgumentException ex) {
            return new ResultadoInventario(ResultadoInventario.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[InventarioController] Error al crear producto: " + e.getMessage());
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al crear el producto.", null);
        }
    }

    /**
     * Elimina un producto del catálogo. Es una operación destructiva pero
     * no rompe la trazabilidad: las ventas históricas que lo referencien
     * conservan el snapshot del nombre y precio en sus líneas (campos
     * nombreProducto y precioUnitario de ItemVenta).
     *
     * Se permite incluso si el producto tiene stock; el admin es responsable
     * de revisar el inventario físico tras la baja.
     */
    public static ResultadoInventario eliminarProducto(String token, int idProducto) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoInventario(ResultadoInventario.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            Producto p = ProductoDAO.buscarPorId(idProducto);
            if (p == null) {
                return new ResultadoInventario(ResultadoInventario.Estado.NO_ENCONTRADO,
                    "Producto no encontrado.", null);
            }
            if (!ProductoDAO.eliminar(idProducto)) {
                return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                    "Error al eliminar el producto. Intente nuevamente.", null);
            }
            // Auditoría: registrar la baja como un movimiento especial
            try {
                Usuario admin = TokenManager.getUsuario(token);
                registrarMovimiento(p, MovimientoStock.TIPO_AJUSTE_MANUAL,
                    p.getStock(), 0, 0, admin, "Baja del producto");
            } catch (Exception ignored) {}
            return new ResultadoInventario(ResultadoInventario.Estado.EXITO,
                "Producto '" + p.getNombre() + "' eliminado correctamente.", p);
        } catch (Exception e) {
            return new ResultadoInventario(ResultadoInventario.Estado.ERROR_SISTEMA,
                "Error al eliminar el producto.", null);
        }
    }

    /**
     * Registra un ingreso de mercadería sin referencia (la referencia
     * fue eliminada por decisión del cliente, HU-12 rediseño). Sobrecarga
     * que delega al método original con referencia vacía.
     */
    public static ResultadoInventario registrarIngreso(String token, int idProducto,
                                                      int cantidadIngreso, double precioCompraUnit) {
        return registrarIngreso(token, idProducto, cantidadIngreso, precioCompraUnit, "");
    }

    // ====================================================================
    //   Consultas de soporte para la vista
    // ====================================================================

    /**
     * Retorna todos los productos del catálogo activo (para la tabla principal).
     */
    public static List<Producto> listarTodos(String token) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new java.util.ArrayList<>();
        }
        return ProductoDAO.listarTodos();
    }

    /**
     * Retorna el historial de movimientos de un producto (vista de detalle).
     */
    public static List<MovimientoStock> historial(String token, int idProducto) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new java.util.ArrayList<>();
        }
        return MovimientoStockDAO.listarPorProducto(idProducto);
    }

    // ====================================================================
    //   Helper privado: registrar un movimiento de auditoría
    // ====================================================================

    /**
     * Helper centralizado para crear y persistir un movimiento de stock.
     * Si falla el registro de auditoría, lo informamos en consola pero
     * no revertimos la operación principal (el cambio de stock ya está hecho).
     */
    private static void registrarMovimiento(Producto p, String tipo, int stockAnt, int stockNvo,
                                            double precioCompra, Usuario usuario, String referencia) {
        try {
            MovimientoStock mov = new MovimientoStock();
            mov.setIdProducto(p.getId());
            mov.setNombreProducto(p.getNombre());
            mov.setTipo(tipo);
            mov.setStockAnterior(stockAnt);
            mov.setStockNuevo(stockNvo);
            mov.setPrecioCompraUnit(precioCompra);
            mov.setIdUsuario(usuario.getId());
            mov.setNombreUsuario(usuario.getUsuario());
            mov.setReferencia(referencia == null ? "" : referencia);
            MovimientoStockDAO.crear(mov);
        } catch (Exception e) {
            System.err.println("[InventarioController] No se pudo registrar el movimiento de auditoría: "
                    + e.getMessage());
        }
    }

    /**
     * Registra un cambio de precio de venta y/o compra en historial_precios.txt.
     * Se llama desde editarProducto cuando detecta que al menos uno de los
     * dos precios cambió respecto al valor anterior.
     */
    private static void registrarCambioPrecio(Producto p, double pvAnt, double pcAnt,
                                               Usuario admin) {
        try {
            HistorialPrecio h = new HistorialPrecio();
            h.setIdProducto(p.getId());
            h.setNombreProducto(p.getNombre());
            h.setPrecioVentaAnterior(pvAnt);
            h.setPrecioVentaNuevo(p.getPrecioVenta());
            h.setPrecioCompraAnterior(pcAnt);
            h.setPrecioCompraNuevo(p.getPrecioCompra());
            h.setIdAdmin(admin.getId());
            h.setNombreAdmin(admin.getUsuario());
            HistorialPrecioDAO.crear(h);
        } catch (Exception e) {
            System.err.println("[InventarioController] No se pudo registrar cambio de precio: "
                    + e.getMessage());
        }
    }

    /**
     * Retorna el historial de cambios de precio de un producto.
     * Expuesto para que la vista de inventario pueda mostrarlo.
     */
    public static List<HistorialPrecio> historialPrecios(String token, int idProducto) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new java.util.ArrayList<>();
        }
        return HistorialPrecioDAO.listarPorProducto(idProducto);
    }
}

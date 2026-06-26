package galax.controller;

import galax.model.dao.ItemVentaDAO;
import galax.model.dao.UsuarioDAO;
import galax.model.dao.VentaDAO;
import galax.model.entities.ItemVenta;
import galax.model.entities.Usuario;
import galax.model.entities.Venta;
import galax.util.TokenManager;

import java.time.LocalDate;
import java.util.*;

/**
 * ReporteController - Generación de reportes operativos del minimarket.
 *
 * Cubre:
 *   HU-GALAX-16: Consulta del historial de ventas (turno actual o fechas anteriores)
 *   HU-GALAX-17: Reporte de productos más vendidos del día o de la semana
 *
 * Todas las operaciones validan que la sesión sea de un administrador
 * antes de devolver datos.
 *
 * Las consultas se ejecutan en memoria sobre los archivos planos: para
 * volúmenes típicos de un minimarket (cientos de ventas por día) el
 * rendimiento es perfectamente aceptable y mantiene la simplicidad
 * exigida por la "regla del profesor" (sin SQL).
 */
public class ReporteController {

    // ====================================================================
    //   Tipos de retorno
    // ====================================================================

    public static class ResultadoReporte {
        public enum Estado { EXITO, NO_AUTORIZADO, SIN_DATOS, ERROR_SISTEMA }

        private final Estado estado;
        private final String mensaje;
        private final Object dato;

        public ResultadoReporte(Estado estado, String mensaje, Object dato) {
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
     * Fila de la tabla de historial de ventas.
     * Empaqueta lo que la vista mostrará al administrador.
     */
    public static class FilaVenta {
        public final int idVenta;
        public final String fechaHora;
        public final String cajero;
        public final int numItems;
        public final double total;
        public final String metodoPago;
        public final String estado;

        public FilaVenta(int idVenta, String fechaHora, String cajero,
                         int numItems, double total, String metodoPago, String estado) {
            this.idVenta = idVenta;
            this.fechaHora = fechaHora;
            this.cajero = cajero;
            this.numItems = numItems;
            this.total = total;
            this.metodoPago = metodoPago;
            this.estado = estado;
        }
    }

    /**
     * Fila del ranking de productos más vendidos.
     */
    public static class FilaRankingProducto {
        public final int idProducto;
        public final String nombre;
        public final int unidadesVendidas;
        public final double ingresoTotal;

        public FilaRankingProducto(int idProducto, String nombre,
                                    int unidadesVendidas, double ingresoTotal) {
            this.idProducto = idProducto;
            this.nombre = nombre;
            this.unidadesVendidas = unidadesVendidas;
            this.ingresoTotal = ingresoTotal;
        }
    }

    /**
     * Resumen agregado para mostrar al pie de un reporte.
     */
    public static class ResumenReporte {
        public final int numVentas;
        public final double totalEfectivo;
        public final double totalDigital;
        public final double totalGeneral;
        public final int numReembolsos;
        public final double totalReembolsos;
        public final double netoGeneral;

        public ResumenReporte(int numVentas, double totalEfectivo, double totalDigital,
                              int numReembolsos, double totalReembolsos) {
            this.numVentas = numVentas;
            this.totalEfectivo = totalEfectivo;
            this.totalDigital = totalDigital;
            this.totalGeneral = totalEfectivo + totalDigital;
            this.numReembolsos = numReembolsos;
            this.totalReembolsos = totalReembolsos;
            this.netoGeneral = this.totalGeneral - totalReembolsos;
        }
    }

    // ====================================================================
    //   HU-16 - Historial de ventas
    // ====================================================================

    /**
     * Retorna las ventas de un rango de fechas, opcionalmente filtradas
     * por cajero. El parámetro idCajero = 0 significa "todos los cajeros".
     *
     * HU-16 esc.1: lista con todas las ventas del período
     * HU-16 esc.2: lista vacía con mensaje específico
     * HU-16 esc.3: error de sistema al cargar
     *
     * @return ResultadoReporte con una List<FilaVenta> en .dato
     */
    public static ResultadoReporte historialVentas(String token, LocalDate desde,
                                                    LocalDate hasta, int idCajero) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoReporte(ResultadoReporte.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            // Filtrar ventas que estén dentro del rango y (opcionalmente) cajero
            List<Venta> todas = VentaDAO.listarTodas();
            List<Venta> filtradas = new ArrayList<>();
            for (Venta v : todas) {
                LocalDate fv = v.getFechaHora().toLocalDate();
                boolean enRango = !fv.isBefore(desde) && !fv.isAfter(hasta);
                boolean cajeroOk = (idCajero == 0) || (v.getIdCajero() == idCajero);
                if (enRango && cajeroOk) filtradas.add(v);
            }

            // HU-16 esc.2: sin datos
            if (filtradas.isEmpty()) {
                return new ResultadoReporte(ResultadoReporte.Estado.SIN_DATOS,
                    "No se encontraron ventas para el período seleccionado.",
                    new ArrayList<FilaVenta>());
            }

            // Construir filas con info legible
            List<FilaVenta> filas = new ArrayList<>();
            for (Venta v : filtradas) {
                Usuario cajero = UsuarioDAO.buscarPorId(v.getIdCajero());
                String nombreCajero = cajero != null ? cajero.getUsuario() : "-";
                List<ItemVenta> items = ItemVentaDAO.listarPorVenta(v.getId());
                int totItems = 0;
                for (ItemVenta i : items) totItems += i.getCantidad();
                filas.add(new FilaVenta(
                    v.getId(),
                    v.getFechaHora().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                    nombreCajero,
                    totItems,
                    v.getTotal(),
                    v.getMetodoPago(),
                    v.getEstado()
                ));
            }
            // Ordenar de más reciente a más antigua (más útil al administrador)
            filas.sort((a, b) -> b.fechaHora.compareTo(a.fechaHora));

            return new ResultadoReporte(ResultadoReporte.Estado.EXITO,
                filas.size() + " ventas encontradas.", filas);

        } catch (Exception e) {
            // HU-16 esc.3
            System.err.println("[ReporteController] Error en historial: " + e.getMessage());
            return new ResultadoReporte(ResultadoReporte.Estado.ERROR_SISTEMA,
                "No se pudo cargar el historial. Intente nuevamente.", null);
        }
    }

    /**
     * Calcula el resumen agregado de un conjunto de FilaVenta ya filtrado,
     * incluyendo las devoluciones por REEMBOLSO que correspondan a esas
     * mismas ventas (los CAMBIOS no afectan al neto: la venta sigue intacta).
     *
     * @param filas    filas de ventas ya filtradas por la vista
     * @return resumen con bruto, reembolsos y neto
     */
    public static ResumenReporte resumirFilas(List<FilaVenta> filas) {
        int n = 0;
        double efectivo = 0, digital = 0;
        // Mapa idVenta -> métodoPago, para imputar los reembolsos correctamente
        java.util.Map<Integer, String> metodoPorVenta = new java.util.HashMap<>();
        for (FilaVenta f : filas) {
            // Solo cuentan las ventas cobradas; las anuladas se muestran pero no suman
            if (!Venta.ESTADO_COBRADA.equalsIgnoreCase(f.estado)) continue;
            n++;
            metodoPorVenta.put(f.idVenta, f.metodoPago);
            if (Venta.PAGO_EFECTIVO.equalsIgnoreCase(f.metodoPago)) {
                efectivo += f.total;
            } else {
                digital += f.total;
            }
        }
        // Sumar los reembolsos asociados a las ventas listadas
        int nReembolsos = 0;
        double montoReembolsos = 0;
        try {
            for (galax.model.entities.Devolucion d :
                    galax.model.dao.DevolucionDAO.listarTodas()) {
                if (!galax.model.entities.Devolucion.TIPO_REEMBOLSO
                        .equals(d.getTipoResolucion())) continue;
                if (!metodoPorVenta.containsKey(d.getIdVentaOriginal())) continue;
                nReembolsos++;
                montoReembolsos += d.getMontoDevolver();
            }
        } catch (Exception ignored) {
            // Sin archivo de devoluciones, ignoramos
        }
        return new ResumenReporte(n, efectivo, digital, nReembolsos, montoReembolsos);
    }

    /**
     * Lista los items detallados de una venta específica (para el diálogo
     * de "ver detalle" en el reporte de ventas).
     */
    public static List<ItemVenta> detalleVenta(String token, int idVenta) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ArrayList<>();
        }
        return ItemVentaDAO.listarPorVenta(idVenta);
    }

    // ====================================================================
    //   HU-17 - Productos más vendidos
    // ====================================================================

    /**
     * Calcula el ranking de productos vendidos en el rango indicado,
     * ordenados de mayor a menor cantidad.
     *
     * HU-17 esc.1: lista no vacía con productos y sus métricas
     * HU-17 esc.2: lista vacía cuando no hay ventas en el período
     * HU-17 esc.3: error de sistema al procesar
     *
     * @return ResultadoReporte con una List<FilaRankingProducto> en .dato
     */
    public static ResultadoReporte productosMasVendidos(String token, LocalDate desde, LocalDate hasta) {
        if (!TokenManager.tieneRol(token, Usuario.ROL_ADMINISTRADOR)) {
            return new ResultadoReporte(ResultadoReporte.Estado.NO_AUTORIZADO,
                "Operación no autorizada.", null);
        }
        try {
            // 1) Obtener IDs de ventas cobradas en el rango
            Set<Integer> idsVentas = new HashSet<>();
            for (Venta v : VentaDAO.listarTodas()) {
                LocalDate fv = v.getFechaHora().toLocalDate();
                if (!fv.isBefore(desde) && !fv.isAfter(hasta) && v.estaCobrada()) {
                    idsVentas.add(v.getId());
                }
            }

            if (idsVentas.isEmpty()) {
                // HU-17 esc.2
                return new ResultadoReporte(ResultadoReporte.Estado.SIN_DATOS,
                    "No hay ventas registradas en el período seleccionado para generar el reporte.",
                    new ArrayList<FilaRankingProducto>());
            }

            // 2) Acumular cantidades e ingresos por producto
            Map<Integer, int[]> cantidadPorId = new HashMap<>();      // idProd -> [cantidad]
            Map<Integer, double[]> ingresoPorId = new HashMap<>();    // idProd -> [ingreso]
            Map<Integer, String> nombrePorId = new HashMap<>();

            for (ItemVenta item : ItemVentaDAO.listarTodos()) {
                if (!idsVentas.contains(item.getIdVenta())) continue;

                int idP = item.getIdProducto();
                cantidadPorId.computeIfAbsent(idP, k -> new int[]{0})[0] += item.getCantidad();
                ingresoPorId.computeIfAbsent(idP, k -> new double[]{0})[0] += item.getSubtotal();
                nombrePorId.putIfAbsent(idP, item.getNombreProducto());
            }

            // 3) Construir y ordenar el ranking
            List<FilaRankingProducto> ranking = new ArrayList<>();
            for (Map.Entry<Integer, int[]> e : cantidadPorId.entrySet()) {
                int idP = e.getKey();
                ranking.add(new FilaRankingProducto(
                    idP,
                    nombrePorId.get(idP),
                    e.getValue()[0],
                    ingresoPorId.get(idP)[0]
                ));
            }
            ranking.sort((a, b) -> Integer.compare(b.unidadesVendidas, a.unidadesVendidas));

            return new ResultadoReporte(ResultadoReporte.Estado.EXITO,
                ranking.size() + " productos vendidos en el período.", ranking);

        } catch (Exception e) {
            // HU-17 esc.3
            System.err.println("[ReporteController] Error en ranking: " + e.getMessage());
            return new ResultadoReporte(ResultadoReporte.Estado.ERROR_SISTEMA,
                "No se pudo generar el reporte. Intente nuevamente.", null);
        }
    }
}

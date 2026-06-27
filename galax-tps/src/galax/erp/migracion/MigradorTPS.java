package galax.erp.migracion;

import galax.erp.dominio.*;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.*;
import galax.util.FileManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MigradorTPS — carga única de los datos planos del TPS (/data/*.txt) a la base
 * de datos relacional del ERP (PostgreSQL).
 *
 * ESTRATEGIA
 *   - Lee los .txt REUTILIZANDO el FileManager y las entidades del TPS
 *     (galax.model.entities.*.desdeLineaCSV): así el parseo y sus validaciones
 *     ya probadas no se reescriben, y se evita depender de los encabezados '#'
 *     de los archivos (que están desactualizados respecto al formato real).
 *   - Convierte cada entidad TPS a su equivalente del dominio ERP
 *     (galax.erp.dominio.*), con los montos en BigDecimal.
 *   - Inserta en ORDEN DE DEPENDENCIAS (maestros antes que transaccionales)
 *     dentro de UNA sola transacción: si algo falla, se revierte todo (ACID).
 *   - Tras cargar, valida TOTALES DE CONTROL (conteos y sumas de montos) y
 *     reporta cualquier diferencia.
 *
 * REGLAS DE TRADUCCIÓN APLICADAS (decisiones de migración)
 *   - usuario.id_admin_creador = 0  → NULL  (centinela "sin creador")
 *   - venta.id_cliente = 0/ausente  → NULL  (venta sin cliente)
 *   - producto.categoria (texto)    → id_categoria (FK, vía CategoriaDAO)
 *   - producto.precioCompra (double)→ costo_promedio (DECIMAL(12,4))
 *   - item_venta: se DESCARTA idAdminAutoriza (no existe columna en el ERP)
 *   - movimiento_stock.precio_compra_unit: sólo se conserva en los INGRESO
 *   - Producto 12 'Cifrut' (borrado físicamente en el TPS, pero referenciado por
 *     movimiento_stock) se RECREA como INACTIVO para no romper la FK ni perder
 *     la auditoría.
 *   - historial_precio: las filas cuyo precio excede DECIMAL(10,2) (artefacto de
 *     prueba 1.0E10 del TPS) se OMITEN y se reportan como anomalías.
 *
 * EJECUCIÓN (desde la RAÍZ del proyecto, donde está la carpeta /data):
 *   javac -cp "galax-tps/lib/*" -d galax-tps/out -sourcepath galax-tps/src \
 *         galax-tps/src/galax/erp/migracion/MigradorTPS.java
 *   java  -cp "galax-tps/out;galax-tps/lib/*" galax.erp.migracion.MigradorTPS
 *
 * Requisitos: contenedor 'galax_erp_db' levantado y esquema.sql ya ejecutado
 * (tablas vacías salvo las semillas de categoría/parámetros/segmentos).
 */
public class MigradorTPS {

    // ----- DAOs del ERP (inserción con id explícito) -----
    private static final CategoriaDAO        catDao   = new CategoriaDAO();
    private static final UsuarioDAO          usrDao   = new UsuarioDAO();
    private static final ClienteDAO          cliDao   = new ClienteDAO();
    private static final ProductoDAO         prodDao  = new ProductoDAO();
    private static final TurnoDAO            turDao   = new TurnoDAO();
    private static final VentaDAO            venDao   = new VentaDAO();
    private static final ItemVentaDAO        itemDao  = new ItemVentaDAO();
    private static final TicketDAO           tickDao  = new TicketDAO();
    private static final DevolucionDAO       devDao   = new DevolucionDAO();
    private static final MovimientoStockDAO  movDao   = new MovimientoStockDAO();
    private static final HistorialPrecioDAO  histDao  = new HistorialPrecioDAO();

    // Producto sintético que reemplaza al 'Cifrut' borrado físicamente en el TPS.
    private static final int ID_PRODUCTO_CIFRUT = 12;

    // ----- Acumulador del reporte de control -----
    private static final List<String> reporte = new ArrayList<>();
    private static final List<String> anomalias = new ArrayList<>();

    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("  ERP Galax — Migración de datos TPS (/data/*.txt) → PostgreSQL");
        System.out.println("==================================================================");
        try {
            BaseDAO.enTransaccion(conn -> {
                verificarTablasVacias(conn);
                Map<String, Integer> catMap = catDao.mapaNombreAId(conn);

                // 1) MAESTROS
                migrarUsuarios(conn);
                migrarClientes(conn);
                migrarProductos(conn, catMap);

                // 2) TRANSACCIONALES (respetando FK)
                migrarTurnos(conn);
                migrarVentas(conn);
                migrarItemsVenta(conn);
                migrarTickets(conn);
                migrarDevoluciones(conn);
                migrarMovimientosStock(conn);
                migrarHistorialPrecios(conn);

                // 3) Reajustar las secuencias SERIAL al MAX(id) insertado
                reiniciarSecuencias(conn);

                // 4) Totales de control (dentro de la misma transacción)
                validarTotalesControl(conn);
                return null;
            });
            imprimirReporte();
            System.out.println("\n✔ MIGRACIÓN COMPLETADA Y CONFIRMADA (commit).");
        } catch (Exception e) {
            System.err.println("\n[X] MIGRACIÓN ABORTADA — se revirtió todo (rollback). Motivo:");
            System.err.println("   " + e.getMessage());
            if (e.getCause() != null) System.err.println("   Causa: " + e.getCause().getMessage());
            System.exit(1);
        }
    }

    // ==================================================================
    //   Verificación previa
    // ==================================================================
    private static void verificarTablasVacias(Connection conn) throws SQLException {
        if (contar(conn, "SELECT count(*) FROM usuario") > 0
                || contar(conn, "SELECT count(*) FROM venta") > 0) {
            throw new IllegalStateException(
                "Las tablas del ERP ya contienen datos. Para una migración limpia, re-ejecuta "
                + "sql/esquema.sql (dropea+recrea+siembra) y vuelve a correr el migrador.");
        }
    }

    // ==================================================================
    //   1) MAESTROS
    // ==================================================================
    private static void migrarUsuarios(Connection conn) throws SQLException {
        int n = 0;
        // Orden ascendente de id: el self-FK id_admin_creador siempre apunta a un id menor.
        List<galax.model.entities.Usuario> tps = new ArrayList<>();
        for (String l : FileManager.leerLineas("usuarios.txt")) tps.add(galax.model.entities.Usuario.desdeLineaCSV(l));
        tps.sort((a, b) -> Integer.compare(a.getId(), b.getId()));
        for (galax.model.entities.Usuario t : tps) {
            Usuario u = new Usuario();
            u.setId(t.getId());
            u.setUsuario(t.getUsuario());
            u.setPasswordHash(t.getPasswordHash());
            u.setRol(t.getRol());
            u.setEstado(t.getEstado());
            u.setFechaCreacion(t.getFechaCreacion());
            u.setIdAdminCreador(t.getAdminCreadorId() > 0 ? t.getAdminCreadorId() : null); // 0 → NULL
            usrDao.insertar(conn, u);
            n++;
        }
        reporte.add(fila("usuario", tps.size(), n, ""));
    }

    private static void migrarClientes(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("clientes.txt")) {
            galax.model.entities.Cliente t = galax.model.entities.Cliente.desdeLineaCSV(l);
            origen++;
            Cliente c = new Cliente();
            c.setId(t.getId());
            c.setDni(t.getDni());
            c.setNombresApellidos(t.getNombresApellidos());
            c.setFechaRegistro(t.getFechaRegistro());
            // saldo_puntos = 0 y segmento = NUEVO (valores por defecto de la entidad)
            cliDao.insertar(conn, c);
            n++;
        }
        reporte.add(fila("cliente", origen, n, ""));
    }

    private static void migrarProductos(Connection conn, Map<String, Integer> catMap) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("productos.txt")) {
            galax.model.entities.Producto t = galax.model.entities.Producto.desdeLineaCSV(l);
            origen++;
            Producto p = new Producto();
            p.setId(t.getId());
            p.setCodigoBarras(t.getCodigoBarras());
            p.setNombre(t.getNombre());
            p.setIdCategoria(idCategoria(catMap, t.getCategoria()));
            p.setPrecioVenta(money2(t.getPrecioVenta()));
            p.setCostoPromedio(money4(t.getPrecioCompra())); // precioCompra → costo_promedio
            p.setStock(t.getStock());
            p.setStockMinimo(t.getStockMinimo());
            p.setEsPerecible(false);
            p.setEstado(t.getEstado());
            prodDao.insertar(conn, p);
            n++;
        }
        // Recrear 'Cifrut' (id 12) como INACTIVO: borrado físicamente en el TPS pero
        // referenciado por movimiento_stock. Datos tomados de su fila INGRESO (costo 0.8).
        Producto cifrut = new Producto();
        cifrut.setId(ID_PRODUCTO_CIFRUT);
        cifrut.setCodigoBarras("MIGRADO-12");
        cifrut.setNombre("Cifrut");
        cifrut.setIdCategoria(idCategoria(catMap, "OTROS"));
        cifrut.setPrecioVenta(new BigDecimal("0.01")); // placeholder (CHECK exige > 0; queda INACTIVO)
        cifrut.setCostoPromedio(money4(0.8));
        cifrut.setStock(0);
        cifrut.setStockMinimo(0);
        cifrut.setEsPerecible(false);
        cifrut.setEstado(Producto.ESTADO_INACTIVO);
        prodDao.insertar(conn, cifrut);
        n++;
        reporte.add(fila("producto", origen, n, "+1 sintético (Cifrut id 12, INACTIVO)"));
    }

    // ==================================================================
    //   2) TRANSACCIONALES
    // ==================================================================
    private static void migrarTurnos(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("turnos.txt")) {
            galax.model.entities.Turno t = galax.model.entities.Turno.desdeLineaCSV(l);
            origen++;
            Turno tu = new Turno();
            tu.setId(t.getId());
            tu.setFechaApertura(t.getFechaApertura());
            tu.setFechaCierre(t.getFechaCierre());
            tu.setIdUsuarioApertura(t.getIdAdminApertura());
            tu.setIdUsuarioCierre(t.getIdAdminCierre() > 0 ? t.getIdAdminCierre() : null);
            tu.setTotalEfectivoCalc(money2(t.getTotalEfectivoCalculado()));
            tu.setTotalDigitalCalc(money2(t.getTotalDigitalCalculado()));
            tu.setTotalEfectivoContado(money2(t.getTotalEfectivoContado()));
            tu.setDiferencia(money2(t.getDiferencia()));
            tu.setNumVentas(t.getNumeroVentas());
            tu.setEstado(t.getEstado());
            tu.setObservaciones(t.getObservaciones() == null || t.getObservaciones().isBlank()
                    ? null : t.getObservaciones());
            turDao.insertar(conn, tu);
            n++;
        }
        reporte.add(fila("turno", origen, n, ""));
    }

    private static void migrarVentas(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("ventas.txt")) {
            galax.model.entities.Venta t = galax.model.entities.Venta.desdeLineaCSV(l);
            origen++;
            Venta v = new Venta();
            v.setId(t.getId());
            v.setFechaHora(t.getFechaHora());
            v.setIdCajero(t.getIdCajero());
            v.setIdTurno(t.getIdTurno() > 0 ? t.getIdTurno() : null);
            v.setIdCliente(t.getIdCliente() > 0 ? t.getIdCliente() : null); // 0/ausente → NULL
            v.setMetodoPago(t.getMetodoPago());
            v.setTotal(money2(t.getTotal()));
            v.setEstado(t.getEstado());
            venDao.insertar(conn, v);
            n++;
        }
        reporte.add(fila("venta", origen, n, ""));
    }

    private static void migrarItemsVenta(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("items_venta.txt")) {
            galax.model.entities.ItemVenta t = galax.model.entities.ItemVenta.desdeLineaCSV(l);
            origen++;
            ItemVenta i = new ItemVenta();
            i.setId(t.getId());
            i.setIdVenta(t.getIdVenta());
            i.setIdProducto(t.getIdProducto());
            i.setNombreProducto(t.getNombreProducto());
            i.setCantidad(t.getCantidad());
            i.setPrecioUnitario(money2(t.getPrecioUnitario()));
            i.setDescuento(money2(t.getDescuento()));
            // id_lote, id_promocion = NULL; idAdminAutoriza del TPS se descarta.
            itemDao.insertar(conn, i);
            n++;
        }
        reporte.add(fila("item_venta", origen, n, "idAdminAutoriza descartado"));
    }

    private static void migrarTickets(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("tickets.txt")) {
            galax.model.entities.Ticket t = galax.model.entities.Ticket.desdeLineaCSV(l);
            origen++;
            Ticket k = new Ticket();
            k.setId(t.getId());
            k.setCorrelativo(t.getCorrelativo());
            k.setIdVenta(t.getIdVenta());
            k.setFechaHora(t.getFechaHora());
            k.setTotalCobrado(money2(t.getTotalCobrado()));
            k.setMontoPagado(money2(t.getMontoPagado()));
            k.setVuelto(money2(t.getVuelto()));
            k.setImpreso(t.fueImpreso());
            tickDao.insertar(conn, k);
            n++;
        }
        reporte.add(fila("ticket", origen, n, ""));
    }

    private static void migrarDevoluciones(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("devoluciones.txt")) {
            galax.model.entities.Devolucion t = galax.model.entities.Devolucion.desdeLineaCSV(l);
            origen++;
            Devolucion d = new Devolucion();
            d.setId(t.getId());
            d.setIdVentaOriginal(t.getIdVentaOriginal());
            d.setCorrelativoTicket(t.getCorrelativoTicket());
            d.setIdProducto(t.getIdProducto());
            d.setNombreProducto(t.getNombreProducto());
            d.setCantidad(t.getCantidad());
            d.setMontoDevolver(money2(t.getMontoDevolver()));
            d.setTipoResolucion(t.getTipoResolucion());
            d.setMotivo(t.getMotivo());
            d.setIdAdmin(t.getIdAdminAutoriza());
            d.setNombreAdmin(t.getNombreAdmin());
            d.setFechaHora(t.getFechaHora());
            devDao.insertar(conn, d);
            n++;
        }
        reporte.add(fila("devolucion", origen, n, ""));
    }

    private static void migrarMovimientosStock(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("stock_mov.txt")) {
            galax.model.entities.MovimientoStock t = galax.model.entities.MovimientoStock.desdeLineaCSV(l);
            origen++;
            MovimientoStock m = new MovimientoStock();
            m.setId(t.getId());
            m.setIdProducto(t.getIdProducto());
            m.setNombreProducto(t.getNombreProducto());
            m.setTipo(t.getTipo());
            m.setStockAnterior(t.getStockAnterior());
            m.setStockNuevo(t.getStockNuevo());
            // precio_compra_unit: sólo tiene sentido en los INGRESO; NULL en el resto.
            m.setPrecioCompraUnit(MovimientoStock.TIPO_INGRESO.equals(t.getTipo())
                    ? money4(t.getPrecioCompraUnit()) : null);
            m.setIdUsuario(t.getIdUsuario());
            m.setNombreUsuario(t.getNombreUsuario());
            m.setFechaHora(t.getFechaHora());
            m.setReferencia(t.getReferencia());
            movDao.insertar(conn, m);
            n++;
        }
        reporte.add(fila("movimiento_stock", origen, n, "incluye 2 mov. de Cifrut id 12"));
    }

    private static void migrarHistorialPrecios(Connection conn) throws SQLException {
        int n = 0, origen = 0;
        for (String l : FileManager.leerLineas("historial_precios.txt")) {
            galax.model.entities.HistorialPrecio t = galax.model.entities.HistorialPrecio.desdeLineaCSV(l);
            origen++;
            BigDecimal pvA = money2(t.getPrecioVentaAnterior());
            BigDecimal pvN = money2(t.getPrecioVentaNuevo());
            BigDecimal pcA = money4(t.getPrecioCompraAnterior());
            BigDecimal pcN = money4(t.getPrecioCompraNuevo());
            // Guarda contra el artefacto 1.0E10: precios de venta DECIMAL(10,2), compra DECIMAL(12,4).
            if (!cabeEnDecimal(pvA, 10, 2) || !cabeEnDecimal(pvN, 10, 2)
                    || !cabeEnDecimal(pcA, 12, 4) || !cabeEnDecimal(pcN, 12, 4)) {
                anomalias.add("historial_precio id " + t.getId() + ": precio fuera de rango "
                        + "(pv_ant=" + pvA + ", pv_nuevo=" + pvN + ") — OMITIDO (artefacto de prueba del TPS).");
                continue;
            }
            HistorialPrecio h = new HistorialPrecio();
            h.setId(t.getId());
            h.setIdProducto(t.getIdProducto());
            h.setNombreProducto(t.getNombreProducto());
            h.setPvAnterior(pvA);
            h.setPvNuevo(pvN);
            h.setPcAnterior(pcA);
            h.setPcNuevo(pcN);
            h.setIdAdmin(t.getIdAdmin());
            h.setNombreAdmin(t.getNombreAdmin());
            h.setFechaHora(t.getFechaHora());
            histDao.insertar(conn, h);
            n++;
        }
        reporte.add(fila("historial_precio", origen, n, (origen - n) + " omitidas por rango"));
    }

    // ==================================================================
    //   3) Reajuste de secuencias SERIAL
    // ==================================================================
    private static void reiniciarSecuencias(Connection conn) throws SQLException {
        String[][] tablas = {
            {"usuario", "id_usuario"}, {"cliente", "id_cliente"}, {"producto", "id_producto"},
            {"turno", "id_turno"}, {"venta", "id_venta"}, {"item_venta", "id_item"},
            {"ticket", "id_ticket"}, {"devolucion", "id_devolucion"},
            {"movimiento_stock", "id_movimiento"}, {"historial_precio", "id_historial"}
        };
        for (String[] tc : tablas) {
            // setval al MAX(id); si la tabla quedó vacía, reiniciar a 1 sin avanzar (is_called=false).
            String sql = "SELECT setval(pg_get_serial_sequence('" + tc[0] + "','" + tc[1] + "'), "
                       + "COALESCE((SELECT MAX(" + tc[1] + ") FROM " + tc[0] + "), 1), "
                       + "(SELECT MAX(" + tc[1] + ") FROM " + tc[0] + ") IS NOT NULL)";
            try (Statement st = conn.createStatement()) { st.execute(sql); }
        }
    }

    // ==================================================================
    //   4) Totales de control
    // ==================================================================
    private static void validarTotalesControl(Connection conn) throws SQLException {
        reporte.add("");
        reporte.add("--- Sumas de control (origen redondeado a 2 dp vs SUM() en BD) ---");
        compararSuma(conn, "venta.total",          sumaTxt("ventas.txt",        Idx.VENTA_TOTAL),       "SELECT COALESCE(SUM(total),0) FROM venta");
        compararSuma(conn, "ticket.total_cobrado", sumaTxt("tickets.txt",       Idx.TICKET_TOTAL),      "SELECT COALESCE(SUM(total_cobrado),0) FROM ticket");
        compararSuma(conn, "devolucion.monto",     sumaTxt("devoluciones.txt",  Idx.DEVOLUCION_MONTO),  "SELECT COALESCE(SUM(monto_devolver),0) FROM devolucion");
    }

    /** Índices de campo (0-based) en cada .txt para las sumas de control. */
    private static final class Idx {
        static final int VENTA_TOTAL = 5;        // ID|fecha|cajero|turno|metodo|TOTAL|estado|cliente
        static final int TICKET_TOTAL = 4;       // ID|correlativo|venta|fecha|TOTAL|pagado|vuelto|impreso
        static final int DEVOLUCION_MONTO = 6;   // ...|cantidad|MONTO|tipo|...
    }

    private static BigDecimal sumaTxt(String archivo, int indice) {
        BigDecimal suma = BigDecimal.ZERO;
        for (String l : FileManager.leerLineas(archivo)) {
            String[] c = FileManager.parsearLinea(l);
            suma = suma.add(money2(Double.parseDouble(c[indice])));
        }
        return suma.setScale(2, RoundingMode.HALF_UP);
    }

    private static void compararSuma(Connection conn, String etiqueta, BigDecimal origen, String sqlSum) throws SQLException {
        BigDecimal bd;
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sqlSum)) {
            rs.next();
            bd = rs.getBigDecimal(1).setScale(2, RoundingMode.HALF_UP);
        }
        String marca = origen.compareTo(bd) == 0 ? "OK " : "≠ DIFERENCIA";
        reporte.add(String.format("  [%s] %-22s origen=%s  BD=%s", marca, etiqueta, origen, bd));
    }

    // ==================================================================
    //   Utilidades
    // ==================================================================
    private static int idCategoria(Map<String, Integer> catMap, String nombre) {
        Integer id = catMap.get(nombre == null ? "" : nombre.trim().toUpperCase());
        if (id == null) throw new IllegalStateException("Categoría no encontrada en la BD: '" + nombre + "'.");
        return id;
    }

    /** double → BigDecimal con escala 2 (DECIMAL(*,2)), redondeo bancario HALF_UP. */
    private static BigDecimal money2(double d) {
        return BigDecimal.valueOf(d).setScale(2, RoundingMode.HALF_UP);
    }

    /** double → BigDecimal con escala 4 (DECIMAL(*,4)). */
    private static BigDecimal money4(double d) {
        return BigDecimal.valueOf(d).setScale(4, RoundingMode.HALF_UP);
    }

    /** ¿El valor cabe en DECIMAL(precision, scale)? (controla overflow de la columna). */
    private static boolean cabeEnDecimal(BigDecimal v, int precision, int scale) {
        BigDecimal s = v.setScale(scale, RoundingMode.HALF_UP);
        int digitosEnteros = s.precision() - s.scale();
        return digitosEnteros <= (precision - scale);
    }

    private static long contar(Connection conn, String sql) throws SQLException {
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        }
    }

    private static String fila(String tabla, int origen, int insertados, String nota) {
        String marca = (origen == insertados || !nota.isEmpty()) ? "OK " : "≠";
        return String.format("  [%s] %-18s origen=%-3d insertados=%-3d %s",
                marca, tabla, origen, insertados, nota.isEmpty() ? "" : "(" + nota + ")");
    }

    private static void imprimirReporte() {
        System.out.println("\n--- Totales de control por tabla (conteos) ---");
        for (String linea : reporte) System.out.println(linea);
        if (!anomalias.isEmpty()) {
            System.out.println("\n--- Anomalías detectadas (filas omitidas) ---");
            for (String a : anomalias) System.out.println("  • " + a);
        }
    }
}

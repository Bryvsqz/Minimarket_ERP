package galax.erp.persistencia.dao;

import galax.erp.dominio.MovimientoStock;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MovimientoStockDAO — acceso a la tabla 'movimiento_stock'.
 * insertar: id explícito (migración).
 * crear: SERIAL (alta desde la app, audit trail de ventas/devoluciones).
 */
public class MovimientoStockDAO extends BaseDAO {

    private static final String COLS =
        "id_movimiento, id_producto, nombre_producto, tipo, stock_anterior, stock_nuevo, " +
        "precio_compra_unit, id_usuario, nombre_usuario, fecha_hora, referencia";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, MovimientoStock m) throws SQLException {
        String sql = "INSERT INTO movimiento_stock (" + COLS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, m.getId());
            llenarPs(ps, m, 2);
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app (SERIAL) ──────────────────────────────────────────
    public void crear(Connection conn, MovimientoStock m) throws SQLException {
        String sql = "INSERT INTO movimiento_stock (id_producto, nombre_producto, tipo, " +
                     "stock_anterior, stock_nuevo, precio_compra_unit, id_usuario, " +
                     "nombre_usuario, referencia) VALUES (?,?,?,?,?,?,?,?,?) RETURNING id_movimiento";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            llenarPs(ps, m, 1);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                m.setId(rs.getInt(1));
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public List<MovimientoStock> listarPorProducto(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM movimiento_stock WHERE id_producto = ? ORDER BY fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                List<MovimientoStock> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /**
     * Movimientos de stock en [desde, hasta) que son ENTRADA (INGRESO) o SALIDA (VENTA),
     * para el gráfico "entradas vs. salidas" del dashboard de inventario. Devuelve la
     * fecha, si es entrada y la cantidad (módulo del delta de stock).
     */
    public List<PuntoMov> movimientosEnRango(Connection conn, LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sql = "SELECT fecha_hora, tipo, (stock_nuevo - stock_anterior) delta "
                   + "FROM movimiento_stock "
                   + "WHERE tipo IN ('INGRESO','VENTA') AND fecha_hora >= ? AND fecha_hora < ? "
                   + "ORDER BY fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                List<PuntoMov> lista = new ArrayList<>();
                while (rs.next()) {
                    boolean entrada = "INGRESO".equals(rs.getString("tipo"));
                    int cantidad = Math.abs(rs.getInt("delta"));
                    lista.add(new PuntoMov(rs.getTimestamp("fecha_hora").toLocalDateTime(), entrada, cantidad));
                }
                return lista;
            }
        }
    }

    /**
     * Suma del delta de stock (stock_nuevo - stock_anterior) por producto para los
     * movimientos con fecha_hora &gt;= {@code desde}. Base de la valorización histórica:
     * el stock a una fecha de corte D = stock_actual − Σ(deltas posteriores a D). Como
     * el audit trail registra TODO cambio de stock, la reconstrucción es exacta.
     */
    public java.util.Map<Integer, Integer> deltaDesde(Connection conn, LocalDateTime desde) throws SQLException {
        String sql = "SELECT id_producto, COALESCE(SUM(stock_nuevo - stock_anterior),0) delta "
                   + "FROM movimiento_stock WHERE fecha_hora >= ? GROUP BY id_producto";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            try (ResultSet rs = ps.executeQuery()) {
                java.util.Map<Integer, Integer> mapa = new java.util.HashMap<>();
                while (rs.next()) mapa.put(rs.getInt("id_producto"), rs.getInt("delta"));
                return mapa;
            }
        }
    }

    /** Punto del gráfico entradas/salidas: fecha, si es entrada (compra) o salida (venta), unidades. */
    public static class PuntoMov {
        public final LocalDateTime fecha;
        public final boolean entrada;
        public final int cantidad;
        public PuntoMov(LocalDateTime fecha, boolean entrada, int cantidad) {
            this.fecha = fecha; this.entrada = entrada; this.cantidad = cantidad;
        }
    }

    // ── Helper interno ──────────────────────────────────────────────────────
    /** Llena el PS desde offset (sin id_movimiento ni fecha_hora automática). */
    private void llenarPs(PreparedStatement ps, MovimientoStock m, int offset) throws SQLException {
        ps.setInt(offset,      m.getIdProducto());
        ps.setString(offset+1, m.getNombreProducto());
        ps.setString(offset+2, m.getTipo());
        ps.setInt(offset+3,    m.getStockAnterior());
        ps.setInt(offset+4,    m.getStockNuevo());
        ps.setBigDecimal(offset+5, m.getPrecioCompraUnit()); // nullable
        ps.setInt(offset+6,    m.getIdUsuario());
        ps.setString(offset+7, m.getNombreUsuario());
        setStringOrNull(ps, offset+8, m.getReferencia());
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private MovimientoStock mapear(ResultSet rs) throws SQLException {
        MovimientoStock m = new MovimientoStock();
        m.setId(rs.getInt("id_movimiento"));
        m.setIdProducto(rs.getInt("id_producto"));
        m.setNombreProducto(rs.getString("nombre_producto"));
        m.setTipo(rs.getString("tipo"));
        m.setStockAnterior(rs.getInt("stock_anterior"));
        m.setStockNuevo(rs.getInt("stock_nuevo"));
        m.setPrecioCompraUnit(rs.getBigDecimal("precio_compra_unit"));
        m.setIdUsuario(rs.getInt("id_usuario"));
        m.setNombreUsuario(rs.getString("nombre_usuario"));
        m.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        m.setReferencia(rs.getString("referencia"));
        return m;
    }
}

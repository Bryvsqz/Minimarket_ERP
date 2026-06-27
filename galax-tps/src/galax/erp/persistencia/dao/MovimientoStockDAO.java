package galax.erp.persistencia.dao;

import galax.erp.dominio.MovimientoStock;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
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

package galax.erp.persistencia.dao;

import galax.erp.dominio.Lote;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * LoteDAO — acceso CRUD a la tabla 'lote' (RF-INV-01).
 * Los lotes son la base del despacho FEFO: el que vence primero sale primero.
 */
public class LoteDAO extends BaseDAO {

    private static final String COLS =
        "id_lote, id_producto, numero_lote, fecha_vencimiento, stock_lote, " +
        "costo_unitario, fecha_ingreso, estado";

    // ── Creación ─────────────────────────────────────────────────────────────

    /** Crea un lote; la BD asigna id_lote (SERIAL) y fecha_ingreso (DEFAULT). */
    public int crearConIdGenerado(Connection conn, Lote l) throws SQLException {
        String sql =
            "INSERT INTO lote (id_producto, numero_lote, fecha_vencimiento, stock_lote, " +
            "costo_unitario, estado) VALUES (?,?,?,?,?,?) RETURNING id_lote";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, l.getIdProducto());
            ps.setString(2, l.getNumeroLote());
            ps.setDate(3, Date.valueOf(l.getFechaVencimiento()));
            ps.setInt(4, l.getStockLote());
            setDecimal(ps, 5, l.getCostoUnitario());
            ps.setString(6, l.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                l.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ─────────────────────────────────────────────────────────────

    public Lote buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM lote WHERE id_lote = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /**
     * Lista los lotes ACTIVOS de un producto ordenados por fecha_vencimiento ASC
     * (orden FEFO: el que vence primero aparece primero en la lista).
     */
    public List<Lote> listarActivosFEFO(Connection conn, int idProducto) throws SQLException {
        List<Lote> lista = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM lote " +
                     "WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0 " +
                     "ORDER BY fecha_vencimiento ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    public List<Lote> listarPorProducto(Connection conn, int idProducto) throws SQLException {
        List<Lote> lista = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM lote WHERE id_producto = ? " +
                     "ORDER BY fecha_vencimiento ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    public List<Lote> listarTodos(Connection conn) throws SQLException {
        List<Lote> lista = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM lote ORDER BY fecha_vencimiento ASC";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) lista.add(mapear(rs));
        }
        return lista;
    }

    /**
     * Lista los lotes activos que vencen dentro de los próximos {@code diasAlerta} días
     * (o ya están vencidos), ordenados por fecha_vencimiento ASC.
     */
    public List<Lote> listarProximosVencer(Connection conn, int diasAlerta) throws SQLException {
        List<Lote> lista = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM lote " +
                     "WHERE estado = 'ACTIVO' AND stock_lote > 0 " +
                     "  AND fecha_vencimiento <= CURRENT_DATE + INTERVAL '1 day' * ? " +
                     "ORDER BY fecha_vencimiento ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, diasAlerta);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    // ── Lecturas FEFO (vendible vs vencido) — base del bloqueo del POS ────────

    /** Suma del stock en lotes ACTIVO con stock (vencidos o no): &gt; 0 indica que el producto usa lotes. */
    public int stockEnLotes(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT COALESCE(SUM(stock_lote),0) FROM lote "
                   + "WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    /** Stock VENDIBLE por FEFO: lotes ACTIVO, con stock y NO vencidos (fecha_vencimiento &gt;= hoy). */
    public int stockVendible(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT COALESCE(SUM(stock_lote),0) FROM lote "
                   + "WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0 "
                   + "AND fecha_vencimiento >= CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    /** Lotes VENDIBLES (ACTIVO, con stock, no vencidos) en orden FEFO: vence primero, sale primero. */
    public List<Lote> listarVendiblesFEFO(Connection conn, int idProducto) throws SQLException {
        List<Lote> lista = new ArrayList<>();
        String sql = "SELECT " + COLS + " FROM lote "
                   + "WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0 "
                   + "AND fecha_vencimiento >= CURRENT_DATE ORDER BY fecha_vencimiento ASC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) lista.add(mapear(rs)); }
        }
        return lista;
    }

    /** Lote vencido más antiguo con stock (para el aviso de bloqueo FEFO), o null. */
    public Lote loteVencidoMasAntiguo(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM lote "
                   + "WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0 "
                   + "AND fecha_vencimiento < CURRENT_DATE ORDER BY fecha_vencimiento ASC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    /** Resumen FEFO para el aviso de bloqueo: stock total en lotes, en vencidos y vendible. */
    public ResumenFEFO resumenFEFO(Connection conn, int idProducto) throws SQLException {
        String sql = "SELECT COALESCE(SUM(stock_lote),0) total, "
                   + "COALESCE(SUM(stock_lote) FILTER (WHERE fecha_vencimiento < CURRENT_DATE),0) vencidos, "
                   + "COALESCE(SUM(stock_lote) FILTER (WHERE fecha_vencimiento >= CURRENT_DATE),0) vendible "
                   + "FROM lote WHERE id_producto = ? AND estado = 'ACTIVO' AND stock_lote > 0";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idProducto);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new ResumenFEFO(rs.getInt("total"), rs.getInt("vencidos"), rs.getInt("vendible"));
            }
        }
    }

    /** Desglose del stock en lotes de un producto (para el aviso de venta bloqueada por FEFO). */
    public static class ResumenFEFO {
        public final int total, enVencidos, vendible;
        public ResumenFEFO(int total, int enVencidos, int vendible) {
            this.total = total; this.enVencidos = enVencidos; this.vendible = vendible;
        }
    }

    // ── Escrituras ───────────────────────────────────────────────────────────

    /**
     * Descuenta {@code cantidad} unidades del lote. Falla si stock_lote < cantidad
     * (garantía atómica igual que ProductoDAO.descontarStock).
     */
    public void descontarStock(Connection conn, int idLote, int cantidad) throws SQLException {
        String sql = "UPDATE lote SET stock_lote = stock_lote - ? " +
                     "WHERE id_lote = ? AND stock_lote >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, idLote);
            ps.setInt(3, cantidad);
            int filas = ps.executeUpdate();
            if (filas == 0)
                throw new SQLException("Stock insuficiente en lote id=" + idLote);
        }
    }

    public void actualizarEstado(Connection conn, int idLote, String estado) throws SQLException {
        String sql = "UPDATE lote SET estado = ? WHERE id_lote = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, estado);
            ps.setInt(2, idLote);
            ps.executeUpdate();
        }
    }

    public void actualizar(Connection conn, Lote l) throws SQLException {
        String sql = "UPDATE lote SET numero_lote = ?, fecha_vencimiento = ?, stock_lote = ?, " +
                     "costo_unitario = ?, estado = ? WHERE id_lote = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, l.getNumeroLote());
            ps.setDate(2, Date.valueOf(l.getFechaVencimiento()));
            ps.setInt(3, l.getStockLote());
            setDecimal(ps, 4, l.getCostoUnitario());
            ps.setString(5, l.getEstado());
            ps.setInt(6, l.getId());
            ps.executeUpdate();
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Lote mapear(ResultSet rs) throws SQLException {
        Lote l = new Lote();
        l.setId(rs.getInt("id_lote"));
        l.setIdProducto(rs.getInt("id_producto"));
        l.setNumeroLote(rs.getString("numero_lote"));
        l.setFechaVencimiento(rs.getDate("fecha_vencimiento").toLocalDate());
        l.setStockLote(rs.getInt("stock_lote"));
        l.setCostoUnitario(rs.getBigDecimal("costo_unitario"));
        Date fi = rs.getDate("fecha_ingreso");
        if (fi != null) l.setFechaIngreso(fi.toLocalDate());
        l.setEstado(rs.getString("estado"));
        return l;
    }
}

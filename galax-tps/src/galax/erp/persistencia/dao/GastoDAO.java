package galax.erp.persistencia.dao;

import galax.erp.dominio.Gasto;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** GastoDAO — gastos operativos (RF-FIN-02). */
public class GastoDAO extends BaseDAO {

    private static final String COLS =
        "id_gasto, categoria, monto, fecha, descripcion, medio_pago, id_usuario, fecha_registro";

    public int crear(Connection conn, Gasto g) throws SQLException {
        String sql = "INSERT INTO gasto (categoria, monto, fecha, descripcion, medio_pago, id_usuario) " +
                     "VALUES (?,?,?,?,?,?) RETURNING id_gasto";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, g.getCategoria());
            setDecimal(ps, 2, g.getMonto());
            setDate(ps, 3, g.getFecha());
            ps.setString(4, g.getDescripcion());
            ps.setString(5, g.getMedioPago());
            ps.setInt(6, g.getIdUsuario());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                g.setId(id);
                return id;
            }
        }
    }

    /** Lista todos los gastos de un período 'YYYY-MM', ordenados más reciente primero. */
    public List<Gasto> listarPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM gasto " +
                     "WHERE TO_CHAR(fecha, 'YYYY-MM') = ? " +
                     "ORDER BY fecha DESC, id_gasto DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            return ejecutarListado(ps);
        }
    }

    /** Suma de gastos por categoría para un período 'YYYY-MM'. */
    public List<Object[]> sumasPorCategoria(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT categoria, COALESCE(SUM(monto), 0) AS total " +
                     "FROM gasto WHERE TO_CHAR(fecha, 'YYYY-MM') = ? " +
                     "GROUP BY categoria";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("categoria"), rs.getBigDecimal("total")});
                return lista;
            }
        }
    }

    /** true si ya existe un gasto de esa categoría con esa descripción exacta
     *  (dedup de los gastos generados automáticamente, p. ej. "Planilla 2026-07"). */
    public boolean existePorDescripcion(Connection conn, String categoria, String descripcion)
            throws SQLException {
        String sql = "SELECT 1 FROM gasto WHERE categoria = ? AND descripcion = ? LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, categoria);
            ps.setString(2, descripcion);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    /** Suma de gastos por medio de pago (EFECTIVO/DIGITAL) para un período 'YYYY-MM'. */
    public List<Object[]> sumasPorMedio(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT medio_pago, COALESCE(SUM(monto), 0) AS total " +
                     "FROM gasto WHERE TO_CHAR(fecha, 'YYYY-MM') = ? " +
                     "GROUP BY medio_pago";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("medio_pago"), rs.getBigDecimal("total")});
                return lista;
            }
        }
    }

    /** Total de gastos del período (todas las categorías). */
    public java.math.BigDecimal totalPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT COALESCE(SUM(monto), 0) FROM gasto WHERE TO_CHAR(fecha, 'YYYY-MM') = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }

    private List<Gasto> ejecutarListado(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            List<Gasto> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    private Gasto mapear(ResultSet rs) throws SQLException {
        Gasto g = new Gasto();
        g.setId(rs.getInt("id_gasto"));
        g.setCategoria(rs.getString("categoria"));
        g.setMonto(rs.getBigDecimal("monto"));
        java.sql.Date f = rs.getDate("fecha");
        if (f != null) g.setFecha(f.toLocalDate());
        g.setDescripcion(rs.getString("descripcion"));
        g.setMedioPago(rs.getString("medio_pago"));
        g.setIdUsuario(rs.getInt("id_usuario"));
        Timestamp ts = rs.getTimestamp("fecha_registro");
        if (ts != null) g.setFechaRegistro(ts.toLocalDateTime());
        return g;
    }
}

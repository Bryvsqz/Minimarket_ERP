package galax.erp.persistencia.dao;

import galax.erp.dominio.MetaVenta;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * MetaVentaDAO — acceso a la tabla 'meta_venta' (RF-VEN-04).
 *
 * El objetivo se fija aquí; el AVANCE se deriva de las ventas reales con
 * {@link #avanceDe}, sumando según el alcance (GLOBAL, por CAJERO o por CATEGORIA)
 * dentro del período 'YYYY-MM' de la meta.
 */
public class MetaVentaDAO extends BaseDAO {

    private static final String COLS =
        "id_meta, periodo, alcance, id_categoria, id_cajero, monto_objetivo, id_gerente, fecha_registro";

    public List<MetaVenta> listar(Connection conn) throws SQLException {
        // Período descendente: las metas vigentes primero, las cerradas debajo.
        String sql = "SELECT " + COLS + " FROM meta_venta ORDER BY periodo DESC, id_meta DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<MetaVenta> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public int crearConIdGenerado(Connection conn, MetaVenta m) throws SQLException {
        String sql = "INSERT INTO meta_venta (periodo, alcance, id_categoria, id_cajero, "
                   + "monto_objetivo, id_gerente) VALUES (?,?,?,?,?,?) RETURNING id_meta";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, m.getPeriodo());
            ps.setString(2, m.getAlcance());
            setIntOrNull(ps, 3, m.getIdCategoria());
            setIntOrNull(ps, 4, m.getIdCajero());
            setDecimal(ps, 5, m.getMontoObjetivo());
            ps.setInt(6, m.getIdGerente());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                m.setId(id);
                return id;
            }
        }
    }

    /**
     * Avance (soles vendidos) imputable a la meta según su alcance, dentro del período.
     * GLOBAL = todas las ventas cobradas del mes; CAJERO = las de ese cajero; CATEGORIA
     * = suma de los subtotales de ítems de productos de esa categoría.
     */
    public BigDecimal avanceDe(Connection conn, MetaVenta m) throws SQLException {
        String sql;
        if (MetaVenta.CATEGORIA.equals(m.getAlcance())) {
            sql = "SELECT COALESCE(SUM(iv.cantidad * iv.precio_unitario * (1 - iv.descuento/100)),0) "
                + "FROM item_venta iv JOIN venta v ON v.id_venta = iv.id_venta "
                + "JOIN producto p ON p.id_producto = iv.id_producto "
                + "WHERE v.estado='COBRADA' AND to_char(v.fecha_hora,'YYYY-MM') = ? "
                + "AND p.id_categoria = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, m.getPeriodo());
                ps.setInt(2, m.getIdCategoria());
                return primerDecimal(ps);
            }
        } else if (MetaVenta.CAJERO.equals(m.getAlcance())) {
            sql = "SELECT COALESCE(SUM(total),0) FROM venta "
                + "WHERE estado='COBRADA' AND to_char(fecha_hora,'YYYY-MM') = ? AND id_cajero = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, m.getPeriodo());
                ps.setInt(2, m.getIdCajero());
                return primerDecimal(ps);
            }
        } else { // GLOBAL
            sql = "SELECT COALESCE(SUM(total),0) FROM venta "
                + "WHERE estado='COBRADA' AND to_char(fecha_hora,'YYYY-MM') = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, m.getPeriodo());
                return primerDecimal(ps);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private BigDecimal primerDecimal(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    private MetaVenta mapear(ResultSet rs) throws SQLException {
        MetaVenta m = new MetaVenta();
        m.setId(rs.getInt("id_meta"));
        m.setPeriodo(rs.getString("periodo"));
        m.setAlcance(rs.getString("alcance"));
        int cat = rs.getInt("id_categoria"); m.setIdCategoria(rs.wasNull() ? null : cat);
        int caj = rs.getInt("id_cajero");    m.setIdCajero(rs.wasNull() ? null : caj);
        m.setMontoObjetivo(rs.getBigDecimal("monto_objetivo"));
        m.setIdGerente(rs.getInt("id_gerente"));
        m.setFechaRegistro(rs.getTimestamp("fecha_registro").toLocalDateTime());
        return m;
    }
}

package galax.erp.persistencia.dao;

import galax.erp.dominio.MovimientoPuntos;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * MovimientoPuntosDAO — acceso a la tabla 'movimiento_puntos' (RF-VEN-01).
 *
 * Es el LIBRO MAYOR de la fidelización: cada cobro asociado a un cliente acumula
 * (ACUMULA) y cada canje en caja descuenta (CANJE). El saldo_puntos del cliente se
 * mantiene en paralelo (ClienteDAO.actualizarPuntos), pero este ledger es la fuente
 * de auditoría y permite recalcular el saldo de forma íntegra.
 */
public class MovimientoPuntosDAO extends BaseDAO {

    private static final String COLS =
        "id_mov_puntos, id_cliente, tipo, puntos, equivalente_soles, id_venta, fecha_hora";

    /** Inserta un movimiento (ACUMULA/CANJE); pensado para correr dentro de la txn del cobro. */
    public int crear(Connection conn, MovimientoPuntos m) throws SQLException {
        String sql = "INSERT INTO movimiento_puntos "
                   + "(id_cliente, tipo, puntos, equivalente_soles, id_venta, fecha_hora) "
                   + "VALUES (?,?,?,?,?,?) RETURNING id_mov_puntos";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, m.getIdCliente());
            ps.setString(2, m.getTipo());
            ps.setInt(3, m.getPuntos());
            setDecimal(ps, 4, m.getEquivalenteSoles());
            setIntOrNull(ps, 5, m.getIdVenta());
            setTimestamp(ps, 6, m.getFechaHora());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                m.setId(id);
                return id;
            }
        }
    }

    /** Movimientos de puntos de una venta (para reconstruir el comprobante al reimprimir). */
    public List<MovimientoPuntos> listarPorVenta(Connection conn, int idVenta) throws SQLException {
        String sql = "SELECT " + COLS + " FROM movimiento_puntos WHERE id_venta = ? ORDER BY id_mov_puntos";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                List<MovimientoPuntos> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Saldo de puntos de un cliente derivado del ledger = Σ ACUMULA − Σ CANJE. */
    public int saldoDe(Connection conn, int idCliente) throws SQLException {
        String sql = "SELECT COALESCE(SUM(CASE WHEN tipo='ACUMULA' THEN puntos ELSE -puntos END),0) "
                   + "FROM movimiento_puntos WHERE id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idCliente);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    /**
     * Backfill IDEMPOTENTE de la fidelización sobre las ventas históricas (one-shot):
     *   1) crea un ACUMULA por cada venta COBRADA con cliente que aún no lo tenga,
     *      con puntos = floor(total * tasa) y la fecha de la venta;
     *   2) recalcula saldo_puntos de TODOS los clientes desde el ledger.
     * Devuelve cuántos movimientos ACUMULA se crearon. Re-ejecutarlo no duplica nada.
     */
    public int backfillHistorico(Connection conn, BigDecimal tasa) throws SQLException {
        int creados;
        String insert =
            "INSERT INTO movimiento_puntos (id_cliente, tipo, puntos, equivalente_soles, id_venta, fecha_hora) "
          + "SELECT v.id_cliente, 'ACUMULA', FLOOR(v.total * ?)::int, 0, v.id_venta, v.fecha_hora "
          + "FROM venta v "
          + "WHERE v.estado='COBRADA' AND v.id_cliente IS NOT NULL "
          + "  AND FLOOR(v.total * ?)::int > 0 "
          + "  AND NOT EXISTS (SELECT 1 FROM movimiento_puntos mp "
          + "                  WHERE mp.id_venta = v.id_venta AND mp.tipo = 'ACUMULA')";
        try (PreparedStatement ps = conn.prepareStatement(insert)) {
            setDecimal(ps, 1, tasa);
            setDecimal(ps, 2, tasa);
            creados = ps.executeUpdate();
        }
        String recalc =
            "UPDATE cliente c SET saldo_puntos = COALESCE((SELECT "
          + "  SUM(CASE WHEN tipo='ACUMULA' THEN puntos ELSE -puntos END) "
          + "  FROM movimiento_puntos mp WHERE mp.id_cliente = c.id_cliente), 0)";
        try (Statement st = conn.createStatement()) { st.executeUpdate(recalc); }
        return creados;
    }

    private MovimientoPuntos mapear(ResultSet rs) throws SQLException {
        MovimientoPuntos m = new MovimientoPuntos();
        m.setId(rs.getInt("id_mov_puntos"));
        m.setIdCliente(rs.getInt("id_cliente"));
        m.setTipo(rs.getString("tipo"));
        m.setPuntos(rs.getInt("puntos"));
        m.setEquivalenteSoles(rs.getBigDecimal("equivalente_soles"));
        int idV = rs.getInt("id_venta"); m.setIdVenta(rs.wasNull() ? null : idV);
        m.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        return m;
    }
}

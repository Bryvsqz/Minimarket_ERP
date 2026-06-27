package galax.erp.persistencia.dao;

import galax.erp.dominio.Turno;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * TurnoDAO — acceso CRUD a la tabla 'turno'.
 */
public class TurnoDAO extends BaseDAO {

    private static final String COLS =
        "id_turno, fecha_apertura, fecha_cierre, id_usuario_apertura, id_usuario_cierre, " +
        "total_efectivo_calc, total_digital_calc, total_efectivo_contado, diferencia, " +
        "num_ventas, estado, observaciones";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Turno t) throws SQLException {
        String sql = "INSERT INTO turno (" + COLS + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.getId());
            setTimestamp(ps, 2, t.getFechaApertura());
            setTimestamp(ps, 3, t.getFechaCierre());
            ps.setInt(4, t.getIdUsuarioApertura());
            setIntOrNull(ps, 5, t.getIdUsuarioCierre());
            setDecimal(ps, 6, t.getTotalEfectivoCalc());
            setDecimal(ps, 7, t.getTotalDigitalCalc());
            ps.setBigDecimal(8, t.getTotalEfectivoContado());
            ps.setBigDecimal(9, t.getDiferencia());
            ps.setInt(10, t.getNumVentas());
            ps.setString(11, t.getEstado());
            setStringOrNull(ps, 12, t.getObservaciones());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    public int crearConIdGenerado(Connection conn, Turno t) throws SQLException {
        String sql = "INSERT INTO turno (id_usuario_apertura, estado) " +
                     "VALUES (?, 'ABIERTO') RETURNING id_turno";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.getIdUsuarioApertura());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                t.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    /** Devuelve el único turno ABIERTO, o null si no hay ninguno. */
    public Turno obtenerAbierto(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM turno WHERE estado = 'ABIERTO' ORDER BY fecha_apertura DESC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? mapear(rs) : null;
        }
    }

    public Turno buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM turno WHERE id_turno = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Turno> listarTodos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM turno ORDER BY fecha_apertura DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Turno> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    // ── Escrituras ──────────────────────────────────────────────────────────
    /** Actualiza el turno al cerrar (cierre, arqueo, diferencia). */
    public void actualizar(Connection conn, Turno t) throws SQLException {
        String sql = "UPDATE turno SET fecha_cierre=?, id_usuario_cierre=?, " +
                     "total_efectivo_calc=?, total_digital_calc=?, " +
                     "total_efectivo_contado=?, diferencia=?, num_ventas=?, " +
                     "estado=?, observaciones=? WHERE id_turno=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setTimestamp(ps, 1, t.getFechaCierre());
            setIntOrNull(ps, 2, t.getIdUsuarioCierre());
            setDecimal(ps, 3, t.getTotalEfectivoCalc());
            setDecimal(ps, 4, t.getTotalDigitalCalc());
            ps.setBigDecimal(5, t.getTotalEfectivoContado());
            ps.setBigDecimal(6, t.getDiferencia());
            ps.setInt(7, t.getNumVentas());
            ps.setString(8, t.getEstado());
            setStringOrNull(ps, 9, t.getObservaciones());
            ps.setInt(10, t.getId());
            ps.executeUpdate();
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Turno mapear(ResultSet rs) throws SQLException {
        Turno t = new Turno();
        t.setId(rs.getInt("id_turno"));
        t.setFechaApertura(rs.getTimestamp("fecha_apertura").toLocalDateTime());
        Timestamp tc = rs.getTimestamp("fecha_cierre");
        t.setFechaCierre(tc != null ? tc.toLocalDateTime() : null);
        t.setIdUsuarioApertura(rs.getInt("id_usuario_apertura"));
        int uc = rs.getInt("id_usuario_cierre"); t.setIdUsuarioCierre(rs.wasNull() ? null : uc);
        t.setTotalEfectivoCalc(rs.getBigDecimal("total_efectivo_calc"));
        t.setTotalDigitalCalc(rs.getBigDecimal("total_digital_calc"));
        t.setTotalEfectivoContado(rs.getBigDecimal("total_efectivo_contado")); // nullable
        t.setDiferencia(rs.getBigDecimal("diferencia")); // nullable
        t.setNumVentas(rs.getInt("num_ventas"));
        t.setEstado(rs.getString("estado"));
        t.setObservaciones(rs.getString("observaciones"));
        return t;
    }
}

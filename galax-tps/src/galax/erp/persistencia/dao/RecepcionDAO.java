package galax.erp.persistencia.dao;

import galax.erp.dominio.Recepcion;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** RecepcionDAO — cabecera de recepción de mercadería contra una OC (RF-COM-03). */
public class RecepcionDAO extends BaseDAO {

    private static final String COLS = "id_recepcion, id_orden, fecha_hora, id_usuario, observacion";

    public Recepcion buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM recepcion WHERE id_recepcion = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public List<Recepcion> listarPorOrden(Connection conn, int idOrden) throws SQLException {
        String sql = "SELECT " + COLS + " FROM recepcion WHERE id_orden = ? ORDER BY fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idOrden);
            try (ResultSet rs = ps.executeQuery()) {
                List<Recepcion> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public List<Recepcion> listarTodas(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM recepcion ORDER BY fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Recepcion> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public int crear(Connection conn, Recepcion r) throws SQLException {
        // COALESCE: respeta una fecha de recepción retroactiva fijada por la vista;
        // si viene null, la asigna la BD (DEFAULT now()).
        String sql = "INSERT INTO recepcion (id_orden, fecha_hora, id_usuario, observacion) " +
                     "VALUES (?, COALESCE(?, now()), ?, ?) RETURNING id_recepcion";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, r.getIdOrden());
            if (r.getFechaHora() != null) ps.setTimestamp(2, Timestamp.valueOf(r.getFechaHora()));
            else ps.setNull(2, Types.TIMESTAMP);
            ps.setInt(3, r.getIdUsuario());
            setStringOrNull(ps, 4, r.getObservacion());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                r.setId(id);
                return id;
            }
        }
    }

    private Recepcion mapear(ResultSet rs) throws SQLException {
        Recepcion r = new Recepcion();
        r.setId(rs.getInt("id_recepcion"));
        r.setIdOrden(rs.getInt("id_orden"));
        Timestamp ts = rs.getTimestamp("fecha_hora");
        if (ts != null) r.setFechaHora(ts.toLocalDateTime());
        r.setIdUsuario(rs.getInt("id_usuario"));
        r.setObservacion(rs.getString("observacion"));
        return r;
    }
}

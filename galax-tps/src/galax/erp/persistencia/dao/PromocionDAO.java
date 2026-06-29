package galax.erp.persistencia.dao;

import galax.erp.dominio.Promocion;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * PromocionDAO — acceso CRUD a la tabla 'promocion' (RF-VEN-02).
 *
 * El estado se persiste tal cual lo deja el controlador (que lo deriva de las fechas
 * salvo desactivación manual INACTIVA). El ámbito de categoría y los campos de
 * cantidad/porcentaje son nullable según el tipo de promoción.
 */
public class PromocionDAO extends BaseDAO {

    private static final String COLS =
        "id_promocion, nombre, tipo, id_categoria, cantidad_min, cantidad_paga, "
      + "porcentaje, fecha_inicio, fecha_fin, estado";

    public List<Promocion> listar(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM promocion ORDER BY fecha_inicio DESC, id_promocion DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Promocion> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public Promocion buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM promocion WHERE id_promocion = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public int crearConIdGenerado(Connection conn, Promocion p) throws SQLException {
        String sql = "INSERT INTO promocion (nombre, tipo, id_categoria, cantidad_min, "
                   + "cantidad_paga, porcentaje, fecha_inicio, fecha_fin, estado) "
                   + "VALUES (?,?,?,?,?,?,?,?,?) RETURNING id_promocion";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            llenar(ps, p);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setId(id);
                return id;
            }
        }
    }

    public void actualizar(Connection conn, Promocion p) throws SQLException {
        String sql = "UPDATE promocion SET nombre=?, tipo=?, id_categoria=?, cantidad_min=?, "
                   + "cantidad_paga=?, porcentaje=?, fecha_inicio=?, fecha_fin=?, estado=? "
                   + "WHERE id_promocion=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            llenar(ps, p);
            ps.setInt(10, p.getId());
            ps.executeUpdate();
        }
    }

    /** Cambia solo el estado (activar/desactivar manualmente). */
    public void cambiarEstado(Connection conn, int id, String estado) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE promocion SET estado=? WHERE id_promocion=?")) {
            ps.setString(1, estado);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void llenar(PreparedStatement ps, Promocion p) throws SQLException {
        ps.setString(1, p.getNombre());
        ps.setString(2, p.getTipo());
        setIntOrNull(ps, 3, p.getIdCategoria());
        setIntOrNull(ps, 4, p.getCantidadMin());
        setIntOrNull(ps, 5, p.getCantidadPaga());
        ps.setBigDecimal(6, p.getPorcentaje());   // nullable: setBigDecimal admite null
        setDate(ps, 7, p.getFechaInicio());
        setDate(ps, 8, p.getFechaFin());
        ps.setString(9, p.getEstado());
    }

    private Promocion mapear(ResultSet rs) throws SQLException {
        Promocion p = new Promocion();
        p.setId(rs.getInt("id_promocion"));
        p.setNombre(rs.getString("nombre"));
        p.setTipo(rs.getString("tipo"));
        int cat = rs.getInt("id_categoria"); p.setIdCategoria(rs.wasNull() ? null : cat);
        int cMin = rs.getInt("cantidad_min"); p.setCantidadMin(rs.wasNull() ? null : cMin);
        int cPaga = rs.getInt("cantidad_paga"); p.setCantidadPaga(rs.wasNull() ? null : cPaga);
        p.setPorcentaje(rs.getBigDecimal("porcentaje"));
        p.setFechaInicio(rs.getDate("fecha_inicio").toLocalDate());
        p.setFechaFin(rs.getDate("fecha_fin").toLocalDate());
        p.setEstado(rs.getString("estado"));
        return p;
    }
}

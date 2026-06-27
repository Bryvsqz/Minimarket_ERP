package galax.erp.persistencia.dao;

import galax.erp.dominio.Categoria;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CategoriaDAO — acceso CRUD a la tabla 'categoria'.
 */
public class CategoriaDAO extends BaseDAO {

    /**
     * Devuelve un mapa NOMBRE_EN_MAYÚSCULAS → id_categoria.
     * Uso exclusivo de la migración (traducir texto libre a FK).
     */
    public Map<String, Integer> mapaNombreAId(Connection conn) throws SQLException {
        Map<String, Integer> mapa = new HashMap<>();
        String sql = "SELECT id_categoria, nombre FROM categoria";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                mapa.put(rs.getString("nombre").toUpperCase(), rs.getInt("id_categoria"));
            }
        }
        return mapa;
    }

    // ── Lecturas ────────────────────────────────────────────────────────────

    public List<Categoria> listar(Connection conn) throws SQLException {
        List<Categoria> lista = new ArrayList<>();
        String sql = "SELECT id_categoria, nombre, estado FROM categoria ORDER BY nombre";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) lista.add(mapear(rs));
        }
        return lista;
    }

    public List<Categoria> listarActivas(Connection conn) throws SQLException {
        List<Categoria> lista = new ArrayList<>();
        String sql = "SELECT id_categoria, nombre, estado FROM categoria WHERE estado = 'ACTIVO' ORDER BY nombre";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) lista.add(mapear(rs));
        }
        return lista;
    }

    public Categoria buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT id_categoria, nombre, estado FROM categoria WHERE id_categoria = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    // ── Escritura ────────────────────────────────────────────────────────────

    /** Crea una categoría nueva; el id lo asigna el SERIAL de la BD. */
    public int crearConIdGenerado(Connection conn, Categoria c) throws SQLException {
        String sql = "INSERT INTO categoria (nombre, estado) VALUES (?, ?) RETURNING id_categoria";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getNombre());
            ps.setString(2, c.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                c.setId(id);
                return id;
            }
        }
    }

    public void actualizar(Connection conn, Categoria c) throws SQLException {
        String sql = "UPDATE categoria SET nombre = ?, estado = ? WHERE id_categoria = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getNombre());
            ps.setString(2, c.getEstado());
            ps.setInt(3, c.getId());
            ps.executeUpdate();
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private Categoria mapear(ResultSet rs) throws SQLException {
        Categoria c = new Categoria();
        c.setId(rs.getInt("id_categoria"));
        c.setNombre(rs.getString("nombre"));
        c.setEstado(rs.getString("estado"));
        return c;
    }
}

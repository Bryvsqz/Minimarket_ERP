package galax.erp.persistencia.dao;

import galax.erp.dominio.Cliente;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ClienteDAO — acceso CRUD a la tabla 'cliente'.
 */
public class ClienteDAO extends BaseDAO {

    private static final String COLS =
        "id_cliente, dni, nombres_apellidos, fecha_registro, saldo_puntos, segmento";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Cliente c) throws SQLException {
        String sql = "INSERT INTO cliente (" + COLS + ") VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getId());
            setStringOrNull(ps, 2, c.getDni());
            ps.setString(3, c.getNombresApellidos());
            setTimestamp(ps, 4, c.getFechaRegistro());
            ps.setInt(5, c.getSaldoPuntos());
            ps.setString(6, c.getSegmento());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    public int crearConIdGenerado(Connection conn, Cliente c) throws SQLException {
        String sql = "INSERT INTO cliente (dni, nombres_apellidos, saldo_puntos, segmento) " +
                     "VALUES (?,?,?,?) RETURNING id_cliente";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setStringOrNull(ps, 1, c.getDni());
            ps.setString(2, c.getNombresApellidos());
            ps.setInt(3, c.getSaldoPuntos());
            ps.setString(4, c.getSegmento());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                c.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Cliente buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Cliente buscarPorDni(Connection conn, String dni) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE dni = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dni.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Cliente> buscarPorNombre(Connection conn, String texto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE nombres_apellidos ILIKE ? ORDER BY nombres_apellidos";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + texto.trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                List<Cliente> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public List<Cliente> listarTodos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente ORDER BY nombres_apellidos";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Cliente> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    // ── Escrituras ──────────────────────────────────────────────────────────
    public void actualizar(Connection conn, Cliente c) throws SQLException {
        String sql = "UPDATE cliente SET dni=?, nombres_apellidos=?, saldo_puntos=?, segmento=? WHERE id_cliente=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setStringOrNull(ps, 1, c.getDni());
            ps.setString(2, c.getNombresApellidos());
            ps.setInt(3, c.getSaldoPuntos());
            ps.setString(4, c.getSegmento());
            ps.setInt(5, c.getId());
            ps.executeUpdate();
        }
    }

    public void actualizarPuntos(Connection conn, int idCliente, int delta) throws SQLException {
        String sql = "UPDATE cliente SET saldo_puntos = GREATEST(0, saldo_puntos + ?) WHERE id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setInt(2, idCliente);
            ps.executeUpdate();
        }
    }

    public int contarTotal(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM cliente");
             ResultSet rs = ps.executeQuery()) {
            rs.next(); return rs.getInt(1);
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Cliente mapear(ResultSet rs) throws SQLException {
        Cliente c = new Cliente();
        c.setId(rs.getInt("id_cliente"));
        c.setDni(rs.getString("dni"));
        c.setNombresApellidos(rs.getString("nombres_apellidos"));
        c.setFechaRegistro(rs.getTimestamp("fecha_registro").toLocalDateTime());
        c.setSaldoPuntos(rs.getInt("saldo_puntos"));
        c.setSegmento(rs.getString("segmento"));
        return c;
    }
}

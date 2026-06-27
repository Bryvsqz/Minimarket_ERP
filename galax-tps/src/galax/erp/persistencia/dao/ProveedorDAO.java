package galax.erp.persistencia.dao;

import galax.erp.dominio.Proveedor;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** ProveedorDAO — CRUD sobre la tabla 'proveedor' (RF-COM-01). */
public class ProveedorDAO extends BaseDAO {

    private static final String COLS =
        "id_proveedor, ruc, razon_social, contacto, telefono, condicion_pago, estado";

    public Proveedor buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM proveedor WHERE id_proveedor = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public Proveedor buscarPorRuc(Connection conn, String ruc) throws SQLException {
        String sql = "SELECT " + COLS + " FROM proveedor WHERE ruc = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, ruc.trim());
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapear(rs) : null; }
        }
    }

    public List<Proveedor> listarActivos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM proveedor WHERE estado = 'ACTIVO' ORDER BY razon_social";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Proveedor> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public List<Proveedor> listarTodos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM proveedor ORDER BY razon_social";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Proveedor> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    public List<Proveedor> buscarPorNombre(Connection conn, String texto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM proveedor WHERE razon_social ILIKE ? ORDER BY razon_social";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + texto.trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                List<Proveedor> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Crea un proveedor nuevo; la BD asigna el id. */
    public int crear(Connection conn, Proveedor p) throws SQLException {
        String sql = "INSERT INTO proveedor (ruc, razon_social, contacto, telefono, condicion_pago, estado) " +
                     "VALUES (?,?,?,?,?,?) RETURNING id_proveedor";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getRuc());
            ps.setString(2, p.getRazonSocial());
            setStringOrNull(ps, 3, p.getContacto());
            setStringOrNull(ps, 4, p.getTelefono());
            ps.setString(5, p.getCondicionPago());
            ps.setString(6, p.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setId(id);
                return id;
            }
        }
    }

    /** Actualización completa de datos maestros del proveedor. */
    public void actualizar(Connection conn, Proveedor p) throws SQLException {
        String sql = "UPDATE proveedor SET razon_social=?, contacto=?, telefono=?, " +
                     "condicion_pago=?, estado=? WHERE id_proveedor=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getRazonSocial());
            setStringOrNull(ps, 2, p.getContacto());
            setStringOrNull(ps, 3, p.getTelefono());
            ps.setString(4, p.getCondicionPago());
            ps.setString(5, p.getEstado());
            ps.setInt(6, p.getId());
            ps.executeUpdate();
        }
    }

    private Proveedor mapear(ResultSet rs) throws SQLException {
        Proveedor p = new Proveedor();
        p.setId(rs.getInt("id_proveedor"));
        p.setRuc(rs.getString("ruc").trim());
        p.setRazonSocial(rs.getString("razon_social"));
        p.setContacto(rs.getString("contacto"));
        p.setTelefono(rs.getString("telefono"));
        p.setCondicionPago(rs.getString("condicion_pago"));
        p.setEstado(rs.getString("estado"));
        return p;
    }
}

package galax.erp.persistencia.dao;

import galax.erp.dominio.Empleado;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** EmpleadoDAO — maestro de empleados (RF-RH-01). */
public class EmpleadoDAO extends BaseDAO {

    private static final String COLS =
        "id_empleado, dni, nombres, apellidos, cargo, tipo_contrato, " +
        "fecha_ingreso, remuneracion_base, estado, id_usuario";

    public int crear(Connection conn, Empleado e) throws SQLException {
        String sql = "INSERT INTO empleado " +
                     "(dni, nombres, apellidos, cargo, tipo_contrato, fecha_ingreso, " +
                     " remuneracion_base, estado, id_usuario) " +
                     "VALUES (?,?,?,?,?,?,?,?,?) RETURNING id_empleado";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, e.getDni());
            ps.setString(2, e.getNombres());
            ps.setString(3, e.getApellidos());
            ps.setString(4, e.getCargo());
            ps.setString(5, e.getTipoContrato());
            setDate(ps, 6, e.getFechaIngreso());
            setDecimal(ps, 7, e.getRemuneracionBase());
            ps.setString(8, e.getEstado());
            if (e.getIdUsuario() != null) ps.setInt(9, e.getIdUsuario());
            else                          ps.setNull(9, Types.INTEGER);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                e.setId(id);
                return id;
            }
        }
    }

    public void actualizar(Connection conn, Empleado e) throws SQLException {
        String sql = "UPDATE empleado SET dni=?, nombres=?, apellidos=?, cargo=?, " +
                     "tipo_contrato=?, fecha_ingreso=?, remuneracion_base=?, " +
                     "estado=?, id_usuario=? WHERE id_empleado=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, e.getDni());
            ps.setString(2, e.getNombres());
            ps.setString(3, e.getApellidos());
            ps.setString(4, e.getCargo());
            ps.setString(5, e.getTipoContrato());
            setDate(ps, 6, e.getFechaIngreso());
            setDecimal(ps, 7, e.getRemuneracionBase());
            ps.setString(8, e.getEstado());
            if (e.getIdUsuario() != null) ps.setInt(9, e.getIdUsuario());
            else                          ps.setNull(9, Types.INTEGER);
            ps.setInt(10, e.getId());
            ps.executeUpdate();
        }
    }

    /** Cambia el estado del empleado (baja lógica = INACTIVO, reactivar = ACTIVO). */
    public void cambiarEstado(Connection conn, int idEmpleado, String estado) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE empleado SET estado=? WHERE id_empleado=?")) {
            ps.setString(1, estado);
            ps.setInt(2, idEmpleado);
            ps.executeUpdate();
        }
    }

    public Empleado buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM empleado WHERE id_empleado=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Empleado buscarPorDni(Connection conn, String dni) throws SQLException {
        String sql = "SELECT " + COLS + " FROM empleado WHERE dni=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dni);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /** Empleado vinculado a una cuenta de usuario (relación 1:0..1), o null si no hay vínculo. */
    public Empleado buscarPorIdUsuario(Connection conn, int idUsuario) throws SQLException {
        String sql = "SELECT " + COLS + " FROM empleado WHERE id_usuario=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idUsuario);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /** Lista todos los empleados activos, ordenados por apellidos. */
    public List<Empleado> listarActivos(Connection conn) throws SQLException {
        return listar(conn,
            "SELECT " + COLS + " FROM empleado WHERE estado='ACTIVO' ORDER BY apellidos, nombres");
    }

    /** Lista todos los empleados (activos e inactivos). */
    public List<Empleado> listarTodos(Connection conn) throws SQLException {
        return listar(conn,
            "SELECT " + COLS + " FROM empleado ORDER BY estado, apellidos, nombres");
    }

    /** Conteo de empleados activos. */
    public int contarActivos(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM empleado WHERE estado='ACTIVO'");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private List<Empleado> listar(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Empleado> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    private Empleado mapear(ResultSet rs) throws SQLException {
        Empleado e = new Empleado();
        e.setId(rs.getInt("id_empleado"));
        e.setDni(rs.getString("dni"));
        e.setNombres(rs.getString("nombres"));
        e.setApellidos(rs.getString("apellidos"));
        e.setCargo(rs.getString("cargo"));
        e.setTipoContrato(rs.getString("tipo_contrato"));
        Date f = rs.getDate("fecha_ingreso");
        if (f != null) e.setFechaIngreso(f.toLocalDate());
        e.setRemuneracionBase(rs.getBigDecimal("remuneracion_base"));
        e.setEstado(rs.getString("estado"));
        int idU = rs.getInt("id_usuario");
        if (!rs.wasNull()) e.setIdUsuario(idU);
        return e;
    }
}

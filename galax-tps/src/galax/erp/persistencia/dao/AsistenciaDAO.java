package galax.erp.persistencia.dao;

import galax.erp.dominio.Asistencia;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** AsistenciaDAO — control de asistencia diaria (RF-RH-02). */
public class AsistenciaDAO extends BaseDAO {

    private static final String COLS =
        "id_asistencia, id_empleado, fecha, hora_entrada, hora_salida, estado";

    /** Registra la asistencia del día para un empleado (INSERT o UPDATE si ya existe). */
    public int registrar(Connection conn, Asistencia a) throws SQLException {
        String sql = "INSERT INTO asistencia (id_empleado, fecha, hora_entrada, hora_salida, estado) " +
                     "VALUES (?,?,?,?,?) " +
                     "ON CONFLICT (id_empleado, fecha) DO UPDATE SET " +
                     "  hora_entrada = EXCLUDED.hora_entrada, " +
                     "  hora_salida  = EXCLUDED.hora_salida, " +
                     "  estado       = EXCLUDED.estado " +
                     "RETURNING id_asistencia";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, a.getIdEmpleado());
            setDate(ps, 2, a.getFecha());
            if (a.getHoraEntrada() != null) ps.setTime(3, Time.valueOf(a.getHoraEntrada()));
            else                            ps.setNull(3, Types.TIME);
            if (a.getHoraSalida() != null)  ps.setTime(4, Time.valueOf(a.getHoraSalida()));
            else                            ps.setNull(4, Types.TIME);
            ps.setString(5, a.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                a.setId(id);
                return id;
            }
        }
    }

    /** Busca el registro de un empleado en una fecha concreta (puede ser null). */
    public Asistencia buscarPorEmpleadoYFecha(Connection conn,
                                              int idEmpleado,
                                              LocalDate fecha) throws SQLException {
        String sql = "SELECT " + COLS + " FROM asistencia WHERE id_empleado=? AND fecha=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            setDate(ps, 2, fecha);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /**
     * Lista todas las asistencias de un período 'YYYY-MM', ordenadas por fecha y empleado.
     * Útil para la vista de control mensual.
     */
    public List<Asistencia> listarPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM asistencia " +
                     "WHERE TO_CHAR(fecha, 'YYYY-MM') = ? " +
                     "ORDER BY fecha, id_empleado";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            return ejecutarListado(ps);
        }
    }

    /** Lista asistencias de un empleado en un período 'YYYY-MM'. */
    public List<Asistencia> listarPorEmpleadoYPeriodo(Connection conn,
                                                       int idEmpleado,
                                                       String periodo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM asistencia " +
                     "WHERE id_empleado=? AND TO_CHAR(fecha, 'YYYY-MM')=? " +
                     "ORDER BY fecha";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            ps.setString(2, periodo);
            return ejecutarListado(ps);
        }
    }

    /**
     * Cuenta días con estado PRESENTE o TARDANZA para un empleado en el período.
     * Se usa al calcular la planilla.
     */
    public int contarDiasAsistidos(Connection conn, int idEmpleado, String periodo) throws SQLException {
        String sql = "SELECT COUNT(*) FROM asistencia " +
                     "WHERE id_empleado=? AND TO_CHAR(fecha,'YYYY-MM')=? " +
                     "AND estado IN ('PRESENTE','TARDANZA')";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            ps.setString(2, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /**
     * Resumen por estado para un período: [{estado, cantidad}].
     * Cubre todos los empleados del período.
     */
    public List<Object[]> resumenPorEstado(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT estado, COUNT(*) AS cnt FROM asistencia " +
                     "WHERE TO_CHAR(fecha,'YYYY-MM')=? GROUP BY estado";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Object[]{rs.getString("estado"), rs.getInt("cnt")});
                return lista;
            }
        }
    }

    /** Porcentaje de asistencia (PRESENTE+TARDANZA / total registros) del período. */
    public int pctAsistenciaPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " +
                     "  COUNT(*) FILTER (WHERE estado IN ('PRESENTE','TARDANZA')) AS asistidos, " +
                     "  COUNT(*) AS total " +
                     "FROM asistencia WHERE TO_CHAR(fecha,'YYYY-MM')=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int total    = rs.getInt("total");
                int asistidos = rs.getInt("asistidos");
                if (total == 0) return 0;
                return (asistidos * 100) / total;
            }
        }
    }

    private List<Asistencia> ejecutarListado(PreparedStatement ps) throws SQLException {
        try (ResultSet rs = ps.executeQuery()) {
            List<Asistencia> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    private Asistencia mapear(ResultSet rs) throws SQLException {
        Asistencia a = new Asistencia();
        a.setId(rs.getInt("id_asistencia"));
        a.setIdEmpleado(rs.getInt("id_empleado"));
        Date f = rs.getDate("fecha");
        if (f != null) a.setFecha(f.toLocalDate());
        Time he = rs.getTime("hora_entrada");
        if (he != null) a.setHoraEntrada(he.toLocalTime());
        Time hs = rs.getTime("hora_salida");
        if (hs != null) a.setHoraSalida(hs.toLocalTime());
        a.setEstado(rs.getString("estado"));
        return a;
    }
}

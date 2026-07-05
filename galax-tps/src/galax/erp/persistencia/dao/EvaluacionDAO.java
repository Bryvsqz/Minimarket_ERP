package galax.erp.persistencia.dao;

import galax.erp.dominio.DetalleEvaluacion;
import galax.erp.dominio.Evaluacion;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** EvaluacionDAO — evaluación de desempeño (RF-RH-04). */
public class EvaluacionDAO extends BaseDAO {

    private static final String COLS_EVAL =
        "id_evaluacion, id_empleado, periodo, puntaje, comentarios, estado, " +
        "id_evaluador, id_gerente_aprueba, fecha_registro, fecha_aprobacion";

    /**
     * Registra la evaluación con todos sus detalles de criterio.
     * El puntaje global = promedio de criterios.
     * Operación transaccional: evaluacion + detalle_evaluacion.
     */
    public int crearConDetalles(Connection conn,
                                Evaluacion eval,
                                List<DetalleEvaluacion> detalles) throws SQLException {
        // Calcular promedio de criterios como puntaje global
        if (!detalles.isEmpty()) {
            double promedio = detalles.stream()
                .mapToInt(DetalleEvaluacion::getPuntaje)
                .average()
                .orElse(3.0);
            eval.setPuntaje(new BigDecimal(promedio).setScale(2, RoundingMode.HALF_UP));
        }

        String sql = "INSERT INTO evaluacion " +
                     "(id_empleado, periodo, puntaje, comentarios, estado, id_evaluador) " +
                     "VALUES (?,?,?,?,?,?) RETURNING id_evaluacion";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, eval.getIdEmpleado());
            ps.setString(2, eval.getPeriodo());
            setDecimal(ps, 3, eval.getPuntaje());
            ps.setString(4, eval.getComentarios());
            ps.setString(5, eval.getEstado());
            ps.setInt(6, eval.getIdEvaluador());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int idEval = rs.getInt(1);
                eval.setId(idEval);

                if (!detalles.isEmpty()) {
                    String sqlDet = "INSERT INTO detalle_evaluacion " +
                                    "(id_evaluacion, criterio, puntaje) VALUES (?,?,?)";
                    try (PreparedStatement psDet = conn.prepareStatement(sqlDet)) {
                        for (DetalleEvaluacion d : detalles) {
                            d.setIdEvaluacion(idEval);
                            psDet.setInt(1, idEval);
                            psDet.setString(2, d.getCriterio());
                            psDet.setInt(3, d.getPuntaje());
                            psDet.addBatch();
                        }
                        psDet.executeBatch();
                    }
                }
                return idEval;
            }
        }
    }

    /** true si el empleado ya tiene una evaluación NO devuelta en ese período
     *  (una DEVUELTA libera el período para un nuevo registro). */
    public boolean existeParaEmpleadoPeriodo(Connection conn, int idEmpleado, String periodo)
            throws SQLException {
        String sql = "SELECT 1 FROM evaluacion " +
                     "WHERE id_empleado = ? AND periodo = ? AND estado <> 'DEVUELTA' LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEmpleado);
            ps.setString(2, periodo);
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    /** El Gerente aprueba la evaluación: fija estado=APROBADA, id_gerente y fecha. */
    public void aprobar(Connection conn, int idEvaluacion, int idGerente) throws SQLException {
        String sql = "UPDATE evaluacion SET estado='APROBADA', " +
                     "id_gerente_aprueba=?, fecha_aprobacion=now() " +
                     "WHERE id_evaluacion=? AND estado='PENDIENTE'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idGerente);
            ps.setInt(2, idEvaluacion);
            ps.executeUpdate();
        }
    }

    /** El Gerente devuelve la evaluación para corrección: estado=DEVUELTA. */
    public void devolver(Connection conn, int idEvaluacion) throws SQLException {
        String sql = "UPDATE evaluacion SET estado='DEVUELTA' " +
                     "WHERE id_evaluacion=? AND estado='PENDIENTE'";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEvaluacion);
            ps.executeUpdate();
        }
    }

    public Evaluacion buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS_EVAL + " FROM evaluacion WHERE id_evaluacion=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapearEval(rs) : null;
            }
        }
    }

    /** Lista todas las evaluaciones de un período, enriquecidas con nombre del empleado. */
    public List<Object[]> listarPorPeriodoConNombre(Connection conn,
                                                     String periodo) throws SQLException {
        String sql = "SELECT ev.id_evaluacion, e.nombres||' '||e.apellidos AS empleado, " +
                     "       e.cargo, ev.periodo, ev.puntaje, ev.estado, ev.fecha_registro " +
                     "FROM evaluacion ev JOIN empleado e ON e.id_empleado=ev.id_empleado " +
                     "WHERE ev.periodo=? ORDER BY ev.fecha_registro DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new Object[]{
                        rs.getInt("id_evaluacion"),
                        rs.getString("empleado"),
                        rs.getString("cargo"),
                        rs.getString("periodo"),
                        rs.getBigDecimal("puntaje"),
                        rs.getString("estado"),
                        rs.getTimestamp("fecha_registro")
                    });
                }
                return lista;
            }
        }
    }

    /** Lista evaluaciones pendientes de aprobación (para bandeja del Gerente). */
    public List<Object[]> listarPendientes(Connection conn) throws SQLException {
        String sql = "SELECT ev.id_evaluacion, e.nombres||' '||e.apellidos AS empleado, " +
                     "       e.cargo, ev.periodo, ev.puntaje, ev.estado, ev.fecha_registro " +
                     "FROM evaluacion ev JOIN empleado e ON e.id_empleado=ev.id_empleado " +
                     "WHERE ev.estado='PENDIENTE' ORDER BY ev.fecha_registro";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Object[]> lista = new ArrayList<>();
            while (rs.next()) {
                lista.add(new Object[]{
                    rs.getInt("id_evaluacion"),
                    rs.getString("empleado"),
                    rs.getString("cargo"),
                    rs.getString("periodo"),
                    rs.getBigDecimal("puntaje"),
                    rs.getString("estado"),
                    rs.getTimestamp("fecha_registro")
                });
            }
            return lista;
        }
    }

    /** Conteo de evaluaciones pendientes. */
    public int contarPendientes(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT COUNT(*) FROM evaluacion WHERE estado='PENDIENTE'");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /** Promedio de puntaje entre evaluaciones APROBADAS (para el KPI del dashboard). */
    public BigDecimal promedioPuntaje(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT AVG(puntaje) FROM evaluacion WHERE estado='APROBADA'");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            BigDecimal v = rs.getBigDecimal(1);
            return v != null ? v.setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        }
    }

    /** Detalles de criterios de una evaluación, en el orden en que se registraron
     *  (= orden de RrhhController.CRITERIOS, el mismo del mockup). */
    public List<DetalleEvaluacion> obtenerDetalles(Connection conn, int idEvaluacion) throws SQLException {
        String sql = "SELECT id_detalle_eval, id_evaluacion, criterio, puntaje " +
                     "FROM detalle_evaluacion WHERE id_evaluacion=? ORDER BY id_detalle_eval";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idEvaluacion);
            try (ResultSet rs = ps.executeQuery()) {
                List<DetalleEvaluacion> lista = new ArrayList<>();
                while (rs.next()) {
                    DetalleEvaluacion d = new DetalleEvaluacion();
                    d.setId(rs.getInt("id_detalle_eval"));
                    d.setIdEvaluacion(rs.getInt("id_evaluacion"));
                    d.setCriterio(rs.getString("criterio"));
                    d.setPuntaje(rs.getInt("puntaje"));
                    lista.add(d);
                }
                return lista;
            }
        }
    }

    private Evaluacion mapearEval(ResultSet rs) throws SQLException {
        Evaluacion ev = new Evaluacion();
        ev.setId(rs.getInt("id_evaluacion"));
        ev.setIdEmpleado(rs.getInt("id_empleado"));
        ev.setPeriodo(rs.getString("periodo"));
        ev.setPuntaje(rs.getBigDecimal("puntaje"));
        ev.setComentarios(rs.getString("comentarios"));
        ev.setEstado(rs.getString("estado"));
        ev.setIdEvaluador(rs.getInt("id_evaluador"));
        int idG = rs.getInt("id_gerente_aprueba");
        if (!rs.wasNull()) ev.setIdGerenteAprueba(idG);
        Timestamp tr = rs.getTimestamp("fecha_registro");
        if (tr != null) ev.setFechaRegistro(tr.toLocalDateTime());
        Timestamp ta = rs.getTimestamp("fecha_aprobacion");
        if (ta != null) ev.setFechaAprobacion(ta.toLocalDateTime());
        return ev;
    }
}

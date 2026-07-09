package galax.erp.persistencia.dao;

import galax.erp.dominio.DetallePlanilla;
import galax.erp.dominio.Planilla;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** PlanillaDAO — gestión de planilla mensual (RF-RH-03). */
public class PlanillaDAO extends BaseDAO {

    // ── Planilla (cabecera) ───────────────────────────────────────────────────

    /**
     * Inserta la cabecera de planilla y todos sus detalles en la misma transacción.
     * El total_neto de la cabecera se recalcula sumando los netos del detalle.
     */
    public int crearConDetalle(Connection conn,
                               Planilla planilla,
                               List<DetallePlanilla> detalles) throws SQLException {
        // 1. Insertar cabecera
        String sqlPlan = "INSERT INTO planilla (periodo, total_neto, estado, id_usuario) " +
                         "VALUES (?,?,?,?) RETURNING id_planilla";
        try (PreparedStatement ps = conn.prepareStatement(sqlPlan)) {
            ps.setString(1, planilla.getPeriodo());
            setDecimal(ps, 2, planilla.getTotalNeto());
            ps.setString(3, planilla.getEstado());
            ps.setInt(4, planilla.getIdUsuario());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int idPlanilla = rs.getInt(1);
                planilla.setId(idPlanilla);

                // 2. Insertar cada línea de detalle
                String sqlDet = "INSERT INTO detalle_planilla " +
                                "(id_planilla, id_empleado, sueldo_base, dias_asistidos, " +
                                " descuentos, adicionales, neto) " +
                                "VALUES (?,?,?,?,?,?,?)";
                try (PreparedStatement psDet = conn.prepareStatement(sqlDet)) {
                    for (DetallePlanilla d : detalles) {
                        d.setIdPlanilla(idPlanilla);
                        psDet.setInt(1, idPlanilla);
                        psDet.setInt(2, d.getIdEmpleado());
                        setDecimal(psDet, 3, d.getSueldoBase());
                        psDet.setInt(4, d.getDiasAsistidos());
                        setDecimal(psDet, 5, d.getDescuentos());
                        setDecimal(psDet, 6, d.getAdicionales());
                        setDecimal(psDet, 7, d.getNeto());
                        psDet.addBatch();
                    }
                    psDet.executeBatch();
                }

                // 3. Actualizar total_neto real (suma de netoS)
                BigDecimal totalNeto = detalles.stream()
                    .map(DetallePlanilla::getNeto)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
                planilla.setTotalNeto(totalNeto);
                try (PreparedStatement psUpd = conn.prepareStatement(
                        "UPDATE planilla SET total_neto=? WHERE id_planilla=?")) {
                    setDecimal(psUpd, 1, totalNeto);
                    psUpd.setInt(2, idPlanilla);
                    psUpd.executeUpdate();
                }

                return idPlanilla;
            }
        }
    }

    public void marcarPagada(Connection conn, int idPlanilla) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE planilla SET estado='PAGADA' WHERE id_planilla=?")) {
            ps.setInt(1, idPlanilla);
            ps.executeUpdate();
        }
    }

    public Planilla buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT id_planilla, periodo, fecha_generacion, total_neto, estado, id_usuario " +
                     "FROM planilla WHERE id_planilla=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapearPlanilla(rs) : null;
            }
        }
    }

    public Planilla buscarPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT id_planilla, periodo, fecha_generacion, total_neto, estado, id_usuario " +
                     "FROM planilla WHERE periodo=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapearPlanilla(rs) : null;
            }
        }
    }

    /** Lista las últimas N planillas, más recientes primero. */
    public List<Planilla> listarRecientes(Connection conn, int limite) throws SQLException {
        String sql = "SELECT id_planilla, periodo, fecha_generacion, total_neto, estado, id_usuario " +
                     "FROM planilla ORDER BY periodo DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<Planilla> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapearPlanilla(rs));
                return lista;
            }
        }
    }

    // ── Detalle planilla ─────────────────────────────────────────────────────

    /** Devuelve los detalles de una planilla enriquecidos con nombre del empleado.
     *  El elemento [7] es id_empleado (para poder ajustar descuentos/adicionales por fila). */
    public List<Object[]> obtenerDetallesConNombre(Connection conn, int idPlanilla) throws SQLException {
        String sql = "SELECT e.nombres, e.apellidos, e.cargo, " +
                     "       dp.sueldo_base, dp.dias_asistidos, dp.descuentos, dp.adicionales, dp.neto, " +
                     "       dp.id_empleado " +
                     "FROM detalle_planilla dp " +
                     "JOIN empleado e ON e.id_empleado = dp.id_empleado " +
                     "WHERE dp.id_planilla=? ORDER BY e.apellidos, e.nombres";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idPlanilla);
            try (ResultSet rs = ps.executeQuery()) {
                List<Object[]> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new Object[]{
                        rs.getString("nombres") + " " + rs.getString("apellidos"),
                        rs.getString("cargo"),
                        rs.getBigDecimal("sueldo_base"),
                        rs.getInt("dias_asistidos"),
                        rs.getBigDecimal("descuentos"),
                        rs.getBigDecimal("adicionales"),
                        rs.getBigDecimal("neto"),
                        rs.getInt("id_empleado")
                    });
                }
                return lista;
            }
        }
    }

    /** Ajusta descuentos/adicionales/neto de un detalle (RF-RH-03 c2). */
    public void actualizarDetalleAjuste(Connection conn, int idDetalle,
            BigDecimal descuentos, BigDecimal adicionales, BigDecimal neto) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE detalle_planilla SET descuentos=?, adicionales=?, neto=? WHERE id_detalle_planilla=?")) {
            setDecimal(ps, 1, descuentos);
            setDecimal(ps, 2, adicionales);
            setDecimal(ps, 3, neto);
            ps.setInt(4, idDetalle);
            ps.executeUpdate();
        }
    }

    /** Recalcula total_neto de la cabecera como la suma de los netos del detalle. */
    public void recalcularTotal(Connection conn, int idPlanilla) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE planilla SET total_neto = " +
                "(SELECT COALESCE(SUM(neto),0) FROM detalle_planilla WHERE id_planilla=?) " +
                "WHERE id_planilla=?")) {
            ps.setInt(1, idPlanilla);
            ps.setInt(2, idPlanilla);
            ps.executeUpdate();
        }
    }

    public List<DetallePlanilla> obtenerDetalles(Connection conn, int idPlanilla) throws SQLException {
        String sql = "SELECT id_detalle_planilla, id_planilla, id_empleado, " +
                     "sueldo_base, dias_asistidos, descuentos, adicionales, neto " +
                     "FROM detalle_planilla WHERE id_planilla=? ORDER BY id_empleado";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idPlanilla);
            try (ResultSet rs = ps.executeQuery()) {
                List<DetallePlanilla> lista = new ArrayList<>();
                while (rs.next()) {
                    DetallePlanilla d = new DetallePlanilla();
                    d.setId(rs.getInt("id_detalle_planilla"));
                    d.setIdPlanilla(rs.getInt("id_planilla"));
                    d.setIdEmpleado(rs.getInt("id_empleado"));
                    d.setSueldoBase(rs.getBigDecimal("sueldo_base"));
                    d.setDiasAsistidos(rs.getInt("dias_asistidos"));
                    d.setDescuentos(rs.getBigDecimal("descuentos"));
                    d.setAdicionales(rs.getBigDecimal("adicionales"));
                    d.setNeto(rs.getBigDecimal("neto"));
                    lista.add(d);
                }
                return lista;
            }
        }
    }

    /** Total neto de la última planilla GENERADA (CALCULADA o PAGADA), para el KPI
     *  del dashboard: el costo comprometido más reciente, sin esperar a que se pague. */
    public BigDecimal totalUltimaPlanilla(Connection conn) throws SQLException {
        String sql = "SELECT total_neto FROM planilla ORDER BY periodo DESC LIMIT 1";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) return rs.getBigDecimal("total_neto");
            return BigDecimal.ZERO;
        }
    }

    /** Costo de la última planilla agrupado por cargo (dona "Planilla por cargo" del dashboard). */
    public List<Object[]> costoPorCargoUltima(Connection conn) throws SQLException {
        String sql = "SELECT e.cargo, SUM(dp.neto) AS costo " +
                     "FROM detalle_planilla dp " +
                     "JOIN empleado e ON e.id_empleado = dp.id_empleado " +
                     "WHERE dp.id_planilla = (SELECT id_planilla FROM planilla ORDER BY periodo DESC LIMIT 1) " +
                     "GROUP BY e.cargo ORDER BY costo DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Object[]> lista = new ArrayList<>();
            while (rs.next()) lista.add(new Object[]{rs.getString("cargo"), rs.getBigDecimal("costo")});
            return lista;
        }
    }

    private Planilla mapearPlanilla(ResultSet rs) throws SQLException {
        Planilla p = new Planilla();
        p.setId(rs.getInt("id_planilla"));
        p.setPeriodo(rs.getString("periodo"));
        Timestamp ts = rs.getTimestamp("fecha_generacion");
        if (ts != null) p.setFechaGeneracion(ts.toLocalDateTime());
        p.setTotalNeto(rs.getBigDecimal("total_neto"));
        p.setEstado(rs.getString("estado"));
        p.setIdUsuario(rs.getInt("id_usuario"));
        return p;
    }
}

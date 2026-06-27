package galax.erp.persistencia.dao;

import galax.erp.dominio.Turno;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * TurnoDAO — acceso a la tabla 'turno'. Inserción con id explícito (migración).
 * Debe cargarse ANTES que las ventas (venta.id_turno es FK a turno).
 */
public class TurnoDAO extends BaseDAO {

    public void insertar(Connection conn, Turno t) throws SQLException {
        String sql = "INSERT INTO turno "
                   + "(id_turno, fecha_apertura, fecha_cierre, id_usuario_apertura, id_usuario_cierre, "
                   + " total_efectivo_calc, total_digital_calc, total_efectivo_contado, diferencia, "
                   + " num_ventas, estado, observaciones) "
                   + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.getId());
            setTimestamp(ps, 2, t.getFechaApertura());
            setTimestamp(ps, 3, t.getFechaCierre());
            ps.setInt(4, t.getIdUsuarioApertura());
            setIntOrNull(ps, 5, t.getIdUsuarioCierre());
            setDecimal(ps, 6, t.getTotalEfectivoCalc());
            setDecimal(ps, 7, t.getTotalDigitalCalc());
            ps.setBigDecimal(8, t.getTotalEfectivoContado());  // nullable
            ps.setBigDecimal(9, t.getDiferencia());            // nullable
            ps.setInt(10, t.getNumVentas());
            ps.setString(11, t.getEstado());
            setStringOrNull(ps, 12, t.getObservaciones());
            ps.executeUpdate();
        }
    }
}

package galax.erp.persistencia.dao;

import galax.erp.dominio.Ticket;
import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/**
 * TicketDAO — acceso a la tabla 'ticket'. Inserción con id explícito (migración).
 */
public class TicketDAO extends BaseDAO {

    public void insertar(Connection conn, Ticket t) throws SQLException {
        String sql = "INSERT INTO ticket "
                   + "(id_ticket, correlativo, id_venta, fecha_hora, total_cobrado, monto_pagado, vuelto, impreso) "
                   + "VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, t.getId());
            ps.setString(2, t.getCorrelativo());
            ps.setInt(3, t.getIdVenta());
            setTimestamp(ps, 4, t.getFechaHora());
            setDecimal(ps, 5, t.getTotalCobrado());
            setDecimal(ps, 6, t.getMontoPagado());
            setDecimal(ps, 7, t.getVuelto());
            ps.setBoolean(8, t.isImpreso());
            ps.executeUpdate();
        }
    }
}

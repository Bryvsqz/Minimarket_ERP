package galax.erp.persistencia.dao;

import galax.erp.dominio.Pago;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** PagoDAO — pagos (totales o parciales) de cuentas por pagar (RF-COM-04). */
public class PagoDAO extends BaseDAO {

    private static final String COLS = "id_pago, id_cxp, monto, metodo, fecha, id_usuario";

    public List<Pago> listarPorCxP(Connection conn, int idCxp) throws SQLException {
        String sql = "SELECT " + COLS + " FROM pago WHERE id_cxp = ? ORDER BY fecha DESC, id_pago DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idCxp);
            try (ResultSet rs = ps.executeQuery()) {
                List<Pago> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public int crear(Connection conn, Pago p) throws SQLException {
        // COALESCE: respeta una fecha de pago fijada por la vista; si viene null,
        // la asigna la BD (DEFAULT CURRENT_DATE).
        String sql = "INSERT INTO pago (id_cxp, monto, metodo, fecha, id_usuario) " +
                     "VALUES (?,?,?,COALESCE(?, CURRENT_DATE),?) RETURNING id_pago";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, p.getIdCxp());
            setDecimal(ps, 2, p.getMonto());
            ps.setString(3, p.getMetodo());
            setDate(ps, 4, p.getFecha());
            ps.setInt(5, p.getIdUsuario());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setId(id);
                return id;
            }
        }
    }

    private Pago mapear(ResultSet rs) throws SQLException {
        Pago p = new Pago();
        p.setId(rs.getInt("id_pago"));
        p.setIdCxp(rs.getInt("id_cxp"));
        p.setMonto(rs.getBigDecimal("monto"));
        p.setMetodo(rs.getString("metodo"));
        java.sql.Date f = rs.getDate("fecha");
        if (f != null) p.setFecha(f.toLocalDate());
        p.setIdUsuario(rs.getInt("id_usuario"));
        return p;
    }
}

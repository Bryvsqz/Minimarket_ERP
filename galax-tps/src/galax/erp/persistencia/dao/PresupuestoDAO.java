package galax.erp.persistencia.dao;

import galax.erp.dominio.Presupuesto;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** PresupuestoDAO — presupuesto por categoría y período (RF-FIN-04). */
public class PresupuestoDAO extends BaseDAO {

    private static final String COLS =
        "id_presupuesto, periodo, categoria, monto, id_gerente";

    /** Lista todos los presupuestos de un período 'YYYY-MM'. */
    public List<Presupuesto> listarPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM presupuesto WHERE periodo = ? ORDER BY categoria";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                List<Presupuesto> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /**
     * Inserta o actualiza el presupuesto de una categoría para un período.
     * La BD tiene UNIQUE (periodo, categoria), usamos ON CONFLICT DO UPDATE.
     */
    public int upsert(Connection conn, Presupuesto p) throws SQLException {
        String sql = "INSERT INTO presupuesto (periodo, categoria, monto, id_gerente) " +
                     "VALUES (?,?,?,?) " +
                     "ON CONFLICT (periodo, categoria) DO UPDATE " +
                     "SET monto = EXCLUDED.monto, id_gerente = EXCLUDED.id_gerente " +
                     "RETURNING id_presupuesto";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getPeriodo());
            ps.setString(2, p.getCategoria());
            setDecimal(ps, 3, p.getMonto());
            ps.setInt(4, p.getIdGerente());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setId(id);
                return id;
            }
        }
    }

    private Presupuesto mapear(ResultSet rs) throws SQLException {
        Presupuesto p = new Presupuesto();
        p.setId(rs.getInt("id_presupuesto"));
        p.setPeriodo(rs.getString("periodo"));
        p.setCategoria(rs.getString("categoria"));
        p.setMonto(rs.getBigDecimal("monto"));
        p.setIdGerente(rs.getInt("id_gerente"));
        return p;
    }
}

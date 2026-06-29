package galax.erp.persistencia.dao;

import galax.erp.dominio.Segmento;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * SegmentoDAO — acceso a la tabla 'segmento' (RF-VEN-03). Solo lectura y
 * actualización de umbrales: los tres segmentos (NUEVO/RECURRENTE/PREFERENTE) son
 * fijos, lo que cambia el Gerente son sus mínimos de compras/monto.
 */
public class SegmentoDAO extends BaseDAO {

    private static final String COLS = "id_segmento, nombre, min_compras, min_monto, orden_prioridad";

    /** Lista los segmentos de mayor a menor prioridad (se evalúan en ese orden). */
    public List<Segmento> listar(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM segmento ORDER BY orden_prioridad DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Segmento> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    /** Actualiza los umbrales (min_compras / min_monto) de un segmento. */
    public void actualizar(Connection conn, Segmento s) throws SQLException {
        String sql = "UPDATE segmento SET min_compras = ?, min_monto = ? WHERE id_segmento = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, s.getMinCompras());
            setDecimal(ps, 2, s.getMinMonto());
            ps.setInt(3, s.getId());
            ps.executeUpdate();
        }
    }

    private Segmento mapear(ResultSet rs) throws SQLException {
        Segmento s = new Segmento();
        s.setId(rs.getInt("id_segmento"));
        s.setNombre(rs.getString("nombre"));
        s.setMinCompras(rs.getInt("min_compras"));
        s.setMinMonto(rs.getBigDecimal("min_monto"));
        s.setOrdenPrioridad(rs.getInt("orden_prioridad"));
        return s;
    }
}

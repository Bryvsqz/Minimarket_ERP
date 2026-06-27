package galax.erp.persistencia.dao;

import galax.erp.dominio.DetalleRecepcion;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** DetalleRecepcionDAO — líneas de una recepción de mercadería. */
public class DetalleRecepcionDAO extends BaseDAO {

    private static final String COLS =
        "id_detalle_recep, id_recepcion, id_producto, id_lote, cantidad_recibida, costo_unitario";

    public List<DetalleRecepcion> listarPorRecepcion(Connection conn, int idRecepcion) throws SQLException {
        String sql = "SELECT " + COLS + " FROM detalle_recepcion WHERE id_recepcion = ? ORDER BY id_detalle_recep";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idRecepcion);
            try (ResultSet rs = ps.executeQuery()) {
                List<DetalleRecepcion> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public int crear(Connection conn, DetalleRecepcion d) throws SQLException {
        String sql = "INSERT INTO detalle_recepcion " +
                     "(id_recepcion, id_producto, id_lote, cantidad_recibida, costo_unitario) " +
                     "VALUES (?,?,?,?,?) RETURNING id_detalle_recep";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, d.getIdRecepcion());
            ps.setInt(2, d.getIdProducto());
            setIntOrNull(ps, 3, d.getIdLote());
            ps.setInt(4, d.getCantidadRecibida());
            setDecimal(ps, 5, d.getCostoUnitario());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                d.setId(id);
                return id;
            }
        }
    }

    private DetalleRecepcion mapear(ResultSet rs) throws SQLException {
        DetalleRecepcion d = new DetalleRecepcion();
        d.setId(rs.getInt("id_detalle_recep"));
        d.setIdRecepcion(rs.getInt("id_recepcion"));
        d.setIdProducto(rs.getInt("id_producto"));
        int idLote = rs.getInt("id_lote");
        if (!rs.wasNull()) d.setIdLote(idLote);
        d.setCantidadRecibida(rs.getInt("cantidad_recibida"));
        d.setCostoUnitario(rs.getBigDecimal("costo_unitario"));
        return d;
    }
}

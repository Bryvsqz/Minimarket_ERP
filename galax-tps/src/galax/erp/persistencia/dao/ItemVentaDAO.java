package galax.erp.persistencia.dao;

import galax.erp.dominio.ItemVenta;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ItemVentaDAO — acceso CRUD a la tabla 'item_venta'.
 * insertar(conn, i) con id explícito: solo migración.
 * crearLote: alta desde la app (SERIAL).
 */
public class ItemVentaDAO extends BaseDAO {

    private static final String COLS =
        "id_item, id_venta, id_producto, id_lote, nombre_producto, " +
        "cantidad, precio_unitario, descuento, id_promocion";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, ItemVenta i) throws SQLException {
        String sql = "INSERT INTO item_venta (" + COLS + ") VALUES (?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, i.getId());
            ps.setInt(2, i.getIdVenta());
            ps.setInt(3, i.getIdProducto());
            setIntOrNull(ps, 4, i.getIdLote());
            ps.setString(5, i.getNombreProducto());
            ps.setInt(6, i.getCantidad());
            setDecimal(ps, 7, i.getPrecioUnitario());
            setDecimal(ps, 8, i.getDescuento());
            setIntOrNull(ps, 9, i.getIdPromocion());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app (SERIAL) ──────────────────────────────────────────
    /** Inserta todos los ítems de la lista en la misma transacción; asigna id a cada uno. */
    public void crearLote(Connection conn, List<ItemVenta> items) throws SQLException {
        String sql = "INSERT INTO item_venta (id_venta, id_producto, id_lote, nombre_producto, " +
                     "cantidad, precio_unitario, descuento, id_promocion) " +
                     "VALUES (?,?,?,?,?,?,?,?) RETURNING id_item";
        for (ItemVenta i : items) {
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, i.getIdVenta());
                ps.setInt(2, i.getIdProducto());
                setIntOrNull(ps, 3, i.getIdLote());
                ps.setString(4, i.getNombreProducto());
                ps.setInt(5, i.getCantidad());
                setDecimal(ps, 6, i.getPrecioUnitario());
                setDecimal(ps, 7, i.getDescuento());
                setIntOrNull(ps, 8, i.getIdPromocion());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    i.setId(rs.getInt(1));
                }
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public List<ItemVenta> listarPorVenta(Connection conn, int idVenta) throws SQLException {
        String sql = "SELECT " + COLS + " FROM item_venta WHERE id_venta = ? ORDER BY id_item";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                List<ItemVenta> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private ItemVenta mapear(ResultSet rs) throws SQLException {
        ItemVenta i = new ItemVenta();
        i.setId(rs.getInt("id_item"));
        i.setIdVenta(rs.getInt("id_venta"));
        i.setIdProducto(rs.getInt("id_producto"));
        int idLote = rs.getInt("id_lote"); i.setIdLote(rs.wasNull() ? null : idLote);
        i.setNombreProducto(rs.getString("nombre_producto"));
        i.setCantidad(rs.getInt("cantidad"));
        i.setPrecioUnitario(rs.getBigDecimal("precio_unitario"));
        i.setDescuento(rs.getBigDecimal("descuento"));
        int idPromo = rs.getInt("id_promocion"); i.setIdPromocion(rs.wasNull() ? null : idPromo);
        return i;
    }
}

package galax.erp.persistencia.dao;

import galax.erp.dominio.ComprobanteElectronico;
import galax.erp.persistencia.BaseDAO;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** ComprobanteElectronicoDAO — acceso a la tabla 'comprobante_electronico' (facturación electrónica). */
public class ComprobanteElectronicoDAO extends BaseDAO {

    private static final String COLS =
        "id_comprobante, id_venta, tipo, serie, numero, total_gravado, total_igv, total, " +
        "estado, modo, hash, enlace_pdf, enlace_xml, mensaje, fecha_emision";

    /** Inserta el comprobante (SERIAL) y devuelve el id asignado. */
    public int crear(Connection conn, ComprobanteElectronico c) throws SQLException {
        String sql = "INSERT INTO comprobante_electronico " +
            "(id_venta, tipo, serie, numero, total_gravado, total_igv, total, estado, modo, " +
            " hash, enlace_pdf, enlace_xml, mensaje) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) " +
            "RETURNING id_comprobante";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getIdVenta());
            ps.setString(2, c.getTipo());
            ps.setString(3, c.getSerie());
            ps.setInt(4, c.getNumero());
            setDecimal(ps, 5, c.getTotalGravado());
            setDecimal(ps, 6, c.getTotalIgv());
            setDecimal(ps, 7, c.getTotal());
            ps.setString(8, c.getEstado());
            ps.setString(9, c.getModo());
            ps.setString(10, c.getHash());
            ps.setString(11, c.getEnlacePdf());
            ps.setString(12, c.getEnlaceXml());
            ps.setString(13, c.getMensaje());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                c.setId(id);
                return id;
            }
        }
    }

    /** Actualiza el resultado del proveedor (estado, hash, enlaces, mensaje) tras emitir. */
    public void actualizarResultado(Connection conn, ComprobanteElectronico c) throws SQLException {
        String sql = "UPDATE comprobante_electronico SET estado=?, modo=?, hash=?, " +
                     "enlace_pdf=?, enlace_xml=?, mensaje=? WHERE id_comprobante=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getEstado());
            ps.setString(2, c.getModo());
            ps.setString(3, c.getHash());
            ps.setString(4, c.getEnlacePdf());
            ps.setString(5, c.getEnlaceXml());
            ps.setString(6, c.getMensaje());
            ps.setInt(7, c.getId());
            ps.executeUpdate();
        }
    }

    public ComprobanteElectronico buscarPorVenta(Connection conn, int idVenta) throws SQLException {
        String sql = "SELECT " + COLS + " FROM comprobante_electronico WHERE id_venta=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idVenta);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /**
     * Lista los comprobantes emitidos en un período contable 'YYYY-MM', recientes
     * primero. Filtra por el mes de fecha_emision; alimenta la pestaña de consulta
     * de Finanzas. Solo lectura (no participa de la transacción de emisión).
     */
    public List<ComprobanteElectronico> listarPorPeriodo(Connection conn, String periodo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM comprobante_electronico " +
                     "WHERE to_char(fecha_emision, 'YYYY-MM') = ? " +
                     "ORDER BY fecha_emision DESC, id_comprobante DESC";
        List<ComprobanteElectronico> lista = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, periodo);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) lista.add(mapear(rs));
            }
        }
        return lista;
    }

    /**
     * Siguiente correlativo de una serie (MAX + 1). Se ejecuta DENTRO de la
     * transacción que inserta el comprobante para no repetir número.
     */
    public int siguienteNumero(Connection conn, String serie) throws SQLException {
        String sql = "SELECT COALESCE(MAX(numero), 0) + 1 FROM comprobante_electronico WHERE serie=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, serie);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private ComprobanteElectronico mapear(ResultSet rs) throws SQLException {
        ComprobanteElectronico c = new ComprobanteElectronico();
        c.setId(rs.getInt("id_comprobante"));
        c.setIdVenta(rs.getInt("id_venta"));
        c.setTipo(rs.getString("tipo"));
        c.setSerie(rs.getString("serie"));
        c.setNumero(rs.getInt("numero"));
        c.setTotalGravado(rs.getBigDecimal("total_gravado"));
        c.setTotalIgv(rs.getBigDecimal("total_igv"));
        c.setTotal(rs.getBigDecimal("total"));
        c.setEstado(rs.getString("estado"));
        c.setModo(rs.getString("modo"));
        c.setHash(rs.getString("hash"));
        c.setEnlacePdf(rs.getString("enlace_pdf"));
        c.setEnlaceXml(rs.getString("enlace_xml"));
        c.setMensaje(rs.getString("mensaje"));
        Timestamp ts = rs.getTimestamp("fecha_emision");
        if (ts != null) c.setFechaEmision(ts.toLocalDateTime());
        return c;
    }
}

package galax.erp.persistencia.dao;

import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** ParametroDAO — lectura de la tabla 'parametro' (configuración clave/valor). */
public class ParametroDAO extends BaseDAO {

    /** Devuelve el valor String de una clave, o null si no existe. */
    public String buscarValor(Connection conn, String clave) throws SQLException {
        String sql = "SELECT valor FROM parametro WHERE clave = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clave);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("valor") : null;
            }
        }
    }

    /** Devuelve el valor como BigDecimal; lanza si no existe. */
    public BigDecimal buscarDecimal(Connection conn, String clave) throws SQLException {
        String val = buscarValor(conn, clave);
        if (val == null) throw new SQLException("Parámetro no encontrado: " + clave);
        return new BigDecimal(val);
    }

    /**
     * Inserta o actualiza el valor de una clave (upsert). Lo usa la configuración de
     * fidelización (RF-VEN-01) para persistir tasa de puntos / equivalencia de canje.
     */
    public void guardar(Connection conn, String clave, String valor) throws SQLException {
        String sql = "INSERT INTO parametro (clave, valor) VALUES (?,?) "
                   + "ON CONFLICT (clave) DO UPDATE SET valor = EXCLUDED.valor";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, clave);
            ps.setString(2, valor);
            ps.executeUpdate();
        }
    }
}

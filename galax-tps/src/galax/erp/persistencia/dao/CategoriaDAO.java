package galax.erp.persistencia.dao;

import galax.erp.persistencia.BaseDAO;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * CategoriaDAO — acceso a la tabla 'categoria'.
 *
 * En la migración solo se necesita resolver el NOMBRE de categoría (texto libre
 * en el TPS) al id_categoria (FK del ERP). Las 8 categorías ya vienen sembradas
 * por sql/esquema.sql, así que aquí únicamente se leen.
 */
public class CategoriaDAO extends BaseDAO {

    /**
     * Devuelve un mapa NOMBRE_EN_MAYÚSCULAS → id_categoria. Permite traducir la
     * categoría textual de cada producto del TPS a su clave foránea en el ERP.
     */
    public Map<String, Integer> mapaNombreAId(Connection conn) throws SQLException {
        Map<String, Integer> mapa = new HashMap<>();
        String sql = "SELECT id_categoria, nombre FROM categoria";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                mapa.put(rs.getString("nombre").toUpperCase(), rs.getInt("id_categoria"));
            }
        }
        return mapa;
    }
}

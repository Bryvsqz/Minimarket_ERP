package galax.erp.persistencia;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * ConnectionManager — punto único de obtención de conexiones JDBC al PostgreSQL
 * del ERP Galax.
 *
 * Los valores por defecto apuntan al contenedor Docker de desarrollo descrito en
 * docker-compose.yml (Postgres 15.3 publicado en localhost:5433). Cualquiera de
 * ellos puede sobreescribirse por variable de entorno sin recompilar, útil para
 * apuntar a otra instancia (otro puerto, un servidor real, CI, etc.):
 *
 *   GALAX_DB_URL   (p. ej. jdbc:postgresql://localhost:5433/galax_erp)
 *   GALAX_DB_USER
 *   GALAX_DB_PASS
 *
 * No hay pool de conexiones: para un minimarket de un solo punto de venta el
 * costo de abrir conexiones puntuales es irrelevante y mantiene el código simple.
 * Cada operación obtiene una conexión, la usa y la cierra (try-with-resources).
 */
public final class ConnectionManager {

    // Valores por defecto = entorno Docker local (ver docker-compose.yml).
    private static final String URL_DEFECTO  = "jdbc:postgresql://localhost:5433/galax_erp";
    private static final String USER_DEFECTO = "galax";
    private static final String PASS_DEFECTO = "galax123";

    private ConnectionManager() { /* utilidad estática, no instanciable */ }

    /** Lee una variable de entorno y, si no existe o está vacía, usa el valor por defecto. */
    private static String desdeEntorno(String clave, String valorDefecto) {
        String v = System.getenv(clave);
        return (v == null || v.isBlank()) ? valorDefecto : v.trim();
    }

    public static String url()     { return desdeEntorno("GALAX_DB_URL",  URL_DEFECTO);  }
    public static String usuario() { return desdeEntorno("GALAX_DB_USER", USER_DEFECTO); }
    private static String clave()  { return desdeEntorno("GALAX_DB_PASS", PASS_DEFECTO); }

    /**
     * Abre una nueva conexión a la base de datos del ERP.
     *
     * El driver org.postgresql.Driver se autorregistra al estar el .jar en el
     * classpath (JDBC 4+), por lo que no hace falta Class.forName. Si el .jar no
     * está, se lanza PersistenciaException con una guía clara.
     *
     * @return conexión lista para usar (el llamador es responsable de cerrarla,
     *         idealmente con try-with-resources).
     */
    public static Connection obtener() {
        try {
            return DriverManager.getConnection(url(), usuario(), clave());
        } catch (SQLException e) {
            throw new PersistenciaException(
                "No se pudo conectar a la base de datos del ERP en " + url() + ". "
                + "Verifica que el contenedor 'galax_erp_db' esté levantado "
                + "(docker compose up -d) y que el driver postgresql-*.jar esté en lib/.",
                e
            );
        }
    }
}

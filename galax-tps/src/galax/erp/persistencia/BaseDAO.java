package galax.erp.persistencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * BaseDAO — utilidades comunes a todos los DAO del ERP.
 *
 * Aporta dos cosas:
 *   1) Un envoltorio transaccional ACID ({@link #enTransaccion}) que abre una
 *      conexión con autoCommit=false, ejecuta el trabajo, hace commit si todo va
 *      bien y rollback ante cualquier excepción. Imprescindible para operaciones
 *      multi-tabla (cobro, recepción de compra) y para la migración completa.
 *   2) Helpers para fijar parámetros nullable / tipados en un PreparedStatement,
 *      evitando la verbosidad repetida de setNull/setObject en cada DAO.
 *
 * Los DAO concretos heredan de esta clase para reutilizar estos helpers.
 */
public abstract class BaseDAO {

    /**
     * Acción a ejecutar dentro de una transacción. Recibe la conexión (con
     * autoCommit ya desactivado) y devuelve un resultado de tipo T.
     */
    @FunctionalInterface
    public interface TrabajoTransaccional<T> {
        T ejecutar(Connection conn) throws SQLException;
    }

    /**
     * Ejecuta el trabajo dado dentro de una única transacción.
     *
     * Garantía ACID: si {@code trabajo} lanza cualquier excepción, se revierte
     * TODO con rollback y no queda nada a medias en la base de datos. Si termina
     * sin error, se confirma con commit.
     *
     * @param trabajo lógica a ejecutar usando la conexión transaccional
     * @return el valor devuelto por el trabajo
     */
    public static <T> T enTransaccion(TrabajoTransaccional<T> trabajo) {
        Connection conn = null;
        try {
            conn = ConnectionManager.obtener();
            conn.setAutoCommit(false);
            T resultado = trabajo.ejecutar(conn);
            conn.commit();
            return resultado;
        } catch (Exception e) {
            // Falla algo: revertir la transacción completa para no dejar datos a medias.
            if (conn != null) {
                try { conn.rollback(); }
                catch (SQLException ex) {
                    throw new PersistenciaException(
                        "Error al revertir la transacción (rollback): " + ex.getMessage(), ex);
                }
            }
            if (e instanceof PersistenciaException) throw (PersistenciaException) e;
            throw new PersistenciaException("Transacción revertida por error: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); }
                catch (SQLException ignored) { /* cierre best-effort */ }
            }
        }
    }

    // ==================================================================
    //   Helpers para fijar parámetros en PreparedStatement
    // ==================================================================

    /** Fija un entero que puede ser NULL (se usa cuando 0/ausente significa "sin valor"). */
    protected static void setIntOrNull(PreparedStatement ps, int indice, Integer valor) throws SQLException {
        if (valor == null) ps.setNull(indice, Types.INTEGER);
        else               ps.setInt(indice, valor);
    }

    /** Fija un BigDecimal (monto). Lanza si es null: los montos del ERP nunca son nulos. */
    protected static void setDecimal(PreparedStatement ps, int indice, BigDecimal valor) throws SQLException {
        ps.setBigDecimal(indice, valor);
    }

    /** Fija un texto que puede ser NULL (campos opcionales como observaciones/motivo). */
    protected static void setStringOrNull(PreparedStatement ps, int indice, String valor) throws SQLException {
        if (valor == null) ps.setNull(indice, Types.VARCHAR);
        else               ps.setString(indice, valor);
    }

    /** Fija un TIMESTAMP a partir de LocalDateTime (NULL si la fecha es null). */
    protected static void setTimestamp(PreparedStatement ps, int indice, LocalDateTime valor) throws SQLException {
        if (valor == null) ps.setNull(indice, Types.TIMESTAMP);
        else               ps.setTimestamp(indice, Timestamp.valueOf(valor));
    }

    /** Fija un DATE a partir de LocalDate (NULL si la fecha es null). */
    protected static void setDate(PreparedStatement ps, int indice, LocalDate valor) throws SQLException {
        if (valor == null) ps.setNull(indice, Types.DATE);
        else               ps.setDate(indice, java.sql.Date.valueOf(valor));
    }
}

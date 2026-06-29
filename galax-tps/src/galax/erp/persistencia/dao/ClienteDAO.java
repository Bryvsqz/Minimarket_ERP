package galax.erp.persistencia.dao;

import galax.erp.dominio.Cliente;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * ClienteDAO — acceso CRUD a la tabla 'cliente'.
 */
public class ClienteDAO extends BaseDAO {

    private static final String COLS =
        "id_cliente, dni, nombres_apellidos, fecha_registro, saldo_puntos, segmento";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Cliente c) throws SQLException {
        String sql = "INSERT INTO cliente (" + COLS + ") VALUES (?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getId());
            setStringOrNull(ps, 2, c.getDni());
            ps.setString(3, c.getNombresApellidos());
            setTimestamp(ps, 4, c.getFechaRegistro());
            ps.setInt(5, c.getSaldoPuntos());
            ps.setString(6, c.getSegmento());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    public int crearConIdGenerado(Connection conn, Cliente c) throws SQLException {
        String sql = "INSERT INTO cliente (dni, nombres_apellidos, saldo_puntos, segmento) " +
                     "VALUES (?,?,?,?) RETURNING id_cliente";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setStringOrNull(ps, 1, c.getDni());
            ps.setString(2, c.getNombresApellidos());
            ps.setInt(3, c.getSaldoPuntos());
            ps.setString(4, c.getSegmento());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                c.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Cliente buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Cliente buscarPorDni(Connection conn, String dni) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE dni = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, dni.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Cliente> buscarPorNombre(Connection conn, String texto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente WHERE nombres_apellidos ILIKE ? ORDER BY nombres_apellidos";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + texto.trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                List<Cliente> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    public List<Cliente> listarTodos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cliente ORDER BY nombres_apellidos";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Cliente> lista = new ArrayList<>();
            while (rs.next()) lista.add(mapear(rs));
            return lista;
        }
    }

    // ── Escrituras ──────────────────────────────────────────────────────────
    public void actualizar(Connection conn, Cliente c) throws SQLException {
        String sql = "UPDATE cliente SET dni=?, nombres_apellidos=?, saldo_puntos=?, segmento=? WHERE id_cliente=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setStringOrNull(ps, 1, c.getDni());
            ps.setString(2, c.getNombresApellidos());
            ps.setInt(3, c.getSaldoPuntos());
            ps.setString(4, c.getSegmento());
            ps.setInt(5, c.getId());
            ps.executeUpdate();
        }
    }

    public void actualizarPuntos(Connection conn, int idCliente, int delta) throws SQLException {
        String sql = "UPDATE cliente SET saldo_puntos = GREATEST(0, saldo_puntos + ?) WHERE id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, delta);
            ps.setInt(2, idCliente);
            ps.executeUpdate();
        }
    }

    public int contarTotal(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM cliente");
             ResultSet rs = ps.executeQuery()) {
            rs.next(); return rs.getInt(1);
        }
    }

    // ── Métricas CRM (derivadas de las ventas) ────────────────────────────────

    /**
     * Lista los clientes con sus métricas CRM derivadas de las ventas cobradas:
     * última compra, total acumulado y número de compras. Alimenta la tabla de la
     * pestaña Clientes (RF-VEN-03) sin duplicar datos en la tabla 'cliente'.
     */
    public List<FilaClienteCRM> listarConMetricas(Connection conn) throws SQLException {
        String sql =
            "SELECT c.id_cliente, c.dni, c.nombres_apellidos, c.fecha_registro, "
          + "       c.saldo_puntos, c.segmento, agg.ult, agg.tot, agg.num "
          + "FROM cliente c "
          + "LEFT JOIN (SELECT id_cliente, MAX(fecha_hora) ult, COALESCE(SUM(total),0) tot, "
          + "                  COUNT(*) num "
          + "           FROM venta WHERE estado='COBRADA' AND id_cliente IS NOT NULL "
          + "           GROUP BY id_cliente) agg ON agg.id_cliente = c.id_cliente "
          + "ORDER BY c.nombres_apellidos";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<FilaClienteCRM> lista = new ArrayList<>();
            while (rs.next()) {
                Timestamp ult = rs.getTimestamp("ult");
                BigDecimal tot = rs.getBigDecimal("tot");
                lista.add(new FilaClienteCRM(mapear(rs),
                    ult == null ? null : ult.toLocalDateTime(),
                    tot == null ? BigDecimal.ZERO : tot,
                    rs.getInt("num")));
            }
            return lista;
        }
    }

    /** Métricas CRM de un solo cliente (para la ficha). */
    public FilaClienteCRM metricasDe(Connection conn, Cliente c) throws SQLException {
        String sql = "SELECT MAX(fecha_hora) ult, COALESCE(SUM(total),0) tot, COUNT(*) num "
                   + "FROM venta WHERE estado='COBRADA' AND id_cliente = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, c.getId());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                Timestamp ult = rs.getTimestamp("ult");
                return new FilaClienteCRM(c,
                    ult == null ? null : ult.toLocalDateTime(),
                    rs.getBigDecimal("tot"), rs.getInt("num"));
            }
        }
    }

    /** Últimas compras del cliente (fecha, ticket, método, monto) para la ficha CRM. */
    public List<CompraReciente> comprasRecientes(Connection conn, int idCliente, int limite) throws SQLException {
        String sql = "SELECT v.fecha_hora, t.correlativo, v.metodo_pago, v.total "
                   + "FROM venta v LEFT JOIN ticket t ON t.id_venta = v.id_venta "
                   + "WHERE v.id_cliente = ? AND v.estado='COBRADA' "
                   + "ORDER BY v.fecha_hora DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idCliente);
            ps.setInt(2, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<CompraReciente> lista = new ArrayList<>();
                while (rs.next()) {
                    lista.add(new CompraReciente(
                        rs.getTimestamp("fecha_hora").toLocalDateTime(),
                        rs.getString("correlativo"),
                        rs.getString("metodo_pago"),
                        rs.getBigDecimal("total")));
                }
                return lista;
            }
        }
    }

    /**
     * Métricas de compra de cada cliente dentro de la ventana de N días (RF-VEN-03):
     * nº de compras y monto acumulado, más su segmento actual, para reclasificar.
     */
    public List<MetricaPeriodo> metricasPeriodo(Connection conn, int dias) throws SQLException {
        String sql =
            "SELECT c.id_cliente, c.segmento, COUNT(v.id_venta) compras, COALESCE(SUM(v.total),0) monto "
          + "FROM cliente c "
          + "LEFT JOIN venta v ON v.id_cliente = c.id_cliente AND v.estado='COBRADA' "
          + "     AND v.fecha_hora >= now() - (? * interval '1 day') "
          + "GROUP BY c.id_cliente, c.segmento";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, dias);
            try (ResultSet rs = ps.executeQuery()) {
                List<MetricaPeriodo> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new MetricaPeriodo(rs.getInt("id_cliente"), rs.getString("segmento"),
                        rs.getInt("compras"), rs.getBigDecimal("monto")));
                return lista;
            }
        }
    }

    /** Reasigna el segmento de un cliente (lo usa el recálculo de segmentación). */
    public void actualizarSegmento(Connection conn, int idCliente, String segmento) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE cliente SET segmento = ? WHERE id_cliente = ?")) {
            ps.setString(1, segmento);
            ps.setInt(2, idCliente);
            ps.executeUpdate();
        }
    }

    /** Clientes registrados dentro de una ventana de fechas (KPI "Clientes nuevos"). */
    public int contarNuevosEnRango(Connection conn, LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sql = "SELECT COUNT(*) FROM cliente WHERE fecha_registro >= ? AND fecha_registro < ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next(); return rs.getInt(1);
            }
        }
    }

    // ── DTOs de lectura ───────────────────────────────────────────────────────

    /** Cliente + métricas CRM derivadas (última compra, total acumulado, nº compras). */
    public static class FilaClienteCRM {
        public final Cliente cliente;
        public final LocalDateTime ultimaCompra; // null si nunca compró
        public final BigDecimal totalAcumulado;  // 0 si nunca compró
        public final int numCompras;
        public FilaClienteCRM(Cliente cliente, LocalDateTime ultimaCompra,
                              BigDecimal totalAcumulado, int numCompras) {
            this.cliente = cliente;
            this.ultimaCompra = ultimaCompra;
            this.totalAcumulado = totalAcumulado;
            this.numCompras = numCompras;
        }
    }

    /** Métricas de un cliente en la ventana de segmentación (compras + monto + segmento actual). */
    public static class MetricaPeriodo {
        public final int idCliente;
        public final String segmentoActual;
        public final int compras;
        public final BigDecimal monto;
        public MetricaPeriodo(int idCliente, String segmentoActual, int compras, BigDecimal monto) {
            this.idCliente = idCliente; this.segmentoActual = segmentoActual;
            this.compras = compras; this.monto = monto;
        }
    }

    /** Una compra del historial de un cliente (para la ficha CRM). */
    public static class CompraReciente {
        public final LocalDateTime fecha;
        public final String correlativo; // puede ser null si la venta no tiene ticket
        public final String metodoPago;
        public final BigDecimal monto;
        public CompraReciente(LocalDateTime fecha, String correlativo,
                              String metodoPago, BigDecimal monto) {
            this.fecha = fecha;
            this.correlativo = correlativo;
            this.metodoPago = metodoPago;
            this.monto = monto;
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Cliente mapear(ResultSet rs) throws SQLException {
        Cliente c = new Cliente();
        c.setId(rs.getInt("id_cliente"));
        c.setDni(rs.getString("dni"));
        c.setNombresApellidos(rs.getString("nombres_apellidos"));
        c.setFechaRegistro(rs.getTimestamp("fecha_registro").toLocalDateTime());
        c.setSaldoPuntos(rs.getInt("saldo_puntos"));
        c.setSegmento(rs.getString("segmento"));
        return c;
    }
}

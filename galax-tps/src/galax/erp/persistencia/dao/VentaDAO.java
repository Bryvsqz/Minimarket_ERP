package galax.erp.persistencia.dao;

import galax.erp.dominio.Venta;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * VentaDAO — acceso CRUD a la tabla 'venta'.
 * insertar(conn, v) con id explícito: solo migración.
 * crearConIdGenerado: alta desde la app (SERIAL, devuelve el id asignado).
 */
public class VentaDAO extends BaseDAO {

    private static final String COLS =
        "id_venta, fecha_hora, id_cajero, id_turno, id_cliente, metodo_pago, total, estado";

    // ── Migración ───────────────────────────────────────────────────────────
    public void insertar(Connection conn, Venta v) throws SQLException {
        String sql = "INSERT INTO venta (" + COLS + ") VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, v.getId());
            setTimestamp(ps, 2, v.getFechaHora());
            ps.setInt(3, v.getIdCajero());
            setIntOrNull(ps, 4, v.getIdTurno());
            setIntOrNull(ps, 5, v.getIdCliente());
            setStringOrNull(ps, 6, v.getMetodoPago());
            setDecimal(ps, 7, v.getTotal());
            ps.setString(8, v.getEstado());
            ps.executeUpdate();
        }
    }

    // ── Alta desde la app ───────────────────────────────────────────────────
    /** Inserta una venta y devuelve el id asignado por el SERIAL. */
    public int crearConIdGenerado(Connection conn, Venta v) throws SQLException {
        String sql = "INSERT INTO venta (fecha_hora, id_cajero, id_turno, id_cliente, " +
                     "metodo_pago, total, estado) VALUES (?,?,?,?,?,?,?) RETURNING id_venta";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            setTimestamp(ps, 1, v.getFechaHora());
            ps.setInt(2, v.getIdCajero());
            setIntOrNull(ps, 3, v.getIdTurno());
            setIntOrNull(ps, 4, v.getIdCliente());
            setStringOrNull(ps, 5, v.getMetodoPago());
            setDecimal(ps, 6, v.getTotal());
            ps.setString(7, v.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                v.setId(id);
                return id;
            }
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Venta buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE id_venta = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public List<Venta> listarPorTurno(Connection conn, int idTurno) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE id_turno = ? ORDER BY fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, idTurno);
            try (ResultSet rs = ps.executeQuery()) {
                List<Venta> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Últimas n ventas cobradas, para el dashboard y el módulo de reportes. */
    public List<Venta> listarRecientes(Connection conn, int limite) throws SQLException {
        String sql = "SELECT " + COLS + " FROM venta WHERE estado = 'COBRADA' " +
                     "ORDER BY fecha_hora DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<Venta> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Total de ventas cobradas del día (para KPI del dashboard). */
    public java.math.BigDecimal totalVentasHoy(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(SUM(total),0) FROM venta " +
                     "WHERE estado='COBRADA' AND fecha_hora::date = CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    /** Número de ventas cobradas del día. */
    public int contarVentasHoy(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM venta WHERE estado='COBRADA' AND fecha_hora::date = CURRENT_DATE";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    // ── Lecturas para el módulo Ventas (pestaña Ventas + dashboard) ───────────

    /**
     * Ventas cobradas desde una fecha, con su comprobante, cliente y cajero, y una
     * etiqueta de tipo: las que tuvieron una devolución/cambio se marcan como tales
     * (join con 'devolucion'). Alimenta la pestaña Ventas (solo lectura).
     */
    public List<FilaVenta> listarDesde(Connection conn, LocalDateTime desde) throws SQLException {
        String sql =
            "SELECT v.id_venta, t.correlativo, v.fecha_hora, c.nombres_apellidos, "
          + "       v.metodo_pago, v.total, u.usuario AS cajero, "
          + "       EXISTS(SELECT 1 FROM devolucion d WHERE d.id_venta_original=v.id_venta "
          + "              AND d.tipo_resolucion='CAMBIO')    AS hay_cambio, "
          + "       EXISTS(SELECT 1 FROM devolucion d WHERE d.id_venta_original=v.id_venta "
          + "              AND d.tipo_resolucion='REEMBOLSO') AS hay_reembolso "
          + "FROM venta v "
          + "LEFT JOIN ticket  t ON t.id_venta   = v.id_venta "
          + "LEFT JOIN cliente c ON c.id_cliente = v.id_cliente "
          + "JOIN      usuario u ON u.id_usuario = v.id_cajero "
          + "WHERE v.estado='COBRADA' AND v.fecha_hora >= ? "
          + "ORDER BY v.fecha_hora DESC";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            try (ResultSet rs = ps.executeQuery()) {
                List<FilaVenta> lista = new ArrayList<>();
                while (rs.next()) {
                    String tipo = rs.getBoolean("hay_cambio") ? "CAMBIO"
                                : rs.getBoolean("hay_reembolso") ? "DEVOLUCION" : "VENTA";
                    lista.add(new FilaVenta(
                        rs.getInt("id_venta"),
                        rs.getString("correlativo"),
                        rs.getTimestamp("fecha_hora").toLocalDateTime(),
                        rs.getString("nombres_apellidos"),
                        rs.getString("metodo_pago"),
                        rs.getBigDecimal("total"),
                        rs.getString("cajero"),
                        tipo));
                }
                return lista;
            }
        }
    }

    /** Puntos (fecha, total) de las ventas cobradas en una ventana, para agrupar en el dashboard. */
    public List<Punto> puntosEnRango(Connection conn, LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sql = "SELECT fecha_hora, total FROM venta "
                   + "WHERE estado='COBRADA' AND fecha_hora >= ? AND fecha_hora < ? ORDER BY fecha_hora";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                List<Punto> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new Punto(rs.getTimestamp("fecha_hora").toLocalDateTime(),
                                        rs.getBigDecimal("total")));
                return lista;
            }
        }
    }

    /** Distribución de ventas por método de pago en el mes en curso (dona del dashboard). */
    public Map<String, Integer> metodosPagoMes(Connection conn) throws SQLException {
        String sql = "SELECT metodo_pago, COUNT(*) n FROM venta "
                   + "WHERE estado='COBRADA' AND metodo_pago IS NOT NULL "
                   + "AND fecha_hora >= date_trunc('month', CURRENT_DATE) "
                   + "GROUP BY metodo_pago";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            Map<String, Integer> mapa = new LinkedHashMap<>();
            while (rs.next()) mapa.put(rs.getString("metodo_pago"), rs.getInt("n"));
            return mapa;
        }
    }

    /** Productos más vendidos (por importe) del mes en curso. */
    public List<TopProducto> topProductosMes(Connection conn, int limite) throws SQLException {
        String sql = "SELECT iv.nombre_producto, "
                   + "       SUM(iv.cantidad * iv.precio_unitario * (1 - iv.descuento/100)) monto "
                   + "FROM item_venta iv JOIN venta v ON v.id_venta = iv.id_venta "
                   + "WHERE v.estado='COBRADA' AND v.fecha_hora >= date_trunc('month', CURRENT_DATE) "
                   + "GROUP BY iv.nombre_producto ORDER BY monto DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<TopProducto> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new TopProducto(rs.getString("nombre_producto"), rs.getBigDecimal("monto")));
                return lista;
            }
        }
    }

    /** Distribución de ventas por método de pago en un rango [desde, hasta). */
    public Map<String, Integer> metodosPagoEnRango(Connection conn, LocalDateTime desde, LocalDateTime hasta) throws SQLException {
        String sql = "SELECT metodo_pago, COUNT(*) n FROM venta "
                   + "WHERE estado='COBRADA' AND metodo_pago IS NOT NULL "
                   + "AND fecha_hora >= ? AND fecha_hora < ? GROUP BY metodo_pago";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            try (ResultSet rs = ps.executeQuery()) {
                Map<String, Integer> mapa = new LinkedHashMap<>();
                while (rs.next()) mapa.put(rs.getString("metodo_pago"), rs.getInt("n"));
                return mapa;
            }
        }
    }

    /** Productos más vendidos (por importe) en un rango [desde, hasta). */
    public List<TopProducto> topProductosEnRango(Connection conn, LocalDateTime desde, LocalDateTime hasta, int limite) throws SQLException {
        String sql = "SELECT iv.nombre_producto, "
                   + "       SUM(iv.cantidad * iv.precio_unitario * (1 - iv.descuento/100)) monto "
                   + "FROM item_venta iv JOIN venta v ON v.id_venta = iv.id_venta "
                   + "WHERE v.estado='COBRADA' AND v.fecha_hora >= ? AND v.fecha_hora < ? "
                   + "GROUP BY iv.nombre_producto ORDER BY monto DESC LIMIT ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            ps.setTimestamp(2, Timestamp.valueOf(hasta));
            ps.setInt(3, limite);
            try (ResultSet rs = ps.executeQuery()) {
                List<TopProducto> lista = new ArrayList<>();
                while (rs.next())
                    lista.add(new TopProducto(rs.getString("nombre_producto"), rs.getBigDecimal("monto")));
                return lista;
            }
        }
    }

    /**
     * Unidades vendidas por producto desde {@code desde} (rotación, base de RF-INV-04).
     * Suma cantidad de item_venta de ventas COBRADAS; clave = id_producto.
     */
    public Map<Integer, Integer> consumoPorProducto(Connection conn, LocalDateTime desde) throws SQLException {
        String sql = "SELECT iv.id_producto, COALESCE(SUM(iv.cantidad),0) qty "
                   + "FROM item_venta iv JOIN venta v ON v.id_venta = iv.id_venta "
                   + "WHERE v.estado='COBRADA' AND v.fecha_hora >= ? "
                   + "GROUP BY iv.id_producto";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(desde));
            try (ResultSet rs = ps.executeQuery()) {
                Map<Integer, Integer> mapa = new java.util.HashMap<>();
                while (rs.next()) mapa.put(rs.getInt("id_producto"), rs.getInt("qty"));
                return mapa;
            }
        }
    }

    // ── DTOs de lectura ───────────────────────────────────────────────────────

    /** Fila de la pestaña Ventas: comprobante + cliente + cajero + etiqueta de tipo. */
    public static class FilaVenta {
        public final int idVenta;
        public final String correlativo;   // null si la venta no emitió ticket
        public final LocalDateTime fechaHora;
        public final String cliente;       // null si venta sin cliente
        public final String metodoPago;
        public final BigDecimal total;
        public final String cajero;
        public final String tipo;          // VENTA | DEVOLUCION | CAMBIO
        public FilaVenta(int idVenta, String correlativo, LocalDateTime fechaHora, String cliente,
                         String metodoPago, BigDecimal total, String cajero, String tipo) {
            this.idVenta = idVenta; this.correlativo = correlativo; this.fechaHora = fechaHora;
            this.cliente = cliente; this.metodoPago = metodoPago; this.total = total;
            this.cajero = cajero; this.tipo = tipo;
        }
    }

    /** Punto temporal (fecha + monto) de una venta, para agrupar en series. */
    public static class Punto {
        public final LocalDateTime fecha;
        public final BigDecimal total;
        public Punto(LocalDateTime fecha, BigDecimal total) { this.fecha = fecha; this.total = total; }
    }

    /** Producto más vendido (nombre + importe acumulado). */
    public static class TopProducto {
        public final String nombre;
        public final BigDecimal monto;
        public TopProducto(String nombre, BigDecimal monto) { this.nombre = nombre; this.monto = monto; }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Venta mapear(ResultSet rs) throws SQLException {
        Venta v = new Venta();
        v.setId(rs.getInt("id_venta"));
        v.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
        v.setIdCajero(rs.getInt("id_cajero"));
        int idTurno = rs.getInt("id_turno"); v.setIdTurno(rs.wasNull() ? null : idTurno);
        int idCliente = rs.getInt("id_cliente"); v.setIdCliente(rs.wasNull() ? null : idCliente);
        v.setMetodoPago(rs.getString("metodo_pago"));
        v.setTotal(rs.getBigDecimal("total"));
        v.setEstado(rs.getString("estado"));
        return v;
    }
}

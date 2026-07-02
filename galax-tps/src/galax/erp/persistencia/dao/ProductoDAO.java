package galax.erp.persistencia.dao;

import galax.erp.dominio.Producto;
import galax.erp.persistencia.BaseDAO;

import java.math.BigDecimal;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * ProductoDAO — acceso CRUD a la tabla 'producto'.
 * El método insertar(conn, p) con id explícito se reserva para la migración.
 * Las operaciones del ERP usan los métodos de lectura y actualizarStock.
 */
public class ProductoDAO extends BaseDAO {

    private static final String COLS =
        "id_producto, codigo_barras, nombre, id_categoria, precio_venta, " +
        "costo_promedio, stock, stock_minimo, es_perecible, estado";

    // ── Migración (id explícito) ────────────────────────────────────────────
    public void insertar(Connection conn, Producto p) throws SQLException {
        String sql = "INSERT INTO producto (" + COLS + ") VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, p.getId());
            ps.setString(2, p.getCodigoBarras());
            ps.setString(3, p.getNombre());
            ps.setInt(4, p.getIdCategoria());
            setDecimal(ps, 5, p.getPrecioVenta());
            setDecimal(ps, 6, p.getCostoPromedio());
            ps.setInt(7, p.getStock());
            ps.setInt(8, p.getStockMinimo());
            ps.setBoolean(9, p.isEsPerecible());
            ps.setString(10, p.getEstado());
            ps.executeUpdate();
        }
    }

    // ── Lecturas ────────────────────────────────────────────────────────────
    public Producto buscarPorId(Connection conn, int id) throws SQLException {
        String sql = "SELECT " + COLS + " FROM producto WHERE id_producto = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    public Producto buscarPorCodigoBarras(Connection conn, String codigo) throws SQLException {
        String sql = "SELECT " + COLS + " FROM producto WHERE codigo_barras = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, codigo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        }
    }

    /** Búsqueda por nombre (ILIKE para insensibilidad a mayúsculas). */
    public List<Producto> buscarPorNombre(Connection conn, String texto) throws SQLException {
        String sql = "SELECT " + COLS + " FROM producto WHERE nombre ILIKE ? ORDER BY nombre";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, "%" + texto.trim() + "%");
            try (ResultSet rs = ps.executeQuery()) {
                List<Producto> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Todos los productos activos, ordenados por nombre. */
    public List<Producto> listarActivos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM producto WHERE estado = 'ACTIVO' ORDER BY nombre";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                List<Producto> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    /** Lista completa (activos e inactivos), para gestión de catálogo. */
    public List<Producto> listarTodos(Connection conn) throws SQLException {
        String sql = "SELECT " + COLS + " FROM producto ORDER BY nombre";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            try (ResultSet rs = ps.executeQuery()) {
                List<Producto> lista = new ArrayList<>();
                while (rs.next()) lista.add(mapear(rs));
                return lista;
            }
        }
    }

    // ── Escrituras ──────────────────────────────────────────────────────────

    /** Crea un producto nuevo desde la app (la BD asigna id_producto con SERIAL). */
    public int crearConIdGenerado(Connection conn, Producto p) throws SQLException {
        String sql =
            "INSERT INTO producto (codigo_barras, nombre, id_categoria, precio_venta, " +
            "costo_promedio, stock, stock_minimo, es_perecible, estado) " +
            "VALUES (?,?,?,?,?,?,?,?,?) RETURNING id_producto";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getCodigoBarras());
            ps.setString(2, p.getNombre());
            ps.setInt(3, p.getIdCategoria());
            setDecimal(ps, 4, p.getPrecioVenta());
            setDecimal(ps, 5, p.getCostoPromedio());
            ps.setInt(6, p.getStock());
            ps.setInt(7, p.getStockMinimo());
            ps.setBoolean(8, p.isEsPerecible());
            ps.setString(9, p.getEstado());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                int id = rs.getInt(1);
                p.setId(id);
                return id;
            }
        }
    }

    /** Descuenta stock. Lanza SQLException si la actualización no afecta ninguna fila. */
    public void descontarStock(Connection conn, int idProducto, int cantidad) throws SQLException {
        String sql = "UPDATE producto SET stock = stock - ? WHERE id_producto = ? AND stock >= ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, idProducto);
            ps.setInt(3, cantidad);
            int filas = ps.executeUpdate();
            if (filas == 0) throw new SQLException(
                "Stock insuficiente o producto no encontrado para id=" + idProducto);
        }
    }

    /** Incrementa stock (devolución CAMBIO, recepción de compra). */
    public void incrementarStock(Connection conn, int idProducto, int cantidad) throws SQLException {
        String sql = "UPDATE producto SET stock = stock + ? WHERE id_producto = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, cantidad);
            ps.setInt(2, idProducto);
            ps.executeUpdate();
        }
    }

    /** Actualización completa de un producto (catálogo). */
    public void actualizar(Connection conn, Producto p) throws SQLException {
        String sql = "UPDATE producto SET codigo_barras=?, nombre=?, id_categoria=?, " +
                     "precio_venta=?, costo_promedio=?, stock=?, stock_minimo=?, " +
                     "es_perecible=?, estado=? WHERE id_producto=?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getCodigoBarras());
            ps.setString(2, p.getNombre());
            ps.setInt(3, p.getIdCategoria());
            setDecimal(ps, 4, p.getPrecioVenta());
            setDecimal(ps, 5, p.getCostoPromedio());
            ps.setInt(6, p.getStock());
            ps.setInt(7, p.getStockMinimo());
            ps.setBoolean(8, p.isEsPerecible());
            ps.setString(9, p.getEstado());
            ps.setInt(10, p.getId());
            ps.executeUpdate();
        }
    }

    // ── Consultas de inventario (valorización y dashboard, RF-INV-02) ─────────

    /** Valor total del inventario activo a costo promedio = Σ(stock × costo_promedio). */
    public BigDecimal valorTotalInventario(Connection conn) throws SQLException {
        String sql = "SELECT COALESCE(SUM(stock * costo_promedio),0) FROM producto WHERE estado='ACTIVO'";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }

    /** Número de productos activos (catálogo vigente). */
    public int contarActivos(Connection conn) throws SQLException {
        String sql = "SELECT COUNT(*) FROM producto WHERE estado='ACTIVO'";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getInt(1);
        }
    }

    /**
     * Valorización del inventario agrupada por categoría (productos, unidades y valor a
     * costo promedio). Solo categorías con productos activos, de mayor a menor valor.
     */
    public List<FilaValorizacion> valorizacionPorCategoria(Connection conn) throws SQLException {
        String sql = "SELECT c.nombre, COUNT(p.id_producto) productos, "
                   + "COALESCE(SUM(p.stock),0) unidades, "
                   + "COALESCE(SUM(p.stock * p.costo_promedio),0) valor "
                   + "FROM categoria c JOIN producto p "
                   + "  ON p.id_categoria = c.id_categoria AND p.estado='ACTIVO' "
                   + "GROUP BY c.id_categoria, c.nombre "
                   + "ORDER BY valor DESC, c.nombre";
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            List<FilaValorizacion> lista = new ArrayList<>();
            while (rs.next())
                lista.add(new FilaValorizacion(rs.getString("nombre"), rs.getInt("productos"),
                    rs.getLong("unidades"), rs.getBigDecimal("valor")));
            return lista;
        }
    }

    /** Fila de la tabla de valorización por categoría (RF-INV-02). */
    public static class FilaValorizacion {
        public final String categoria;
        public final int productos;
        public final long unidades;
        public final BigDecimal valor;
        public FilaValorizacion(String categoria, int productos, long unidades, BigDecimal valor) {
            this.categoria = categoria; this.productos = productos;
            this.unidades = unidades; this.valor = valor;
        }
    }

    // ── Mapeo ───────────────────────────────────────────────────────────────
    private Producto mapear(ResultSet rs) throws SQLException {
        Producto p = new Producto();
        p.setId(rs.getInt("id_producto"));
        p.setCodigoBarras(rs.getString("codigo_barras"));
        p.setNombre(rs.getString("nombre"));
        p.setIdCategoria(rs.getInt("id_categoria"));
        p.setPrecioVenta(rs.getBigDecimal("precio_venta"));
        BigDecimal costo = rs.getBigDecimal("costo_promedio");
        p.setCostoPromedio(costo != null ? costo : BigDecimal.ZERO);
        p.setStock(rs.getInt("stock"));
        p.setStockMinimo(rs.getInt("stock_minimo"));
        p.setEsPerecible(rs.getBoolean("es_perecible"));
        p.setEstado(rs.getString("estado"));
        return p;
    }
}

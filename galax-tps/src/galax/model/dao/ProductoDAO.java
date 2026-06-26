package galax.model.dao;

import galax.model.entities.Producto;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * ProductoDAO - Acceso a datos para la entidad Producto.
 *
 * Lee y escribe en data/productos.txt.
 *
 * Al inicializar carga productos semilla representativos del catálogo
 * real de Galax (según el inventario del documento de Etapa 1), para
 * que el sistema sea operable desde el primer arranque.
 */
public class ProductoDAO {

    public static final String ARCHIVO = "productos.txt";

    /**
     * Inicializa el archivo con productos semilla si está vacío.
     * Productos elegidos para cubrir los escenarios reales mencionados
     * en las historias de usuario (Inca Kola, Agua San Luis, Lays, etc.)
     */
    public static void inicializar() {
        FileManager.asegurarCarpetaDatos();
        List<Producto> productos = listarTodos();
        if (productos.isEmpty()) {
            crearSeed("7750182001234", "Inca Kola 500ml",       "BEBIDAS",    3.00, 2.00, 48, 12);
            crearSeed("7750182005678", "Coca-Cola 500ml",       "BEBIDAS",    2.80, 1.90, 36, 10);
            crearSeed("7750182009012", "Agua San Luis 625ml",   "BEBIDAS",    1.50, 0.90, 24, 12);
            crearSeed("7750182003456", "Papas Lays 43g",        "SNACKS",     2.00, 1.20, 40, 10);
            crearSeed("7750182007890", "Galletas Oreo x12",     "SNACKS",     3.50, 2.00, 30,  8);
            crearSeed("7750182011111", "Arroz Superior 1kg",    "ABARROTES",  5.20, 4.10, 50, 10);
            crearSeed("7750182022222", "Aceite Vegetal 1L",     "ABARROTES",  8.90, 7.20, 25,  8);
            crearSeed("7750182033333", "Atún en aceite 170g",   "ABARROTES",  6.50, 4.80, 18,  6);
            crearSeed("7750182044444", "Leche Gloria 1L",       "LACTEOS",    4.80, 3.60, 20,  8);
            crearSeed("7750182055555", "Chicles Trident",       "SNACKS",     1.00, 0.55, 60, 15);
            crearSeed("7750182066666", "Cerveza Pilsen 650ml",  "LICORES",    7.00, 5.20, 24,  6);
            crearSeed("7750182077777", "Cerveza Cusqueña 330ml","LICORES",    5.50, 3.90, 30,  8);
            crearSeed("7750182088888", "Papel Higiénico x4",    "HIGIENE",    7.90, 5.80, 15,  5);
            crearSeed("7750182099999", "Pasta Dental Colgate",  "HIGIENE",    6.50, 4.40, 12,  4);
            crearSeed("7750182000001", "Cuaderno A4 100h",      "OTROS",      6.00, 4.20, 25,  6);
            System.out.println("[ProductoDAO] Catálogo semilla cargado: 15 productos.");
        }
    }

    /** Helper privado para crear productos semilla. */
    private static void crearSeed(String cod, String nombre, String cat,
                                  double pv, double pc, int stock, int min) {
        Producto p = new Producto();
        p.setId(FileManager.siguienteId(ARCHIVO));
        p.setCodigoBarras(cod);
        p.setNombre(nombre);
        p.setCategoria(cat);
        p.setPrecioVenta(pv);
        p.setPrecioCompra(pc);
        p.setStock(stock);
        p.setStockMinimo(min);
        p.setEstado(Producto.ESTADO_ACTIVO);
        FileManager.agregarLinea(ARCHIVO, p.aLineaCSV());
    }

    /**
     * Retorna todos los productos del catálogo.
     */
    public static List<Producto> listarTodos() {
        List<Producto> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Producto.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[ProductoDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Solo productos activos (excluye los descatalogados).
     */
    public static List<Producto> listarActivos() {
        List<Producto> resultado = new ArrayList<>();
        for (Producto p : listarTodos()) {
            if (p.estaActivo()) resultado.add(p);
        }
        return resultado;
    }

    /**
     * HU-02: búsqueda por código de barras (escaneo).
     * Retorna null si no existe (escenario negativo de HU-02).
     */
    public static Producto buscarPorCodigoBarras(String codigo) {
        if (codigo == null) return null;
        String c = codigo.trim();
        for (Producto p : listarTodos()) {
            if (p.getCodigoBarras().equals(c)) return p;
        }
        return null;
    }

    public static Producto buscarPorId(int id) {
        for (Producto p : listarTodos()) {
            if (p.getId() == id) return p;
        }
        return null;
    }

    /**
     * HU-03: búsqueda manual por nombre (o parte de él).
     * Busca insensible a mayúsculas, retorna todas las coincidencias.
     */
    public static List<Producto> buscarPorNombre(String texto) {
        List<Producto> resultado = new ArrayList<>();
        if (texto == null || texto.trim().isEmpty()) return resultado;
        String filtro = texto.trim().toLowerCase();
        for (Producto p : listarActivos()) {
            if (p.getNombre().toLowerCase().contains(filtro)) {
                resultado.add(p);
            }
        }
        return resultado;
    }

    /**
     * HU-11: lista productos con stock bajo el mínimo configurado.
     */
    public static List<Producto> listarConStockBajo() {
        List<Producto> resultado = new ArrayList<>();
        for (Producto p : listarActivos()) {
            if (p.tieneStockBajo()) resultado.add(p);
        }
        return resultado;
    }

    public static boolean crear(Producto producto) {
        if (producto.getId() == 0) {
            producto.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, producto.aLineaCSV());
    }

    /**
     * Actualiza un producto existente. Crítico para HU-10 (cambio de stock)
     * y HU-13 (cambio de precio). Reescribe el archivo completo.
     */
    public static boolean actualizar(Producto producto) {
        List<Producto> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Producto p : todos) {
            if (p.getId() == producto.getId()) {
                nuevasLineas.add(producto.aLineaCSV());
                encontrado = true;
            } else {
                nuevasLineas.add(p.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }

    /**
     * Elimina permanentemente un producto del catálogo. Los movimientos
     * de stock y ventas históricas que lo referencian se mantienen
     * intactos: usan el ID original como clave histórica.
     */
    public static boolean eliminar(int idProducto) {
        List<Producto> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Producto p : todos) {
            if (p.getId() == idProducto) {
                encontrado = true; // se omite -> efecto eliminar
            } else {
                nuevasLineas.add(p.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }

    /**
     * Retorna la lista de categorías disponibles (el catálogo canónico
     * {@link Producto#CATEGORIAS_VALIDAS} unido con cualquier categoría ya
     * usada por algún producto), ordenadas alfabéticamente. Útil para popular
     * combos de la vista de inventario (HU-12 rediseño).
     */
    public static List<String> listarCategorias() {
        java.util.TreeSet<String> set = new java.util.TreeSet<>();
        // Sembrar con el catálogo canónico de categorías para que SIEMPRE
        // aparezcan todas las disponibles al ingresar/editar un producto,
        // aun si todavía ningún artículo usa alguna de ellas.
        for (String c : Producto.CATEGORIAS_VALIDAS) set.add(c);
        for (Producto p : listarTodos()) {
            if (p.getCategoria() != null && !p.getCategoria().isEmpty()) {
                set.add(p.getCategoria());
            }
        }
        return new ArrayList<>(set);
    }

    /**
     * Busca un producto por nombre exacto (case-insensitive). Útil para
     * detectar si el admin está intentando crear uno que ya existe (HU-12).
     */
    public static Producto buscarPorNombreExacto(String nombre) {
        if (nombre == null) return null;
        String objetivo = nombre.trim().toLowerCase();
        for (Producto p : listarTodos()) {
            if (p.getNombre().toLowerCase().equals(objetivo)) return p;
        }
        return null;
    }
}

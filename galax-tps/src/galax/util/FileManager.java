package galax.util;

import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * FileManager - Utilidad centralizada para la lectura y escritura
 * de archivos planos (.txt) en formato CSV con separador '|'.
 *
 * Usa exclusivamente las clases nativas de Java:
 * FileReader, FileWriter, BufferedReader, BufferedWriter.
 *
 * Esta clase implementa la "Regla del Profesor": no se usa ninguna
 * base de datos SQL, toda la persistencia se hace en archivos planos
 * estructurados como CSV.
 *
 * El separador es '|' (pipe) en lugar de coma para evitar conflictos
 * con nombres de productos que puedan contener comas (ej. "Galletas, Oreo").
 *
 * Cada archivo de datos incluye un bloque de encabezado con comentarios
 * (líneas que comienzan con '#') que describe el propósito del archivo,
 * el significado de cada campo y un ejemplo de registro. Estos encabezados
 * se ignoran al leer datos pero permiten entender el archivo abriendo
 * cualquier editor de texto.
 */
public class FileManager {

    /** Carpeta raíz donde se almacenan todos los archivos de datos. */
    public static final String CARPETA_DATA = "data";

    /** Separador estándar para el formato CSV del sistema. */
    public static final String SEPARADOR = "|";

    /** Expresión regular para split (el pipe debe escaparse). */
    public static final String SEPARADOR_REGEX = "\\|";

    // ====================================================================
    //   Encabezados descriptivos para cada archivo de datos
    //
    //   Cada bloque explica: nombre del archivo, propósito, campos
    //   en orden y un ejemplo de línea real. Esto permite que cualquier
    //   persona (o auditor) entienda el archivo sin documentación adicional.
    // ====================================================================
    private static final Map<String, String[]> ENCABEZADOS = new HashMap<>();
    static {
        ENCABEZADOS.put("productos.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Catálogo de Productos",
            "# ----------------------------------------------------------------",
            "# Propósito : Almacena todos los artículos disponibles para venta.",
            "# Campos    : ID | CodigoBarras | Nombre | Categoria | PrecioVenta",
            "#             | PrecioCompra | Stock | StockMinimo | Estado",
            "# Categorías: ABARROTES, SNACKS, BEBIDAS, LICORES, LÁCTEOS,",
            "#             HIGIENE, LIMPIEZA, OTROS",
            "# Estados   : ACTIVO, INACTIVO",
            "# Ejemplo   : 1|7751360001|Arroz Costeño 1kg|ABARROTES|4.50|2.80|50|10|ACTIVO",
            "# ================================================================"
        });
        ENCABEZADOS.put("ventas.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Registro de Ventas",
            "# ----------------------------------------------------------------",
            "# Propósito : Una línea por cada venta (ticket) procesada.",
            "# Campos    : ID | FechaHora (yyyy-MM-dd HH:mm:ss) | ID_Cajero",
            "#             | ID_Turno | MetodoPago | Total | Estado",
            "# Métodos   : EFECTIVO, YAPE, PLIN",
            "# Estados   : PENDIENTE, COBRADA, ANULADA",
            "# Ejemplo   : 1|2024-06-15 10:30:00|2|1|EFECTIVO|45.50|COBRADA",
            "# ================================================================"
        });
        ENCABEZADOS.put("items_venta.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Líneas de Detalle por Venta",
            "# ----------------------------------------------------------------",
            "# Propósito : Cada línea es un producto incluido en un ticket.",
            "#             Relacionar con ventas.txt por ID_Venta.",
            "# Campos    : ID | ID_Venta | ID_Producto | NombreProducto",
            "#             | Cantidad | PrecioUnitario | Descuento% | ID_AdminAutoriza",
            "# Nota      : NombreProducto es snapshot al momento de la venta.",
            "#             ID_AdminAutoriza = 0 si no hubo descuento aplicado.",
            "# Ejemplo   : 1|1|5|Coca Cola 500ml|2|3.50|0|0",
            "# ================================================================"
        });
        ENCABEZADOS.put("usuarios.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Cuentas de Usuario",
            "# ----------------------------------------------------------------",
            "# Propósito : Usuarios del sistema con su rol y estado de acceso.",
            "# Campos    : ID | NombreUsuario | PasswordHash (SHA-256) | Rol | Estado",
            "# Roles     : ADMINISTRADOR, CAJERO",
            "# Estados   : ACTIVO, INACTIVO",
            "# Seguridad : Las contraseñas se almacenan como hash SHA-256.",
            "#             Nunca almacenar contraseñas en texto plano.",
            "# Ejemplo   : 1|admin|8d969eef6ecad3...|ADMINISTRADOR|ACTIVO",
            "# ================================================================"
        });
        ENCABEZADOS.put("devoluciones.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Registro de Devoluciones (HU-19)",
            "# ----------------------------------------------------------------",
            "# Propósito : Auditoría inmutable de todas las devoluciones.",
            "#             Una devolución no se edita ni elimina; si hubo error",
            "#             se registra una operación correctiva adicional.",
            "# Campos    : ID | ID_VentaOriginal | CorrelativoTicket | ID_Producto",
            "#             | NombreProducto | Cantidad | MontoDevolver",
            "#             | TipoResolucion | Motivo | ID_Admin | NombreAdmin",
            "#             | FechaHora (yyyy-MM-dd HH:mm:ss)",
            "# Tipos     : REEMBOLSO (dinero devuelto), CAMBIO (producto cambiado)",
            "# Ejemplo   : 1|5|T-0005|3|Inca Kola 1.5L|1|4.20|REEMBOLSO|Producto vencido|1|admin|2024-06-15 11:05:00",
            "# ================================================================"
        });
        ENCABEZADOS.put("tickets.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Comprobantes de Pago Emitidos",
            "# ----------------------------------------------------------------",
            "# Propósito : Registro de tickets impresos para reimpresión (HU-20).",
            "# Campos    : ID | ID_Venta | Correlativo | FechaHora (yyyy-MM-dd HH:mm:ss)",
            "# Ejemplo   : 1|3|T-0003|2024-06-15 09:47:00",
            "# ================================================================"
        });
        ENCABEZADOS.put("turnos.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Turnos de Caja (HU-14)",
            "# ----------------------------------------------------------------",
            "# Propósito : Cada turno representa la apertura y cierre de caja",
            "#             de un cajero en un día. Sirve para el cuadre diario.",
            "# Campos    : ID | Fecha (yyyy-MM-dd) | ID_Cajero | HoraApertura",
            "#             | HoraCierre | Estado | MontoApertura | MontoCierre",
            "# Estados   : ABIERTO, CERRADO",
            "# Ejemplo   : 1|2024-06-15|2|08:00|17:00|CERRADO|200.00|950.75",
            "# ================================================================"
        });
        ENCABEZADOS.put("stock_mov.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Movimientos de Stock (Auditoría)",
            "# ----------------------------------------------------------------",
            "# Propósito : Bitácora inmutable de cada cambio de inventario.",
            "#             Incluye ventas, devoluciones e ingresos de mercadería.",
            "# Campos    : ID | ID_Producto | NombreProducto | Tipo | StockAnterior",
            "#             | StockNuevo | PrecioCompraUnit | ID_Usuario | NombreUsuario",
            "#             | Referencia | FechaHora (yyyy-MM-dd HH:mm:ss)",
            "# Tipos     : VENTA, DEVOLUCION, INGRESO, AJUSTE_MANUAL",
            "# Ejemplo   : 1|5|Coca Cola 500ml|VENTA|20|18|0.0|2|cajero01|Ticket T-0001|2024-06-15 10:30:00",
            "# ================================================================"
        });
        ENCABEZADOS.put("clientes.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Registro de Clientes",
            "# ----------------------------------------------------------------",
            "# Propósito : Clientes registrados al momento de completar una venta.",
            "#             El DNI es el identificador único de cada cliente.",
            "# Campos    : ID | DNI (8 dígitos) | NombresApellidos | FechaRegistro",
            "# Ejemplo   : 1|12345678|Juan Pérez García|2024-06-15 10:30:00",
            "# ================================================================"
        });
        ENCABEZADOS.put("historial_precios.txt", new String[]{
            "# ================================================================",
            "# MINIMARKET GALAX - Historial de Cambios de Precio",
            "# ----------------------------------------------------------------",
            "# Propósito : Registra cada vez que se modifica el precio de venta",
            "#             o el precio de compra de un producto. Permite auditar",
            "#             la evolución de precios y detectar cambios indebidos.",
            "# Campos    : ID | ID_Producto | NombreProducto | PrecioVentaAnterior",
            "#             | PrecioVentaNuevo | PrecioCompraAnterior | PrecioCompraNuevo",
            "#             | ID_Admin | NombreAdmin | FechaHora (yyyy-MM-dd HH:mm:ss)",
            "# Ejemplo   : 1|5|Coca Cola 500ml|3.00|3.50|1.80|2.00|1|admin|2024-06-15 09:00:00",
            "# ================================================================"
        });
    }

    /**
     * Garantiza que la carpeta de datos existe. Si no existe, la crea.
     */
    public static void asegurarCarpetaDatos() {
        File carpeta = new File(CARPETA_DATA);
        if (!carpeta.exists()) {
            carpeta.mkdirs();
        }
    }

    /**
     * Agrega encabezados descriptivos a todos los archivos de datos conocidos
     * que aún no los tengan. Llamar una sola vez al iniciar el sistema
     * (desde Main.java). Si el archivo no existe todavía, no hace nada;
     * el encabezado se escribirá automáticamente al crear el primer registro.
     */
    public static void asegurarEncabezadoEnArchivos() {
        for (String nombre : ENCABEZADOS.keySet()) {
            File archivo = new File(CARPETA_DATA + File.separator + nombre);
            if (!archivo.exists()) continue; // se escribirá cuando se cree el archivo
            if (!tieneEncabezado(archivo)) {
                agregarEncabezadoAlFrente(nombre);
            }
        }
    }

    /**
     * Lee todas las líneas de datos de un archivo. Las líneas de encabezado
     * (comenzando con '#') y las líneas vacías son ignoradas.
     */
    public static List<String> leerLineas(String nombreArchivo) {
        List<String> lineas = new ArrayList<>();
        File archivo = new File(CARPETA_DATA + File.separator + nombreArchivo);
        if (!archivo.exists()) return lineas;

        try (BufferedReader br = new BufferedReader(new FileReader(archivo))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                if (!linea.trim().isEmpty() && !linea.startsWith("#")) {
                    lineas.add(linea);
                }
            }
        } catch (IOException e) {
            System.err.println("[FileManager] Error al leer " + nombreArchivo + ": " + e.getMessage());
        }
        return lineas;
    }

    /**
     * Escribe una nueva línea al final del archivo (modo APPEND).
     * Si el archivo no existía todavía, escribe primero el encabezado
     * descriptivo correspondiente (si hay uno definido para ese archivo).
     *
     * Sincronizado a nivel de clase para proteger contra escrituras
     * concurrentes de dos cajeros que procesen cobros simultáneamente.
     */
    public static synchronized boolean agregarLinea(String nombreArchivo, String linea) {
        asegurarCarpetaDatos();
        File archivo = new File(CARPETA_DATA + File.separator + nombreArchivo);
        boolean esNuevo = !archivo.exists();

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(archivo, true))) {
            if (esNuevo) {
                // Archivo recién creado: escribir encabezado antes del primer dato
                String[] encabezado = ENCABEZADOS.get(nombreArchivo);
                if (encabezado != null) {
                    for (String lineaEnc : encabezado) {
                        bw.write(lineaEnc);
                        bw.newLine();
                    }
                    bw.write("#");
                    bw.newLine();
                }
            }
            bw.write(linea);
            bw.newLine();
            bw.flush();
            return true;
        } catch (IOException e) {
            System.err.println("[FileManager] Error al escribir en " + nombreArchivo + ": " + e.getMessage());
            return false;
        }
    }

    /**
     * Reescribe completamente el archivo con la lista de líneas dada.
     * El encabezado descriptivo existente al inicio del archivo se
     * preserva automáticamente antes de sobreescribir los datos.
     *
     * El método es atómico: escribe a un archivo .tmp y luego renombra,
     * evitando que un fallo a mitad deje el archivo corrupto.
     *
     * Sincronizado para evitar condiciones de carrera cuando dos operaciones
     * (ej. dos ventas simultáneas que descuentan stock del mismo producto)
     * ejecutan la reescritura al mismo tiempo.
     */
    public static synchronized boolean reescribirArchivo(String nombreArchivo, List<String> lineas) {
        asegurarCarpetaDatos();
        File archivo = new File(CARPETA_DATA + File.separator + nombreArchivo);
        File temporal = new File(CARPETA_DATA + File.separator + nombreArchivo + ".tmp");

        // Leer las líneas de encabezado del archivo actual (líneas '#' al inicio)
        List<String> encabezadoActual = leerEncabezadoActual(archivo);

        // Si el archivo no tenía encabezado, usar el definido en el mapa
        if (encabezadoActual.isEmpty() && ENCABEZADOS.containsKey(nombreArchivo)) {
            String[] enc = ENCABEZADOS.get(nombreArchivo);
            for (String l : enc) encabezadoActual.add(l);
            encabezadoActual.add("#");
        }

        try (BufferedWriter bw = new BufferedWriter(new FileWriter(temporal, false))) {
            for (String h : encabezadoActual) {
                bw.write(h);
                bw.newLine();
            }
            for (String l : lineas) {
                bw.write(l);
                bw.newLine();
            }
            bw.flush();
        } catch (IOException e) {
            System.err.println("[FileManager] Error al reescribir " + nombreArchivo + ": " + e.getMessage());
            temporal.delete();
            return false;
        }

        if (archivo.exists()) archivo.delete();
        return temporal.renameTo(archivo);
    }

    /**
     * Construye una línea CSV uniendo los campos con el separador '|'.
     * Sanitización aplicada a cada campo:
     *   - El carácter '|' dentro de un valor se reemplaza por '/' para
     *     preservar la integridad del formato.
     *   - Los saltos de línea (\n, \r) se eliminan para evitar que un
     *     campo multi-línea corrompa el archivo (una línea = un registro).
     */
    public static String construirLinea(Object... campos) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < campos.length; i++) {
            if (i > 0) sb.append(SEPARADOR);
            String valor = (campos[i] == null) ? "" : campos[i].toString();
            valor = valor.replace(SEPARADOR, "/");
            valor = valor.replace("\n", " ").replace("\r", "");
            sb.append(valor);
        }
        return sb.toString();
    }

    /**
     * Parsea una línea CSV en un arreglo de campos.
     */
    public static String[] parsearLinea(String linea) {
        if (linea == null) return new String[0];
        return linea.split(SEPARADOR_REGEX, -1);
    }

    /**
     * Genera el siguiente ID autoincremental para un archivo dado.
     * Recorre todos los registros y devuelve el ID máximo encontrado + 1.
     * Si el archivo está vacío (o solo tiene encabezado) retorna 1.
     */
    public static int siguienteId(String nombreArchivo) {
        List<String> lineas = leerLineas(nombreArchivo);
        if (lineas.isEmpty()) return 1;
        int maxId = 0;
        for (String linea : lineas) {
            try {
                String[] campos = parsearLinea(linea);
                int id = Integer.parseInt(campos[0]);
                if (id > maxId) maxId = id;
            } catch (NumberFormatException e) {
                // Línea con ID inválido: ignorar
            }
        }
        return maxId + 1;
    }

    // ====================================================================
    //   Métodos privados de soporte para manejo de encabezados
    // ====================================================================

    /** Retorna true si el archivo empieza con al menos una línea de encabezado '#'. */
    private static boolean tieneEncabezado(File archivo) {
        try (BufferedReader br = new BufferedReader(new FileReader(archivo))) {
            String primera = br.readLine();
            return primera != null && primera.startsWith("#");
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Lee las líneas de encabezado (que empiezan con '#') desde el inicio
     * del archivo, deteniéndose en la primera línea de datos.
     */
    private static List<String> leerEncabezadoActual(File archivo) {
        List<String> enc = new ArrayList<>();
        if (!archivo.exists()) return enc;
        try (BufferedReader br = new BufferedReader(new FileReader(archivo))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                if (linea.startsWith("#") || linea.trim().isEmpty()) {
                    enc.add(linea);
                } else {
                    break; // primera línea de datos → detenemos lectura de encabezado
                }
            }
        } catch (IOException e) {
            System.err.println("[FileManager] No se pudo leer encabezado de " + archivo.getName());
        }
        return enc;
    }

    /**
     * Agrega el encabezado descriptivo al frente de un archivo existente
     * que todavía no lo tiene. Se usa en {@link #asegurarEncabezadoEnArchivos()}.
     */
    private static void agregarEncabezadoAlFrente(String nombreArchivo) {
        List<String> datosActuales = leerLineas(nombreArchivo);
        reescribirArchivo(nombreArchivo, datosActuales);
    }
}

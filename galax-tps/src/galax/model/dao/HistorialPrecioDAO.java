package galax.model.dao;

import galax.model.entities.HistorialPrecio;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * HistorialPrecioDAO - Persistencia de cambios de precio en data/historial_precios.txt.
 *
 * Solo se permiten operaciones de creación y consulta; los registros
 * son inmutables para garantizar la integridad de la auditoría.
 */
public class HistorialPrecioDAO {

    public static final String ARCHIVO = "historial_precios.txt";

    public static List<HistorialPrecio> listarTodos() {
        List<HistorialPrecio> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(HistorialPrecio.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[HistorialPrecioDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /** Lista el historial de un producto específico, del más reciente al más antiguo. */
    public static List<HistorialPrecio> listarPorProducto(int idProducto) {
        List<HistorialPrecio> resultado = new ArrayList<>();
        for (HistorialPrecio h : listarTodos()) {
            if (h.getIdProducto() == idProducto) resultado.add(h);
        }
        resultado.sort((a, b) -> b.getFechaHora().compareTo(a.getFechaHora()));
        return resultado;
    }

    public static boolean crear(HistorialPrecio historial) {
        if (historial.getId() == 0) {
            historial.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, historial.aLineaCSV());
    }
}

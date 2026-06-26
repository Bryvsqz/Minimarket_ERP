package galax.model.dao;

import galax.model.entities.ItemVenta;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * ItemVentaDAO - Persiste las líneas individuales de cada venta
 * en data/items_venta.txt.
 *
 * Se persiste por separado de la venta para mantener el modelo
 * normalizado y permitir consultas eficientes por ID de venta.
 */
public class ItemVentaDAO {

    public static final String ARCHIVO = "items_venta.txt";

    public static List<ItemVenta> listarTodos() {
        List<ItemVenta> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(ItemVenta.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[ItemVentaDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Lista todos los items que pertenecen a una venta dada.
     */
    public static List<ItemVenta> listarPorVenta(int idVenta) {
        List<ItemVenta> resultado = new ArrayList<>();
        for (ItemVenta i : listarTodos()) {
            if (i.getIdVenta() == idVenta) resultado.add(i);
        }
        return resultado;
    }

    /**
     * Persiste un item de venta. Asigna ID automático si viene en 0.
     */
    public static boolean crear(ItemVenta item) {
        if (item.getId() == 0) {
            item.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, item.aLineaCSV());
    }

    /**
     * Persiste en lote todos los items de una venta. Se usa al cerrar
     * el cobro: los items que estaban en memoria se vuelcan al archivo.
     */
    public static boolean crearLote(List<ItemVenta> items) {
        boolean todoOk = true;
        for (ItemVenta i : items) {
            if (!crear(i)) todoOk = false;
        }
        return todoOk;
    }
}

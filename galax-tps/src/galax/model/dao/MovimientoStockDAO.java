package galax.model.dao;

import galax.model.entities.MovimientoStock;
import galax.util.FileManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * MovimientoStockDAO - Persistencia de auditoría de inventario.
 *
 * Archivo: data/stock_mov.txt
 *
 * Los movimientos son inmutables: solo se permite crear y consultar.
 * No hay método de actualización ni eliminación porque eso violaría
 * la integridad de la auditoría.
 */
public class MovimientoStockDAO {

    public static final String ARCHIVO = "stock_mov.txt";

    public static List<MovimientoStock> listarTodos() {
        List<MovimientoStock> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(MovimientoStock.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[MovimientoStockDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Lista los movimientos de un producto en orden cronológico.
     */
    public static List<MovimientoStock> listarPorProducto(int idProducto) {
        List<MovimientoStock> resultado = new ArrayList<>();
        for (MovimientoStock m : listarTodos()) {
            if (m.getIdProducto() == idProducto) resultado.add(m);
        }
        return resultado;
    }

    /**
     * Lista los movimientos de una fecha concreta (para reportes diarios).
     */
    public static List<MovimientoStock> listarPorFecha(LocalDate fecha) {
        List<MovimientoStock> resultado = new ArrayList<>();
        for (MovimientoStock m : listarTodos()) {
            if (m.getFechaHora().toLocalDate().equals(fecha)) resultado.add(m);
        }
        return resultado;
    }

    /**
     * Lista los movimientos de un tipo específico (ej. solo INGRESOS).
     */
    public static List<MovimientoStock> listarPorTipo(String tipo) {
        List<MovimientoStock> resultado = new ArrayList<>();
        for (MovimientoStock m : listarTodos()) {
            if (m.getTipo().equalsIgnoreCase(tipo)) resultado.add(m);
        }
        return resultado;
    }

    /**
     * Persiste un nuevo movimiento de stock.
     * El ID se asigna automáticamente si viene en 0.
     */
    public static boolean crear(MovimientoStock movimiento) {
        if (movimiento.getId() == 0) {
            movimiento.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, movimiento.aLineaCSV());
    }
}

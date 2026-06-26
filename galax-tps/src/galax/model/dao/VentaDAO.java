package galax.model.dao;

import galax.model.entities.Venta;
import galax.util.FileManager;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * VentaDAO - Persistencia para la entidad Venta en data/ventas.txt.
 *
 * Las ventas son inmutables una vez cobradas (excepto cambio de estado
 * a ANULADA), por eso los métodos de actualización son limitados.
 */
public class VentaDAO {

    public static final String ARCHIVO = "ventas.txt";

    public static List<Venta> listarTodas() {
        List<Venta> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Venta.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[VentaDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    public static Venta buscarPorId(int id) {
        for (Venta v : listarTodas()) {
            if (v.getId() == id) return v;
        }
        return null;
    }

    /**
     * HU-16: lista las ventas de una fecha específica.
     */
    public static List<Venta> listarPorFecha(LocalDate fecha) {
        List<Venta> resultado = new ArrayList<>();
        for (Venta v : listarTodas()) {
            if (v.getFechaHora().toLocalDate().equals(fecha)) {
                resultado.add(v);
            }
        }
        return resultado;
    }

    /**
     * HU-16: lista las ventas de un cajero en una fecha.
     */
    public static List<Venta> listarPorCajeroYFecha(int idCajero, LocalDate fecha) {
        List<Venta> resultado = new ArrayList<>();
        for (Venta v : listarPorFecha(fecha)) {
            if (v.getIdCajero() == idCajero) resultado.add(v);
        }
        return resultado;
    }

    /**
     * HU-16: lista las ventas de un turno específico.
     */
    public static List<Venta> listarPorTurno(int idTurno) {
        List<Venta> resultado = new ArrayList<>();
        for (Venta v : listarTodas()) {
            if (v.getIdTurno() == idTurno) resultado.add(v);
        }
        return resultado;
    }

    public static boolean crear(Venta venta) {
        if (venta.getId() == 0) {
            venta.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, venta.aLineaCSV());
    }

    /**
     * Actualiza el estado de una venta (ej. PENDIENTE -> COBRADA).
     */
    public static boolean actualizar(Venta venta) {
        List<Venta> todas = listarTodas();
        boolean encontrada = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Venta v : todas) {
            if (v.getId() == venta.getId()) {
                nuevasLineas.add(venta.aLineaCSV());
                encontrada = true;
            } else {
                nuevasLineas.add(v.aLineaCSV());
            }
        }
        if (!encontrada) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }
}

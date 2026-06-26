package galax.model.dao;

import galax.model.entities.Devolucion;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * DevolucionDAO - Persistencia de devoluciones en data/devoluciones.txt.
 *
 * Como los movimientos de stock, las devoluciones son inmutables: solo
 * se permiten crear y consultar. Esto preserva la integridad de la
 * auditoría exigida por la HU-19.
 */
public class DevolucionDAO {

    public static final String ARCHIVO = "devoluciones.txt";

    public static List<Devolucion> listarTodas() {
        List<Devolucion> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Devolucion.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[DevolucionDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Lista las devoluciones de una venta específica.
     */
    public static List<Devolucion> listarPorVenta(int idVenta) {
        List<Devolucion> resultado = new ArrayList<>();
        for (Devolucion d : listarTodas()) {
            if (d.getIdVentaOriginal() == idVenta) resultado.add(d);
        }
        return resultado;
    }

    /**
     * Lista las devoluciones cuya fecha cae dentro del rango [desde, hasta]
     * (ambos inclusivos a nivel de día). Se usa para que el cierre de caja
     * y los reportes resten los reembolsos del total recaudado.
     */
    public static List<Devolucion> listarPorRangoFechas(java.time.LocalDate desde,
                                                        java.time.LocalDate hasta) {
        List<Devolucion> resultado = new ArrayList<>();
        for (Devolucion d : listarTodas()) {
            java.time.LocalDate f = d.getFechaHora().toLocalDate();
            if ((f.isEqual(desde) || f.isAfter(desde))
                    && (f.isEqual(hasta) || f.isBefore(hasta))) {
                resultado.add(d);
            }
        }
        return resultado;
    }

    public static boolean crear(Devolucion devolucion) {
        if (devolucion.getId() == 0) {
            devolucion.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, devolucion.aLineaCSV());
    }
}

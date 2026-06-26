package galax.model.dao;

import galax.model.entities.Ticket;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * TicketDAO - Persistencia de Ticket en data/tickets.txt.
 *
 * Soporta HU-07 (emisión) y HU-20 (reimpresión).
 *
 * El correlativo es estrictamente incremental por sede: nunca se reutiliza
 * un número, incluso si el ticket fue luego anulado, para preservar la
 * trazabilidad legal.
 */
public class TicketDAO {

    public static final String ARCHIVO = "tickets.txt";

    public static List<Ticket> listarTodos() {
        List<Ticket> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Ticket.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[TicketDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    public static Ticket buscarPorId(int id) {
        for (Ticket t : listarTodos()) {
            if (t.getId() == id) return t;
        }
        return null;
    }

    public static Ticket buscarPorVenta(int idVenta) {
        for (Ticket t : listarTodos()) {
            if (t.getIdVenta() == idVenta) return t;
        }
        return null;
    }

    public static Ticket buscarPorCorrelativo(String correlativo) {
        for (Ticket t : listarTodos()) {
            if (t.getCorrelativo().equalsIgnoreCase(correlativo)) return t;
        }
        return null;
    }

    /**
     * Genera el siguiente número correlativo para un nuevo ticket.
     * Se basa en el ID + 1 del último ticket emitido.
     */
    public static String siguienteCorrelativo() {
        int siguiente = FileManager.siguienteId(ARCHIVO);
        return Ticket.generarCorrelativo(siguiente);
    }

    public static boolean crear(Ticket ticket) {
        if (ticket.getId() == 0) {
            ticket.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, ticket.aLineaCSV());
    }

    /**
     * Actualiza el estado de impresión del ticket (para reimpresiones).
     */
    public static boolean actualizar(Ticket ticket) {
        List<Ticket> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Ticket t : todos) {
            if (t.getId() == ticket.getId()) {
                nuevasLineas.add(ticket.aLineaCSV());
                encontrado = true;
            } else {
                nuevasLineas.add(t.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }
}

package galax.model.dao;

import galax.model.entities.Turno;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * TurnoDAO - Persistencia de Turno en data/turnos.txt.
 *
 * Métodos principales:
 *   - listarTodos     : todos los turnos del histórico
 *   - obtenerAbierto  : retorna el turno actualmente abierto (o null)
 *   - crear           : abre un nuevo turno
 *   - actualizar      : cierre del turno
 */
public class TurnoDAO {

    public static final String ARCHIVO = "turnos.txt";

    public static List<Turno> listarTodos() {
        List<Turno> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Turno.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[TurnoDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Retorna el turno actualmente abierto (estado ABIERTO).
     * Si no existe ninguno, retorna null y la lógica de cobro debe crearlo.
     */
    public static Turno obtenerAbierto() {
        for (Turno t : listarTodos()) {
            if (t.estaAbierto()) return t;
        }
        return null;
    }

    public static Turno buscarPorId(int id) {
        for (Turno t : listarTodos()) {
            if (t.getId() == id) return t;
        }
        return null;
    }

    public static boolean crear(Turno turno) {
        if (turno.getId() == 0) {
            turno.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, turno.aLineaCSV());
    }

    public static boolean actualizar(Turno turno) {
        List<Turno> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevas = new ArrayList<>();
        for (Turno t : todos) {
            if (t.getId() == turno.getId()) {
                nuevas.add(turno.aLineaCSV());
                encontrado = true;
            } else {
                nuevas.add(t.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevas);
    }
}

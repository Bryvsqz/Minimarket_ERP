package galax.model.dao;

import galax.model.entities.Cliente;
import galax.util.FileManager;

import java.util.ArrayList;
import java.util.List;

/**
 * ClienteDAO - Persistencia para la entidad Cliente en data/clientes.txt.
 * Cada cliente se identifica de forma única por su DNI.
 */
public class ClienteDAO {

    public static final String ARCHIVO = "clientes.txt";

    public static List<Cliente> listarTodos() {
        List<Cliente> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Cliente.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[ClienteDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    public static Cliente buscarPorDni(String dni) {
        if (dni == null) return null;
        for (Cliente c : listarTodos()) {
            if (c.getDni().equals(dni.trim())) return c;
        }
        return null;
    }

    public static Cliente buscarPorId(int id) {
        for (Cliente c : listarTodos()) {
            if (c.getId() == id) return c;
        }
        return null;
    }

    public static boolean crear(Cliente cliente) {
        if (cliente.getId() == 0) {
            cliente.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, cliente.aLineaCSV());
    }
}

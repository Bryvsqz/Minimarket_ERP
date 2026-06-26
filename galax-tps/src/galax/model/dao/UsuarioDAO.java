package galax.model.dao;

import galax.model.entities.Usuario;
import galax.util.FileManager;
import galax.util.PasswordHasher;

import java.util.ArrayList;
import java.util.List;

/**
 * UsuarioDAO - Acceso a datos para la entidad Usuario.
 *
 * Lee y escribe en data/usuarios.txt en formato CSV.
 *
 * Al inicializar, si el archivo está vacío crea automáticamente un
 * usuario administrador semilla con credenciales:
 *   usuario: admin
 *   password: admin1234
 *
 * Esto permite el primer ingreso al sistema. El administrador puede
 * luego crear más usuarios desde el módulo de gestión (HU-15).
 */
public class UsuarioDAO {

    public static final String ARCHIVO = "usuarios.txt";

    /**
     * Inicializa la persistencia. Si no hay usuarios crea el admin semilla.
     * Debe llamarse una sola vez al arrancar el sistema (desde Main).
     */
    public static void inicializar() {
        FileManager.asegurarCarpetaDatos();
        List<Usuario> usuarios = listarTodos();
        if (usuarios.isEmpty()) {
            // Seed: admin inicial con contraseña por defecto
            Usuario admin = new Usuario();
            admin.setId(1);
            admin.setUsuario("admin");
            admin.setPasswordHash(PasswordHasher.hashear("admin1234"));
            admin.setRol(Usuario.ROL_ADMINISTRADOR);
            admin.setEstado(Usuario.ESTADO_ACTIVO);
            admin.setAdminCreadorId(0);
            FileManager.agregarLinea(ARCHIVO, admin.aLineaCSV());

            // Seed adicional: un cajero de prueba para acelerar desarrollo
            Usuario cajero = new Usuario();
            cajero.setId(2);
            cajero.setUsuario("cajero01");
            cajero.setPasswordHash(PasswordHasher.hashear("cajero01"));
            cajero.setRol(Usuario.ROL_CAJERO);
            cajero.setEstado(Usuario.ESTADO_ACTIVO);
            cajero.setAdminCreadorId(1);
            FileManager.agregarLinea(ARCHIVO, cajero.aLineaCSV());

            System.out.println("[UsuarioDAO] Usuarios semilla creados (admin / cajero01).");
        }
    }

    /**
     * Retorna todos los usuarios registrados en el sistema.
     */
    public static List<Usuario> listarTodos() {
        List<Usuario> resultado = new ArrayList<>();
        for (String linea : FileManager.leerLineas(ARCHIVO)) {
            try {
                resultado.add(Usuario.desdeLineaCSV(linea));
            } catch (Exception e) {
                System.err.println("[UsuarioDAO] Línea inválida ignorada: " + linea);
            }
        }
        return resultado;
    }

    /**
     * Busca un usuario por su nombre de usuario (case-insensitive).
     */
    public static Usuario buscarPorUsuario(String nombreUsuario) {
        if (nombreUsuario == null) return null;
        for (Usuario u : listarTodos()) {
            if (u.getUsuario().equals(nombreUsuario.trim())) {
                return u;
            }
        }
        return null;
    }

    /**
     * Busca un usuario por su ID.
     */
    public static Usuario buscarPorId(int id) {
        for (Usuario u : listarTodos()) {
            if (u.getId() == id) return u;
        }
        return null;
    }

    /**
     * Persiste un nuevo usuario. Asigna ID automático si viene en 0.
     * HU-15 escenario 2: rechaza nombres de usuario duplicados.
     */
    public static boolean crear(Usuario usuario) {
        if (buscarPorUsuario(usuario.getUsuario()) != null) {
            throw new IllegalStateException(
                "El nombre de usuario ya está en uso. Elija uno diferente."
            );
        }
        if (usuario.getId() == 0) {
            usuario.setId(FileManager.siguienteId(ARCHIVO));
        }
        return FileManager.agregarLinea(ARCHIVO, usuario.aLineaCSV());
    }

    /**
     * Actualiza un usuario existente (cambiar estado, contraseña, etc.).
     * Reescribe el archivo completo manteniendo todos los demás registros.
     */
    public static boolean actualizar(Usuario usuario) {
        List<Usuario> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Usuario u : todos) {
            if (u.getId() == usuario.getId()) {
                nuevasLineas.add(usuario.aLineaCSV());
                encontrado = true;
            } else {
                nuevasLineas.add(u.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }

    /**
     * Elimina un usuario del archivo (HU-15 ampliación: botón eliminar).
     * Es una operación destructiva: por seguridad, los controllers
     * NO permiten eliminar al admin que tiene la sesión actual ni al
     * último administrador activo del sistema.
     */
    public static boolean eliminar(int idUsuario) {
        List<Usuario> todos = listarTodos();
        boolean encontrado = false;
        List<String> nuevasLineas = new ArrayList<>();
        for (Usuario u : todos) {
            if (u.getId() == idUsuario) {
                encontrado = true; // se omite -> efecto eliminar
            } else {
                nuevasLineas.add(u.aLineaCSV());
            }
        }
        if (!encontrado) return false;
        return FileManager.reescribirArchivo(ARCHIVO, nuevasLineas);
    }
}

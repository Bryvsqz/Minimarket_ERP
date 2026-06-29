package galax.erp.controlador;

import galax.erp.dominio.Categoria;
import galax.erp.dominio.MetaVenta;
import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.CategoriaDAO;
import galax.erp.persistencia.dao.MetaVentaDAO;
import galax.erp.persistencia.dao.UsuarioDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * MetaController (ERP) — metas de venta del Gerente (RF-VEN-04).
 *
 * El objetivo lo fija el Gerente; el AVANCE y el ESTADO (Cumplida / En curso / En
 * riesgo / No cumplida / Programada) se DERIVAN de las ventas reales comparadas con
 * el ritmo esperado a la fecha. Solo el Gerente registra metas.
 */
public class MetaController {

    public static final String CUMPLIDA = "Cumplida", EN_CURSO = "En curso",
        EN_RIESGO = "En riesgo", NO_CUMPLIDA = "No cumplida", PROGRAMADA = "Programada";

    public static class Resultado {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, ERROR_SISTEMA }
        private final Estado estado; private final String mensaje; private final Object dato;
        public Resultado(Estado e, String m, Object d) { estado = e; mensaje = m; dato = d; }
        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /** Meta + avance derivado + etiqueta legible + estado + porcentaje. */
    public static class FilaMeta {
        public final MetaVenta meta;
        public final BigDecimal alcanzado;
        public final String etiqueta;     // "Global", "Cajero jvargas", "Cat. BEBIDAS"
        public final String estadoTexto;  // Cumplida / En curso / En riesgo / No cumplida / Programada
        public final double pct;          // avance real (puede pasar de 100)
        public final boolean cerrada;     // período anterior al mes en curso
        public FilaMeta(MetaVenta meta, BigDecimal alcanzado, String etiqueta,
                        String estadoTexto, double pct, boolean cerrada) {
            this.meta = meta; this.alcanzado = alcanzado; this.etiqueta = etiqueta;
            this.estadoTexto = estadoTexto; this.pct = pct; this.cerrada = cerrada;
        }
    }

    private static final MetaVentaDAO metaDAO = new MetaVentaDAO();
    private static final CategoriaDAO categoriaDAO = new CategoriaDAO();
    private static final UsuarioDAO usuarioDAO = new UsuarioDAO();

    // ── Lectura ─────────────────────────────────────────────────────────────
    public static List<FilaMeta> listar(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> {
                Map<Integer, String> cats = new HashMap<>();
                for (Categoria c : categoriaDAO.listar(conn)) cats.put(c.getId(), c.getNombre());
                Map<Integer, String> users = new HashMap<>();
                for (Usuario u : usuarioDAO.listar(conn)) users.put(u.getId(), u.getUsuario());

                List<FilaMeta> filas = new ArrayList<>();
                for (MetaVenta m : metaDAO.listar(conn)) {
                    BigDecimal alcanzado = metaDAO.avanceDe(conn, m);
                    filas.add(armarFila(m, alcanzado, cats, users));
                }
                return filas;
            });
        } catch (Exception e) {
            System.err.println("[MetaController] listar: " + e.getMessage());
            return new ArrayList<>();
        }
    }

    public static List<Categoria> categoriasActivas(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try { return BaseDAO.enTransaccion(categoriaDAO::listarActivas); }
        catch (Exception e) { return new ArrayList<>(); }
    }

    public static List<Usuario> cajerosActivos(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> {
                List<Usuario> cajeros = new ArrayList<>();
                for (Usuario u : usuarioDAO.listar(conn))
                    if (u.esCajero() && u.estaActivo()) cajeros.add(u);
                return cajeros;
            });
        } catch (Exception e) { return new ArrayList<>(); }
    }

    // ── Alta ─────────────────────────────────────────────────────────────────
    public static Resultado crear(String token, String periodo, String alcance,
                                  Integer idCategoria, Integer idCajero, BigDecimal montoObjetivo) {
        Usuario gerente = GestorSesion.getUsuario(token);
        if (gerente == null || !gerente.esGerente())
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Solo el Gerente define metas.", null);
        try {
            MetaVenta m = new MetaVenta();
            m.setPeriodo(periodo);
            m.setAlcance(alcance);
            m.setMontoObjetivo(montoObjetivo);
            m.setIdGerente(gerente.getId());
            if (MetaVenta.CATEGORIA.equals(m.getAlcance())) {
                if (idCategoria == null) return invalido("Elija la categoría de la meta.");
                m.setIdCategoria(idCategoria);
            } else if (MetaVenta.CAJERO.equals(m.getAlcance())) {
                if (idCajero == null) return invalido("Elija el cajero de la meta.");
                m.setIdCajero(idCajero);
            }
            return BaseDAO.enTransaccion(conn -> {
                metaDAO.crearConIdGenerado(conn, m);
                return new Resultado(Resultado.Estado.EXITO, "Meta registrada.", m);
            });
        } catch (IllegalArgumentException ex) {
            return new Resultado(Resultado.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[MetaController] crear: " + e.getMessage());
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al registrar la meta.", null);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private static FilaMeta armarFila(MetaVenta m, BigDecimal alcanzado,
                                      Map<Integer, String> cats, Map<Integer, String> users) {
        String etiqueta;
        if (MetaVenta.CAJERO.equals(m.getAlcance()))
            etiqueta = "Cajero " + users.getOrDefault(m.getIdCajero(), "#" + m.getIdCajero());
        else if (MetaVenta.CATEGORIA.equals(m.getAlcance()))
            etiqueta = "Cat. " + cats.getOrDefault(m.getIdCategoria(), "#" + m.getIdCategoria());
        else
            etiqueta = "Global";

        double objetivo = m.getMontoObjetivo().doubleValue();
        double pct = objetivo > 0 ? alcanzado.doubleValue() / objetivo * 100.0 : 0;

        String periodoActual = LocalDate.now().toString().substring(0, 7);
        int cmp = m.getPeriodo().compareTo(periodoActual);
        boolean cerrada = cmp < 0;
        String estado;
        if (cmp < 0) {
            estado = pct >= 100 ? CUMPLIDA : NO_CUMPLIDA;
        } else if (cmp > 0) {
            estado = PROGRAMADA;
        } else { // mes en curso: comparar contra el ritmo esperado a la fecha
            if (pct >= 100) {
                estado = CUMPLIDA;
            } else {
                LocalDate hoy = LocalDate.now();
                double avanceEsperado = (double) hoy.getDayOfMonth() / hoy.lengthOfMonth();
                double esperado = objetivo * avanceEsperado;
                estado = alcanzado.doubleValue() >= esperado * 0.95 ? EN_CURSO : EN_RIESGO;
            }
        }
        return new FilaMeta(m, alcanzado, etiqueta, estado, pct, cerrada);
    }

    private static Resultado invalido(String msg) {
        return new Resultado(Resultado.Estado.DATO_INVALIDO, msg, null);
    }
}

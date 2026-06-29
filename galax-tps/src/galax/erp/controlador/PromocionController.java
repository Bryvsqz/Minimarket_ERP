package galax.erp.controlador;

import galax.erp.dominio.Categoria;
import galax.erp.dominio.Promocion;
import galax.erp.dominio.Usuario;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.CategoriaDAO;
import galax.erp.persistencia.dao.PromocionDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * PromocionController (ERP) — gestión de promociones del POS (RF-VEN-02).
 *
 * El estado se DERIVA de las fechas (PROGRAMADA / VIGENTE / VENCIDA) salvo que se
 * haya desactivado a mano (INACTIVA): así la lista refleja la vigencia real sin
 * depender de una tarea programada. Solo el Administrador crea/edita.
 */
public class PromocionController {

    public static class Resultado {
        public enum Estado { EXITO, NO_AUTORIZADO, DATO_INVALIDO, NO_ENCONTRADO, ERROR_SISTEMA }
        private final Estado estado; private final String mensaje; private final Object dato;
        public Resultado(Estado e, String m, Object d) { estado = e; mensaje = m; dato = d; }
        public Estado getEstado() { return estado; }
        public String getMensaje() { return mensaje; }
        public Object getDato() { return dato; }
        public boolean fueExitoso() { return estado == Estado.EXITO; }
    }

    /** Promoción + nombre de su categoría (para mostrar la condición) + estado vigente. */
    public static class FilaPromo {
        public final Promocion promo;
        public final String categoriaNombre; // null si no tiene categoría
        public final String estadoVigente;   // recalculado de las fechas (o INACTIVA)
        public FilaPromo(Promocion promo, String categoriaNombre, String estadoVigente) {
            this.promo = promo; this.categoriaNombre = categoriaNombre; this.estadoVigente = estadoVigente;
        }
    }

    private static final PromocionDAO promoDAO = new PromocionDAO();
    private static final CategoriaDAO categoriaDAO = new CategoriaDAO();

    // ── Lectura ─────────────────────────────────────────────────────────────
    public static List<FilaPromo> listar(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(conn -> {
                java.util.Map<Integer, String> cats = new java.util.HashMap<>();
                for (Categoria c : categoriaDAO.listar(conn)) cats.put(c.getId(), c.getNombre());
                List<FilaPromo> filas = new ArrayList<>();
                for (Promocion p : promoDAO.listar(conn)) {
                    String catNombre = p.getIdCategoria() == null ? null : cats.get(p.getIdCategoria());
                    filas.add(new FilaPromo(p, catNombre, derivarEstado(p)));
                }
                return filas;
            });
        } catch (Exception e) { return new ArrayList<>(); }
    }

    public static List<Categoria> categoriasActivas(String token) {
        if (!GestorSesion.esValido(token)) return new ArrayList<>();
        try {
            return BaseDAO.enTransaccion(categoriaDAO::listarActivas);
        } catch (Exception e) { return new ArrayList<>(); }
    }

    // ── Alta / edición ───────────────────────────────────────────────────────
    public static Resultado guardar(String token, Integer id, String nombre, String tipo,
                                    Integer idCategoria, Integer cantidadMin, Integer cantidadPaga,
                                    BigDecimal porcentaje, LocalDate inicio, LocalDate fin) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Se requiere rol Administrador.", null);
        try {
            Promocion p = new Promocion();
            if (id != null) p.setId(id);
            p.setNombre(nombre);
            p.setTipo(tipo);
            p.setFechaInicio(inicio);
            p.setFechaFin(fin);

            // Validación y armado por tipo (RF-VEN-02).
            String t = p.getTipo();
            if (Promocion.TIPO_CATEGORIA.equals(t)) {
                if (idCategoria == null) return invalido("Elija la categoría de la promoción.");
                if (porcentaje == null || porcentaje.signum() <= 0) return invalido("Indique el descuento (%).");
                p.setIdCategoria(idCategoria);
                p.setPorcentaje(porcentaje);
            } else if (Promocion.TIPO_VOLUMEN.equals(t)) {
                if (cantidadMin == null || cantidadMin < 1) return invalido("Indique la cantidad mínima (≥ 1).");
                if (porcentaje == null || porcentaje.signum() <= 0) return invalido("Indique el descuento (%).");
                p.setIdCategoria(idCategoria); // opcional: acota el ámbito
                p.setCantidadMin(cantidadMin);
                p.setPorcentaje(porcentaje);
            } else { // COMBO
                if (idCategoria == null) return invalido("Elija la categoría del combo.");
                if (cantidadMin == null || cantidadMin < 1) return invalido("Indique cuántas unidades 'lleva'.");
                if (cantidadPaga == null || cantidadPaga < 0) return invalido("Indique cuántas unidades 'paga'.");
                if (cantidadPaga >= cantidadMin) return invalido("En un combo, 'paga' debe ser menor que 'lleva'.");
                p.setIdCategoria(idCategoria);
                p.setCantidadMin(cantidadMin);
                p.setCantidadPaga(cantidadPaga);
            }
            p.setEstado(derivarEstado(p));

            return BaseDAO.enTransaccion(conn -> {
                if (id == null) {
                    promoDAO.crearConIdGenerado(conn, p);
                    return new Resultado(Resultado.Estado.EXITO, "Promoción creada.", p);
                } else {
                    if (promoDAO.buscarPorId(conn, id) == null)
                        return new Resultado(Resultado.Estado.NO_ENCONTRADO, "La promoción no existe.", null);
                    promoDAO.actualizar(conn, p);
                    return new Resultado(Resultado.Estado.EXITO, "Promoción actualizada.", p);
                }
            });
        } catch (IllegalArgumentException ex) {
            return new Resultado(Resultado.Estado.DATO_INVALIDO, ex.getMessage(), null);
        } catch (Exception e) {
            System.err.println("[PromocionController] guardar: " + e.getMessage());
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al guardar la promoción.", null);
        }
    }

    /** Activa o desactiva manualmente (alterna entre INACTIVA y el estado por fechas). */
    public static Resultado alternarActiva(String token, int id) {
        if (!GestorSesion.tieneRol(token, Usuario.ROL_ADMINISTRADOR))
            return new Resultado(Resultado.Estado.NO_AUTORIZADO, "Se requiere rol Administrador.", null);
        try {
            return BaseDAO.enTransaccion(conn -> {
                Promocion p = promoDAO.buscarPorId(conn, id);
                if (p == null) return new Resultado(Resultado.Estado.NO_ENCONTRADO, "La promoción no existe.", null);
                String nuevo = Promocion.INACTIVA.equals(p.getEstado())
                    ? derivarEstado(p) : Promocion.INACTIVA;
                promoDAO.cambiarEstado(conn, id, nuevo);
                return new Resultado(Resultado.Estado.EXITO,
                    Promocion.INACTIVA.equals(nuevo) ? "Promoción desactivada." : "Promoción activada.", nuevo);
            });
        } catch (Exception e) {
            return new Resultado(Resultado.Estado.ERROR_SISTEMA, "Error al cambiar el estado.", null);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    /** Estado por vigencia: respeta INACTIVA; si no, deriva de las fechas vs. hoy. */
    private static String derivarEstado(Promocion p) {
        if (Promocion.INACTIVA.equals(p.getEstado())) return Promocion.INACTIVA;
        LocalDate hoy = LocalDate.now();
        if (hoy.isBefore(p.getFechaInicio())) return Promocion.PROGRAMADA;
        if (hoy.isAfter(p.getFechaFin()))     return Promocion.VENCIDA;
        return Promocion.VIGENTE;
    }

    private static Resultado invalido(String msg) {
        return new Resultado(Resultado.Estado.DATO_INVALIDO, msg, null);
    }
}

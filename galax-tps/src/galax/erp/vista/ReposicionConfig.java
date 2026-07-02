package galax.erp.vista;

/**
 * ReposicionConfig — configuración compartida de la sugerencia de reposición: ventana
 * de consumo histórico y horizonte a cubrir (en semanas). Existe UNA instancia por
 * módulo de Inventario, compartida entre la pestaña Reposición (donde el usuario elige
 * los rangos) y el dashboard (que muestra el top). Así, si el usuario cambia los rangos
 * en Reposición, el dashboard refleja lo mismo al volver a él (no dos criterios distintos).
 */
public class ReposicionConfig {
    /** Semanas hacia atrás sobre las que se mide el consumo (rotación). */
    public int semanasConsumo = 4;
    /** Semanas de demanda que debe cubrir el stock (horizonte). */
    public int semanasCubrir = 2;
}

package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * Segmento (ERP) — espejo de la tabla 'segmento' (RF-VEN-03). Reglas de
 * segmentación de clientes evaluadas de mayor a menor prioridad: un cliente
 * cae en el segmento de mayor orden_prioridad cuyos mínimos cumple.
 */
public class Segmento {

    public static final String NUEVO      = "NUEVO";
    public static final String RECURRENTE = "RECURRENTE";
    public static final String PREFERENTE = "PREFERENTE";

    private int id;
    private String nombre;
    private int minCompras;
    private BigDecimal minMonto;
    private int ordenPrioridad;

    public Segmento() {
        this.minCompras = 0;
        this.minMonto = BigDecimal.ZERO;
    }

    public int getId() { return id; }
    public String getNombre() { return nombre; }
    public int getMinCompras() { return minCompras; }
    public BigDecimal getMinMonto() { return minMonto; }
    public int getOrdenPrioridad() { return ordenPrioridad; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setNombre(String nombre) {
        if (nombre == null) throw new IllegalArgumentException("El nombre no puede ser nulo.");
        String n = nombre.toUpperCase().trim();
        if (!n.equals(NUEVO) && !n.equals(RECURRENTE) && !n.equals(PREFERENTE))
            throw new IllegalArgumentException("Segmento inválido: " + nombre);
        this.nombre = n;
    }
    public void setMinCompras(int minCompras) {
        if (minCompras < 0) throw new IllegalArgumentException("El mínimo de compras no puede ser negativo.");
        this.minCompras = minCompras;
    }
    public void setMinMonto(BigDecimal minMonto) {
        if (minMonto == null || minMonto.signum() < 0)
            throw new IllegalArgumentException("El mínimo de monto no puede ser negativo.");
        this.minMonto = minMonto;
    }
    public void setOrdenPrioridad(int ordenPrioridad) { this.ordenPrioridad = ordenPrioridad; }
}

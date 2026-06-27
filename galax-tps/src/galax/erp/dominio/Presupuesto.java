package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * Presupuesto (ERP) — espejo de la tabla 'presupuesto' (RF-FIN-04). Monto asignado
 * por categoría de gasto y período ('YYYY-MM'); se compara contra el gasto real.
 * Único por (período, categoría).
 */
public class Presupuesto {

    private int id;
    private String periodo;     // 'YYYY-MM'
    private String categoria;
    private BigDecimal monto;
    private int idGerente;

    public Presupuesto() { }

    public int getId() { return id; }
    public String getPeriodo() { return periodo; }
    public String getCategoria() { return categoria; }
    public BigDecimal getMonto() { return monto; }
    public int getIdGerente() { return idGerente; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setPeriodo(String periodo) {
        if (periodo == null || !periodo.trim().matches("^[0-9]{4}-[0-9]{2}$"))
            throw new IllegalArgumentException("El período debe tener formato 'YYYY-MM'.");
        this.periodo = periodo.trim();
    }
    public void setCategoria(String categoria) {
        if (categoria == null) throw new IllegalArgumentException("La categoría no puede ser nula.");
        String c = categoria.toUpperCase().trim();
        for (String v : Gasto.CATEGORIAS) if (v.equals(c)) { this.categoria = c; return; }
        throw new IllegalArgumentException("Categoría de presupuesto inválida: " + categoria);
    }
    public void setMonto(BigDecimal monto) {
        if (monto == null || monto.signum() < 0)
            throw new IllegalArgumentException("El monto del presupuesto no puede ser negativo.");
        this.monto = monto;
    }
    public void setIdGerente(int idGerente) {
        if (idGerente <= 0) throw new IllegalArgumentException("El gerente es obligatorio.");
        this.idGerente = idGerente;
    }
}

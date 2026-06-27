package galax.erp.dominio;

import java.math.BigDecimal;

/**
 * DetallePlanilla (ERP) — espejo de la tabla 'detalle_planilla'. Liquidación de un
 * empleado dentro de una planilla: neto = sueldo_base - descuentos + adicionales,
 * ajustado por días asistidos (el cálculo lo hará el controller en Fase C).
 */
public class DetallePlanilla {

    private int id;
    private int idPlanilla;
    private int idEmpleado;
    private BigDecimal sueldoBase;
    private int diasAsistidos;
    private BigDecimal descuentos;
    private BigDecimal adicionales;
    private BigDecimal neto;

    public DetallePlanilla() {
        this.diasAsistidos = 0;
        this.descuentos = BigDecimal.ZERO;
        this.adicionales = BigDecimal.ZERO;
    }

    public int getId() { return id; }
    public int getIdPlanilla() { return idPlanilla; }
    public int getIdEmpleado() { return idEmpleado; }
    public BigDecimal getSueldoBase() { return sueldoBase; }
    public int getDiasAsistidos() { return diasAsistidos; }
    public BigDecimal getDescuentos() { return descuentos; }
    public BigDecimal getAdicionales() { return adicionales; }
    public BigDecimal getNeto() { return neto; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setIdPlanilla(int idPlanilla) {
        if (idPlanilla <= 0) throw new IllegalArgumentException("ID de planilla inválido.");
        this.idPlanilla = idPlanilla;
    }
    public void setIdEmpleado(int idEmpleado) {
        if (idEmpleado <= 0) throw new IllegalArgumentException("ID de empleado inválido.");
        this.idEmpleado = idEmpleado;
    }
    private static BigDecimal noNegativo(BigDecimal v, String campo) {
        if (v == null || v.signum() < 0)
            throw new IllegalArgumentException("El campo '" + campo + "' no puede ser negativo.");
        return v;
    }
    public void setSueldoBase(BigDecimal v) { this.sueldoBase = noNegativo(v, "sueldo base"); }
    public void setDiasAsistidos(int d) {
        if (d < 0) throw new IllegalArgumentException("Los días asistidos no pueden ser negativos.");
        this.diasAsistidos = d;
    }
    public void setDescuentos(BigDecimal v) { this.descuentos = noNegativo(v, "descuentos"); }
    public void setAdicionales(BigDecimal v) { this.adicionales = noNegativo(v, "adicionales"); }
    public void setNeto(BigDecimal v) { this.neto = noNegativo(v, "neto"); }
}

package galax.erp.dominio;

/**
 * Proveedor (ERP) — espejo de la tabla 'proveedor' (RF-COM-01). No se elimina si
 * tiene órdenes: se inactiva (borrado lógico). RUC de 11 dígitos validado.
 */
public class Proveedor {

    public static final String COND_CONTADO = "CONTADO";
    public static final String COND_CREDITO = "CREDITO";

    public static final String ESTADO_ACTIVO   = "ACTIVO";
    public static final String ESTADO_INACTIVO = "INACTIVO";

    private int id;
    private String ruc;
    private String razonSocial;
    private String contacto;       // opcional
    private String telefono;       // opcional
    private String condicionPago;
    private String estado;

    public Proveedor() {
        this.condicionPago = COND_CONTADO;
        this.estado = ESTADO_ACTIVO;
    }

    public int getId() { return id; }
    public String getRuc() { return ruc; }
    public String getRazonSocial() { return razonSocial; }
    public String getContacto() { return contacto; }
    public String getTelefono() { return telefono; }
    public String getCondicionPago() { return condicionPago; }
    public String getEstado() { return estado; }

    public void setId(int id) {
        if (id < 0) throw new IllegalArgumentException("El ID no puede ser negativo.");
        this.id = id;
    }
    public void setRuc(String ruc) {
        if (ruc == null || !ruc.trim().matches("^[0-9]{11}$"))
            throw new IllegalArgumentException("El RUC debe tener exactamente 11 dígitos.");
        this.ruc = ruc.trim();
    }
    public void setRazonSocial(String razonSocial) {
        if (razonSocial == null || razonSocial.isBlank())
            throw new IllegalArgumentException("La razón social no puede estar vacía.");
        if (razonSocial.trim().length() > 120)
            throw new IllegalArgumentException("La razón social no puede superar 120 caracteres.");
        this.razonSocial = razonSocial.trim();
    }
    public void setContacto(String contacto) {
        if (contacto != null && contacto.length() > 80)
            throw new IllegalArgumentException("El contacto no puede superar 80 caracteres.");
        this.contacto = contacto;
    }
    public void setTelefono(String telefono) {
        if (telefono != null && telefono.length() > 20)
            throw new IllegalArgumentException("El teléfono no puede superar 20 caracteres.");
        this.telefono = telefono;
    }
    public void setCondicionPago(String condicionPago) {
        if (condicionPago == null) throw new IllegalArgumentException("La condición de pago no puede ser nula.");
        String c = condicionPago.toUpperCase().trim();
        if (!c.equals(COND_CONTADO) && !c.equals(COND_CREDITO))
            throw new IllegalArgumentException("Condición de pago inválida: " + condicionPago);
        this.condicionPago = c;
    }
    public void setEstado(String estado) {
        if (estado == null) throw new IllegalArgumentException("El estado no puede ser nulo.");
        String e = estado.toUpperCase().trim();
        if (!e.equals(ESTADO_ACTIVO) && !e.equals(ESTADO_INACTIVO))
            throw new IllegalArgumentException("Estado de proveedor inválido.");
        this.estado = e;
    }
}

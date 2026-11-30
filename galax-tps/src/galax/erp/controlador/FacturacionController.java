package galax.erp.controlador;

import galax.erp.dominio.Cliente;
import galax.erp.dominio.ComprobanteElectronico;
import galax.erp.dominio.ItemVenta;
import galax.erp.dominio.Venta;
import galax.erp.integracion.IntegracionException;
import galax.erp.integracion.ServicioFacturacion;
import galax.erp.integracion.ServicioFacturacion.Comprobante;
import galax.erp.integracion.ServicioFacturacion.Respuesta;
import galax.erp.persistencia.BaseDAO;
import galax.erp.persistencia.dao.ComprobanteElectronicoDAO;
import galax.erp.persistencia.dao.ParametroDAO;
import galax.erp.seguridad.GestorSesion;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * FacturacionController — emite la boleta electrónica de una venta ya cobrada
 * (RF opcional de facturación electrónica). Orquesta la reserva del correlativo,
 * la emisión (Nubefact en modo REAL, o simulación local en modo SIMULACION) y la
 * persistencia del comprobante.
 *
 * La emisión NO forma parte de la transacción del cobro: la venta ya está cobrada;
 * si el proveedor falla, el comprobante queda registrado como PENDIENTE/RECHAZADO y
 * puede reintentarse, pero la operación de caja nunca se revierte por ello.
 *
 * Patrón: (1) txn corta que reserva serie+numero e inserta el comprobante PENDIENTE;
 * (2) llamada de red FUERA de transacción; (3) txn corta que graba el resultado. Así
 * no se retiene la conexión a la BD durante la espera del servicio externo.
 */
public class FacturacionController {

    private static final ComprobanteElectronicoDAO compDAO = new ComprobanteElectronicoDAO();
    private static final ParametroDAO paramDAO = new ParametroDAO();
    private static final DateTimeFormatter FMT_FECHA = DateTimeFormatter.ofPattern("dd-MM-yyyy");
    private static final BigDecimal IGV_DEFECTO = new BigDecimal("0.18");
    private static final String UNIDAD = "NIU";   // unidad SUNAT para artículos

    /** Resultado uniforme para la vista. */
    public static final class Resultado {
        public final boolean ok;
        public final String mensaje;
        public final String numero;      // "B001-000045"
        public final String estado;      // ACEPTADO / RECHAZADO / SIMULADO
        public final String enlacePdf;   // puede ser null
        private Resultado(boolean ok, String mensaje, String numero, String estado, String enlacePdf) {
            this.ok = ok; this.mensaje = mensaje; this.numero = numero;
            this.estado = estado; this.enlacePdf = enlacePdf;
        }
        static Resultado error(String m) { return new Resultado(false, m, null, null, null); }
    }

    /**
     * Emite la boleta electrónica de una venta cobrada. Idempotente: si la venta ya
     * tiene comprobante, lo devuelve sin re-emitir.
     */
    public static Resultado emitirBoleta(String token, Venta venta, List<ItemVenta> items, Cliente cliente) {
        if (!GestorSesion.esValido(token)) return Resultado.error("Sesión no válida.");
        if (venta == null || venta.getId() <= 0) return Resultado.error("Venta inválida.");

        try {
            BigDecimal tasa = tasaIgv();
            // ── 1) Reservar correlativo e insertar el comprobante PENDIENTE ──
            ComprobanteElectronico comp = BaseDAO.enTransaccion(conn -> {
                ComprobanteElectronico existente = compDAO.buscarPorVenta(conn, venta.getId());
                if (existente != null) return existente;   // ya emitido

                String serie = valor(conn, "serie_boleta", "B001");
                int numero = compDAO.siguienteNumero(conn, serie);

                BigDecimal total = venta.getTotal();
                BigDecimal base  = total.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
                BigDecimal igv   = total.subtract(base);

                ComprobanteElectronico c = new ComprobanteElectronico();
                c.setIdVenta(venta.getId());
                c.setTipo(ComprobanteElectronico.TIPO_BOLETA);
                c.setSerie(serie);
                c.setNumero(numero);
                c.setTotalGravado(base);
                c.setTotalIgv(igv);
                c.setTotal(total);
                c.setEstado(ComprobanteElectronico.ESTADO_PENDIENTE);
                c.setModo(ComprobanteElectronico.MODO_SIMULACION);
                compDAO.crear(conn, c);
                return c;
            });

            // Si ya existía (idempotencia), no se re-emite.
            if (!ComprobanteElectronico.ESTADO_PENDIENTE.equals(comp.getEstado()))
                return new Resultado(true, "Comprobante " + comp.getNumeroFormateado() + " ya emitido.",
                    comp.getNumeroFormateado(), comp.getEstado(), comp.getEnlacePdf());

            // ── 2) Emitir (REAL vía Nubefact) o simular (local) — fuera de transacción ──
            ServicioFacturacion.Config cfg = leerConfigNubefact();
            boolean real = modoReal() && cfg.configurado();
            if (real) emitirReal(comp, venta, items, cliente, tasa, cfg);
            else      simular(comp);

            // ── 3) Grabar el resultado ──
            final ComprobanteElectronico persistir = comp;
            BaseDAO.enTransaccion(conn -> { compDAO.actualizarResultado(conn, persistir); return null; });

            boolean ok = !ComprobanteElectronico.ESTADO_RECHAZADO.equals(comp.getEstado());
            String etiqueta = ComprobanteElectronico.ESTADO_SIMULADO.equals(comp.getEstado())
                ? " (simulada)" : "";
            return new Resultado(ok,
                (ok ? "Boleta " + comp.getNumeroFormateado() + " emitida" + etiqueta + "."
                    : "Boleta " + comp.getNumeroFormateado() + " rechazada: " + comp.getMensaje()),
                comp.getNumeroFormateado(), comp.getEstado(), comp.getEnlacePdf());

        } catch (Exception e) {
            return Resultado.error("No se pudo emitir el comprobante: " + e.getMessage());
        }
    }

    /** ¿Ya tiene comprobante esta venta? (para no ofrecer emitir dos veces). */
    public static ComprobanteElectronico comprobanteDe(String token, int idVenta) {
        if (!GestorSesion.esValido(token)) return null;
        try {
            return BaseDAO.enTransaccion(conn -> compDAO.buscarPorVenta(conn, idVenta));
        } catch (Exception e) { return null; }
    }

    /**
     * Comprobantes emitidos en un período 'YYYY-MM' (recientes primero) para la
     * pestaña de consulta de Finanzas. Solo lectura; si la sesión no es válida o
     * falla la BD, devuelve lista vacía (la vista queda sin filas, no revienta).
     */
    public static List<ComprobanteElectronico> listarPorPeriodo(String token, String periodo) {
        if (!GestorSesion.esValido(token)) return List.of();
        try {
            return BaseDAO.enTransaccion(conn -> compDAO.listarPorPeriodo(conn, periodo));
        } catch (Exception e) { return List.of(); }
    }

    // ── Emisión real (Nubefact) ──────────────────────────────────────────────

    private static void emitirReal(ComprobanteElectronico comp, Venta venta, List<ItemVenta> items,
            Cliente cliente, BigDecimal tasa, ServicioFacturacion.Config cfg) {
        try {
            Comprobante doc = new Comprobante();
            doc.tipoComprobante = 2;   // boleta
            doc.serie = comp.getSerie();
            doc.numero = comp.getNumero();
            if (cliente != null && cliente.getDni() != null) {
                doc.clienteTipoDoc = 1; // DNI
                doc.clienteNumDoc = cliente.getDni();
                doc.clienteNombre = cliente.getNombresApellidos();
            } else {
                doc.clienteTipoDoc = -1; // sin documento
                doc.clienteNumDoc = "-";
                doc.clienteNombre = "CLIENTE VARIOS";
            }
            doc.fechaEmision = LocalDate.now().format(FMT_FECHA);
            doc.porcentajeIgv = tasa.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);
            doc.totalGravada = comp.getTotalGravado();
            doc.totalIgv = comp.getTotalIgv();
            doc.total = comp.getTotal();

            if (items != null) {
                for (ItemVenta it : items) {
                    BigDecimal precio = it.getPrecioUnitario();                    // IGV incluido
                    BigDecimal totalLinea = precio.multiply(BigDecimal.valueOf(it.getCantidad()));
                    BigDecimal baseLinea = totalLinea.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
                    BigDecimal igvLinea = totalLinea.subtract(baseLinea);
                    BigDecimal valorUnit = precio.divide(BigDecimal.ONE.add(tasa), 2, RoundingMode.HALF_UP);
                    doc.items.add(new ServicioFacturacion.Item(
                        it.getNombreProducto(), "P" + it.getIdProducto(), UNIDAD, it.getCantidad(),
                        valorUnit, precio, igvLinea, totalLinea));
                }
            }

            Respuesta r = ServicioFacturacion.emitir(cfg, doc);
            comp.setModo(ComprobanteElectronico.MODO_REAL);
            comp.setEstado(r.aceptado ? ComprobanteElectronico.ESTADO_ACEPTADO
                                      : ComprobanteElectronico.ESTADO_RECHAZADO);
            comp.setHash(vacioANull(r.hash));
            comp.setEnlacePdf(vacioANull(r.enlacePdf));
            comp.setEnlaceXml(vacioANull(r.enlaceXml));
            comp.setMensaje(recorta(r.mensaje, 300));
        } catch (IntegracionException e) {
            // Falla del proveedor: se registra como rechazado (reintentable), sin tocar la venta.
            comp.setModo(ComprobanteElectronico.MODO_REAL);
            comp.setEstado(ComprobanteElectronico.ESTADO_RECHAZADO);
            comp.setMensaje(recorta(e.getMessage(), 300));
        }
    }

    /** Simulación local: el comprobante queda emitido para la demo, sin llamar a SUNAT. */
    private static void simular(ComprobanteElectronico comp) {
        comp.setModo(ComprobanteElectronico.MODO_SIMULACION);
        comp.setEstado(ComprobanteElectronico.ESTADO_SIMULADO);
        comp.setHash(hashSimulado(comp));
        comp.setMensaje("Comprobante simulado localmente. Configura Nubefact para emitir ante SUNAT.");
    }

    private static String hashSimulado(ComprobanteElectronico c) {
        int h = (c.getSerie() + c.getNumero() + c.getTotal().toPlainString()).hashCode();
        return String.format("SIM-%08X", h & 0x7FFFFFFF);
    }

    // ── Configuración ────────────────────────────────────────────────────────

    private static boolean modoReal() {
        try {
            return BaseDAO.enTransaccion(conn ->
                ComprobanteElectronico.MODO_REAL.equalsIgnoreCase(valor(conn, "facturacion_modo", "SIMULACION")));
        } catch (Exception e) { return false; }
    }

    private static ServicioFacturacion.Config leerConfigNubefact() {
        try {
            return BaseDAO.enTransaccion(conn -> new ServicioFacturacion.Config(
                paramDAO.buscarValor(conn, "nubefact_url"),
                paramDAO.buscarValor(conn, "nubefact_token")));
        } catch (Exception e) {
            return new ServicioFacturacion.Config(null, null);
        }
    }

    private static BigDecimal tasaIgv() {
        try {
            return BaseDAO.enTransaccion(conn -> {
                String v = paramDAO.buscarValor(conn, "tasa_igv");
                return (v == null || v.isBlank()) ? IGV_DEFECTO : new BigDecimal(v.trim());
            });
        } catch (Exception e) { return IGV_DEFECTO; }
    }

    private static String valor(Connection conn, String clave, String porDefecto) throws SQLException {
        String v = paramDAO.buscarValor(conn, clave);
        return (v == null || v.isBlank()) ? porDefecto : v.trim();
    }

    private static String vacioANull(String s) { return (s == null || s.isBlank()) ? null : s; }
    private static String recorta(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}

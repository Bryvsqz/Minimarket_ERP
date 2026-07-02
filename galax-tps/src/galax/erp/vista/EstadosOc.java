package galax.erp.vista;

import galax.erp.dominio.OrdenCompra;
import galax.util.GalaxTheme;

import java.awt.Color;

/**
 * EstadosOc — etiquetas y colores de badge para los estados de la orden de compra
 * (paleta exacta de los mockups de compras). Lo comparten la lista de OCs, el
 * detalle tipo ticket y la worklist de recepción.
 */
final class EstadosOc {

    private EstadosOc() { }

    static String etiqueta(String estado) {
        switch (estado) {
            case OrdenCompra.BORRADOR:             return "Borrador";
            case OrdenCompra.PENDIENTE_APROBACION: return "Por aprobar";
            case OrdenCompra.APROBADA:             return "Aprobada";
            case OrdenCompra.ENVIADA:              return "Enviada";
            case OrdenCompra.RECIBIDA_PARCIAL:     return "Recibida parcial";
            case OrdenCompra.RECIBIDA_TOTAL:       return "Recibida";
            case OrdenCompra.RECHAZADA:            return "Rechazada";
            case OrdenCompra.ANULADA:              return "Anulada";
            default:                               return estado;
        }
    }

    static Color bg(String estado) {
        switch (estado) {
            case OrdenCompra.PENDIENTE_APROBACION: return new Color(0xFA, 0xEE, 0xDA);
            case OrdenCompra.APROBADA:
            case OrdenCompra.RECIBIDA_TOTAL:       return new Color(0xE6, 0xF2, 0xEB);
            case OrdenCompra.ENVIADA:              return new Color(0xEC, 0xEE, 0xF0);
            case OrdenCompra.RECIBIDA_PARCIAL:     return new Color(0xE8, 0xF1, 0xF8);
            case OrdenCompra.RECHAZADA:            return new Color(0xFB, 0xED, 0xED);
            default:                               return new Color(0xF1, 0xF2, 0xF4);
        }
    }

    static Color fg(String estado) {
        switch (estado) {
            case OrdenCompra.PENDIENTE_APROBACION: return new Color(0x85, 0x4F, 0x0B);
            case OrdenCompra.APROBADA:
            case OrdenCompra.RECIBIDA_TOTAL:       return new Color(0x1F, 0x6B, 0x3B);
            case OrdenCompra.ENVIADA:              return GalaxTheme.ACCION_SECUNDARIA;
            case OrdenCompra.RECIBIDA_PARCIAL:     return new Color(0x1B, 0x6C, 0xA8);
            case OrdenCompra.RECHAZADA:            return GalaxTheme.ACCION_PRIMARIA;
            case OrdenCompra.ANULADA:              return GalaxTheme.TEXTO_TERCIARIO;
            default:                               return GalaxTheme.TEXTO_SECUNDARIO;
        }
    }
}

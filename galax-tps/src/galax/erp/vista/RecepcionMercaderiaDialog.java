package galax.erp.vista;

import galax.erp.controlador.ComprasController;
import galax.erp.controlador.ComprasController.LineaRecepcion;
import galax.erp.controlador.ComprasController.ResultadoCompras;
import galax.erp.controlador.InventarioController;
import galax.erp.dominio.DetalleOrdenCompra;
import galax.erp.dominio.OrdenCompra;
import galax.erp.dominio.Producto;
import galax.util.GalaxTheme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * RecepcionMercaderiaDialog — registro de la recepción de mercadería contra una OC
 * (RF-COM-03), espejo de galax_recepcion_mercaderia.html. Modal; lo abre
 * RecepcionPanel (o la lista de órdenes) dentro de la shell.
 *
 * Prellenó cada línea con lo PENDIENTE (pedido − recibido); admite recepción parcial.
 * En perecibles exige n.° de lote y vencimiento (RF-INV-01). Al confirmar,
 * ComprasController.registrarRecepcion lo aplica TODO en una sola transacción:
 * entrada de stock (núcleo compartido con M2) + detalle de recepción +
 * cantidad_recibida + estado de la OC + cuenta por pagar si el proveedor es a crédito.
 */
public class RecepcionMercaderiaDialog extends JDialog {

    private final String token;
    private final OrdenCompra oc;
    private boolean registrado = false;

    private List<DetalleOrdenCompra> detalles;
    private List<Producto> productos;
    private JTextField[] txtCantidad;
    private JTextField[] txtLote;
    private JTextField[] txtVenc;
    private JTextField txtObservacion;
    private JTextField txtVencCxP;

    public RecepcionMercaderiaDialog(Window owner, String token, OrdenCompra oc, String nombreProv) {
        super(owner, "Registrar recepción — OC-" + oc.getId(), ModalityType.APPLICATION_MODAL);
        this.token     = token;
        this.oc        = oc;
        this.detalles  = ComprasController.listarDetallesOrden(token, oc.getId());
        this.productos = InventarioController.listarProductos(token);
        setSize(700, detalles.size() * 54 + 260);
        setResizable(false);
        setLocationRelativeTo(owner);
        getContentPane().setBackground(GalaxTheme.FONDO_PANEL);
        setLayout(new BorderLayout());
        add(construirCuerpo(nombreProv), BorderLayout.CENTER);
        add(construirBotones(), BorderLayout.SOUTH);
    }

    private JScrollPane construirCuerpo(String nombreProv) {
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(new EmptyBorder(16, 20, 8, 20));

        JLabel lblProv = new JLabel("Proveedor: " + nombreProv);
        lblProv.setFont(GalaxTheme.FUENTE_BODY);
        p.add(lblProv, BorderLayout.NORTH);

        // Líneas de recepción
        JPanel panelLineas = new JPanel(new GridBagLayout());
        panelLineas.setOpaque(false);
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.fill = GridBagConstraints.HORIZONTAL;

        // Encabezados
        String[] headers = {"Producto", "Pedido", "Recibe ahora", "N° Lote", "Vence (dd/MM/yyyy)"};
        int[] widths = {240, 60, 70, 110, 120};
        for (int c = 0; c < headers.length; c++) {
            g.gridx = c; g.gridy = 0; g.weightx = c == 0 ? 1.0 : 0;
            JLabel lbl = new JLabel(headers[c]);
            lbl.setFont(GalaxTheme.FUENTE_CAPTION);
            lbl.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            lbl.setPreferredSize(new Dimension(widths[c], 18));
            panelLineas.add(lbl, g);
        }

        txtCantidad = new JTextField[detalles.size()];
        txtLote     = new JTextField[detalles.size()];
        txtVenc     = new JTextField[detalles.size()];

        for (int i = 0; i < detalles.size(); i++) {
            DetalleOrdenCompra d = detalles.get(i);
            int pendiente = d.getCantidad() - d.getCantidadRecibida();
            String nombreProd = productos.stream()
                .filter(pr -> pr.getId() == d.getIdProducto())
                .findFirst().map(Producto::getNombre).orElse("ID " + d.getIdProducto());
            boolean esPerecible = productos.stream()
                .filter(pr -> pr.getId() == d.getIdProducto())
                .findFirst().map(Producto::isEsPerecible).orElse(false);

            g.gridy = i + 1;
            g.gridx = 0; g.weightx = 1.0;
            JLabel lblProd = new JLabel(nombreProd);
            lblProd.setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(lblProd, g);

            g.gridx = 1; g.weightx = 0;
            JLabel lblPedido = new JLabel(String.valueOf(d.getCantidad()) + " [+" + d.getCantidadRecibida() + "]");
            lblPedido.setFont(GalaxTheme.FUENTE_BODY);
            lblPedido.setForeground(GalaxTheme.TEXTO_SECUNDARIO);
            panelLineas.add(lblPedido, g);

            g.gridx = 2;
            txtCantidad[i] = new JTextField(String.valueOf(pendiente), 5);
            txtCantidad[i].setFont(GalaxTheme.FUENTE_BODY);
            panelLineas.add(txtCantidad[i], g);

            g.gridx = 3;
            txtLote[i] = new JTextField(esPerecible ? "" : "—", 8);
            txtLote[i].setFont(GalaxTheme.FUENTE_BODY);
            txtLote[i].setEnabled(esPerecible);
            panelLineas.add(txtLote[i], g);

            g.gridx = 4;
            txtVenc[i] = new JTextField(esPerecible ? "" : "—", 9);
            txtVenc[i].setFont(GalaxTheme.FUENTE_BODY);
            txtVenc[i].setEnabled(esPerecible);
            panelLineas.add(txtVenc[i], g);
        }

        // Observación + fecha vencimiento CxP
        g.gridy = detalles.size() + 2; g.gridx = 0; g.gridwidth = 2; g.weightx = 0;
        JLabel lblObs = new JLabel("Observación:");
        lblObs.setFont(GalaxTheme.FUENTE_BODY);
        panelLineas.add(lblObs, g);
        g.gridx = 2; g.gridwidth = 3; g.weightx = 1;
        txtObservacion = new JTextField();
        txtObservacion.setFont(GalaxTheme.FUENTE_BODY);
        panelLineas.add(txtObservacion, g);

        g.gridy = detalles.size() + 3; g.gridx = 0; g.gridwidth = 2; g.weightx = 0;
        JLabel lblVencCxP = new JLabel("Venc. CxP (dd/MM/yyyy):");
        lblVencCxP.setFont(GalaxTheme.FUENTE_BODY);
        panelLineas.add(lblVencCxP, g);
        g.gridx = 2; g.gridwidth = 2; g.weightx = 0;
        txtVencCxP = new JTextField(LocalDate.now().plusDays(30)
            .format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), 9);
        txtVencCxP.setFont(GalaxTheme.FUENTE_BODY);
        panelLineas.add(txtVencCxP, g);

        p.add(panelLineas, BorderLayout.CENTER);
        return new JScrollPane(p);
    }

    private JPanel construirBotones() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        p.setBackground(GalaxTheme.FONDO_PANEL);
        p.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, GalaxTheme.BORDE));
        JButton btnCancelar = GalaxTheme.botonGhost("Cancelar");
        btnCancelar.addActionListener(e -> dispose());
        JButton btnRegistrar = GalaxTheme.botonPrimario("Confirmar recepción");
        btnRegistrar.addActionListener(e -> registrar());
        p.add(btnCancelar);
        p.add(btnRegistrar);
        return p;
    }

    private void registrar() {
        List<LineaRecepcion> lineas = new ArrayList<>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        for (int i = 0; i < detalles.size(); i++) {
            DetalleOrdenCompra d = detalles.get(i);
            int cant;
            try { cant = Integer.parseInt(txtCantidad[i].getText().trim()); }
            catch (Exception ex) { cant = 0; }
            if (cant <= 0) continue;

            boolean esPerecible = productos.stream()
                .filter(p -> p.getId() == d.getIdProducto())
                .findFirst().map(Producto::isEsPerecible).orElse(false);

            String numeroLote = null;
            LocalDate fechaVenc = null;
            if (esPerecible) {
                numeroLote = txtLote[i].getText().trim();
                String strVenc = txtVenc[i].getText().trim();
                if (numeroLote.isEmpty() || strVenc.isEmpty()) {
                    JOptionPane.showMessageDialog(this,
                        "Producto perecible requiere número de lote y fecha de vencimiento.",
                        "Datos incompletos", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                try { fechaVenc = LocalDate.parse(strVenc, fmt); }
                catch (Exception ex) {
                    JOptionPane.showMessageDialog(this,
                        "Fecha de vencimiento inválida. Use dd/MM/yyyy.", "Error", JOptionPane.ERROR_MESSAGE);
                    return;
                }
            }

            Producto prod = productos.stream().filter(p -> p.getId() == d.getIdProducto())
                .findFirst().orElse(null);
            BigDecimal costo = prod != null && prod.getCostoPromedio().signum() > 0
                ? prod.getCostoPromedio() : d.getCostoUnitario();

            lineas.add(new LineaRecepcion(d.getId(), d.getIdProducto(), cant, costo, numeroLote, fechaVenc));
        }

        if (lineas.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Ingrese al menos una línea con cantidad > 0.");
            return;
        }

        LocalDate fechaVencCxP = null;
        try {
            String strVencCxP = txtVencCxP.getText().trim();
            if (!strVencCxP.isEmpty())
                fechaVencCxP = LocalDate.parse(strVencCxP, DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (Exception ignored) {}

        ResultadoCompras res = ComprasController.registrarRecepcion(
            token, oc.getId(), txtObservacion.getText(), lineas, fechaVencCxP);

        if (res.fueExitoso()) {
            registrado = true;
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Recepción registrada", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } else {
            JOptionPane.showMessageDialog(this, res.getMensaje(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean fueRegistrado() { return registrado; }
}

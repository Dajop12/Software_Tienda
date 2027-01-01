package vista.dialogos;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.Producto;
import dominio.Venta;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import servicio.Dinero;
import vista.componentes.*;

/** Cobro en un solo paso: cómo paga, con cuánto, y cuánto cambio hay que darle. */
public class CobrarDialogo extends Dialogo {
    private static final String[][] FORMAS = {
        {"CONTADO", "Efectivo", "banknote"}, {"TARJETA", "Tarjeta o transferencia", "credit-card"}, {"CREDITO", "Fiado", "hand-coins"}
    };
    private final String vendedor;
    private final List<Venta.Item> items;
    private final double total;
    private final CardLayout formas = new CardLayout();
    private final JPanel detalle = Ui.limpio(formas);
    private final JTextField recibe = Ui.campo("", "Escribe el monto");
    private final JLabel lblCambio = Ui.fuerte("", 26), lblCambioTxt = Ui.nota("");
    private final Ui.Tarjeta cajaCambio = new Ui.Tarjeta(new BorderLayout(10, 0), 14);
    private final JComboBox<Cliente> clientes = Ui.lista(new ArrayList<>());
    private final JLabel lblDeuda = Ui.nota(" ");
    private final JButton cobrar;
    private String forma = "CONTADO";
    private boolean vendido;

    public CobrarDialogo(Component padre, String vendedor, List<Venta.Item> items) {
        super(padre, "Cobrar", null, 520);
        this.vendedor = vendedor;
        this.items = items;
        this.total = items.stream().mapToDouble(Venta.Item::subtotal).sum();
        cobrar = Ui.grande(Ui.primario("Cobrar " + Dinero.fmt(total), "check"));

        JPanel cuenta = Ui.limpio(new BorderLayout());
        cuenta.add(Ui.nota("Total a pagar"), BorderLayout.NORTH);
        cuenta.add(Ui.fuerte(Dinero.fmt(total), 44), BorderLayout.CENTER);
        campoLibre(cuenta);

        JPanel botones = Ui.limpio(new GridLayout(1, 3, 10, 0));
        ButtonGroup grupo = new ButtonGroup();
        for (String[] f : FORMAS) {
            JToggleButton b = new JToggleButton("<html><div style='text-align:center'><b>" + f[1] + "</b></div></html>");
            b.setFont(Tema.negrita(15));
            b.setIcon(Iconos.de(f[2], 28, Tema.TEXTO));
            b.setSelectedIcon(Iconos.de(f[2], 28, Color.WHITE));
            b.setHorizontalTextPosition(SwingConstants.CENTER);
            b.setVerticalTextPosition(SwingConstants.BOTTOM);
            b.setIconTextGap(6);
            b.setPreferredSize(new Dimension(150, 96));
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.putClientProperty("FlatLaf.style", "arc:16; background:" + Tema.hex(Tema.HUNDIDO) + "; selectedBackground:"
                    + Tema.hex(Tema.PRIMARIO) + "; selectedForeground:#ffffff; hoverBackground:" + Tema.hex(Tema.PRIMARIO_SUAVE));
            b.getAccessibleContext().setAccessibleName(f[1]);
            b.setSelected(f[0].equals(forma));
            b.addActionListener(e -> elegir(f[0]));
            grupo.add(b);
            botones.add(b);
        }
        campoLibre(botones);
        detalle.add(efectivo(), "CONTADO");
        detalle.add(tarjeta(), "TARJETA");
        detalle.add(fiado(), "CREDITO");
        campoLibre(detalle);
        JButton volver = Ui.grande(Ui.secundario("Volver", "arrow-left"));
        botones(Ui.al(volver, this::dispose), Ui.al(cobrar, this::cobrar));
        pintarCambio();
        SwingUtilities.invokeLater(recibe::requestFocusInWindow);
    }

    /** true si la venta se completó. */
    public boolean ejecutar() { abrir(); return vendido; }

    private void elegir(String f) {
        forma = f;
        sinError();
        formas.show(detalle, f);
        pintarCambio();
        if (f.equals("CONTADO")) recibe.requestFocusInWindow();
    }

    private JPanel efectivo() {
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte("¿Con cuánto paga?", 16), 0);
        JPanel montos = Ui.limpio(new GridLayout(2, 3, 8, 8));
        montos.add(monto("Exacto", total));
        for (double m : Dinero.sugerencias(total, 5)) montos.add(monto(Dinero.fmt(m), m));
        c.mas(montos, 8);
        recibe.getAccessibleContext().setAccessibleName("¿Con cuánto paga?");
        Ui.alCambiar(recibe, this::pintarCambio);
        c.mas(recibe, 8);
        cajaCambio.add(lblCambioTxt, BorderLayout.WEST);
        lblCambio.setHorizontalAlignment(SwingConstants.RIGHT);
        cajaCambio.add(lblCambio, BorderLayout.CENTER);
        c.mas(cajaCambio, 12);
        return c;
    }

    private JButton monto(String t, double m) {
        return Ui.al(Ui.secundario(t, null), () -> { recibe.setText(Dinero.campo(m)); cobrar.requestFocusInWindow(); });
    }

    private JPanel tarjeta() {
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.parrafo("Haz el cobro en tu terminal o revisa que la transferencia haya llegado. Después pulsa Cobrar.", 500), 0);
        return c;
    }

    private JPanel fiado() {
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte("¿A quién le fías?", 16), 0);
        JPanel f = Ui.limpio(new BorderLayout(8, 0));
        f.add(clientes, BorderLayout.CENTER);
        f.add(Ui.al(Ui.secundario("Cliente nuevo", "user-plus"), () -> {
            Cliente n = ClienteDialogo.nuevo(this);
            if (n != null) { clientes.addItem(n); clientes.setSelectedItem(n); }
        }), BorderLayout.EAST);
        clientes.getAccessibleContext().setAccessibleName("Cliente");
        clientes.addActionListener(e -> pintarDeuda());
        GestorDatos.getInstancia().getClientes().stream()
                .sorted((a, b) -> a.getNombre().compareToIgnoreCase(b.getNombre())).forEach(clientes::addItem);
        clientes.setSelectedIndex(-1);
        clientes.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> j, Object v, int i, boolean sel, boolean foco) {
                return super.getListCellRendererComponent(j, v == null ? "Elige un cliente" : v, i, sel, foco);
            }
        });
        c.mas(f, 8).mas(lblDeuda, 10);
        return c;
    }

    private void pintarDeuda() {
        Cliente c = (Cliente) clientes.getSelectedItem();
        lblDeuda.setText(c == null ? " " : "Hoy debe " + Dinero.fmt(c.getDeuda()) + ". Con esta compra deberá " + Dinero.fmt(c.getDeuda() + total) + ".");
        sinError();
    }

    /** Efectivo recibido; vacío cuenta como pago exacto. NaN si no se entiende. */
    private double recibido() {
        if (recibe.getText().isBlank()) return total;
        try { return Dinero.leer(recibe.getText()); } catch (NumberFormatException e) { return Double.NaN; }
    }

    private void pintarCambio() {
        sinError();
        double r = recibido();
        boolean falta = r < total - 0.005, raro = Double.isNaN(r);
        Color bg = falta || raro ? Tema.ROJO_SUAVE : Tema.PRIMARIO_SUAVE;
        cajaCambio.color(bg, bg);
        lblCambioTxt.setText(raro ? "Escribe solo números" : falta ? "Todavía falta" : "Cambio que debes dar");
        lblCambioTxt.setForeground(Tema.TEXTO);
        lblCambio.setText(raro ? "" : Dinero.fmt(Math.abs(r - total)));
        lblCambio.setForeground(falta || raro ? Tema.ROJO : Tema.PRIMARIO_TXT);
        cobrar.setEnabled(!forma.equals("CONTADO") || !(falta || raro));
    }

    private void cobrar() {
        Cliente cli = (Cliente) clientes.getSelectedItem();
        if (forma.equals("CREDITO") && cli == null) { error("Elige a qué cliente le fías, o crea uno nuevo.", clientes); return; }
        cobrar.setEnabled(false);
        GestorDatos.ResultadoVenta r;
        try {
            r = GestorDatos.getInstancia().vender(vendedor, items, forma,
                    forma.equals("CREDITO") ? cli.getId() : "", forma.equals("CONTADO") ? recibido() : 0);
        } catch (IllegalStateException ex) {
            error(ex.getMessage(), null);
            return;
        }
        if (!r.ok) { error(r.mensaje, null); cobrar.setEnabled(true); return; }
        vendido = true;
        listo(r, cli);
    }

    /** Misma ventana, segundo paso: lo único que importa ahora es el cambio. */
    private void listo(GestorDatos.ResultadoVenta r, Cliente cli) {
        Venta v = r.venta;
        cuerpo.vaciar();
        Ui.Columna c = new Ui.Columna();
        JLabel ok = new JLabel(Iconos.de("circle-check", 64, Tema.PRIMARIO_TXT), SwingConstants.CENTER);
        String t = v.esCredito() ? "Anotado a " + cli.getNombre() : v.getCambio() > 0.005 ? "Dale de cambio" : "Cobrado, sin cambio";
        String grande = v.esCredito() ? Dinero.fmt(v.getTotal()) : v.getCambio() > 0.005 ? Dinero.fmt(v.getCambio()) : Dinero.fmt(v.getTotal());
        JLabel l1 = Ui.fuerte(t, 20), l2 = Ui.fuerte(grande, 52);
        l1.setHorizontalAlignment(SwingConstants.CENTER);
        l2.setHorizontalAlignment(SwingConstants.CENTER);
        c.mas(ok, 10).mas(l1, 12).mas(l2, 0);
        if (!r.alertas.isEmpty()) {
            List<String> n = new ArrayList<>();
            for (Producto p : r.alertas) n.add(p.getNombre() + " (" + (p.getStock() == 0 ? "se acabó" : "quedan " + p.getStock()) + ")");
            Ui.Tarjeta aviso = new Ui.Tarjeta(new BorderLayout(10, 0), 12).color(Tema.AMBAR_SUAVE, Tema.AMBAR_SUAVE);
            aviso.add(new JLabel(Iconos.de("triangle-alert", 20, Tema.AMBAR)), BorderLayout.WEST);
            aviso.add(Ui.etiqueta("<html><div style='width:330px'>Ya casi no hay: " + Ui.escapar(String.join(", ", n)) + "</div></html>",
                    Tema.fuente(15), Tema.AMBAR), BorderLayout.CENTER);
            c.mas(aviso, 18);
        }
        campoLibre(c);
        titulo("Venta lista");
        String ticket = Ticket.deVenta(v);
        botones(Ui.al(Ui.grande(Ui.secundario("Ticket", "printer")), () -> Ticket.imprimir(this, ticket)),
                Ui.al(Ui.grande(Ui.secundario("Factura", "receipt")), () -> Factura.hacer(this, v, true)),
                Ui.al(Ui.grande(Ui.primario("Nueva venta", "shopping-cart")), this::dispose));
        ajustar();
        getRootPane().getDefaultButton().requestFocusInWindow();
    }
}

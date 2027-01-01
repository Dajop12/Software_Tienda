package vista.dialogos;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.TurnoCaja;
import dominio.Venta;
import java.awt.*;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import servicio.ConfigTienda;
import servicio.Dinero;
import vista.componentes.Dialogo;
import vista.componentes.Tema;
import vista.componentes.Toast;
import vista.componentes.Ui;

/** Tickets de venta y de cierre: texto de 32 columnas, vista previa e impresión. */
public final class Ticket {
    private static final int ANCHO = 32;
    private static final String RAYA = "-".repeat(ANCHO) + "\n";

    private Ticket() {}

    private static String centro(String s) {
        StringBuilder sb = new StringBuilder();
        for (String l : partir(s, ANCHO)) sb.append(" ".repeat((ANCHO - l.length()) / 2)).append(l).append("\n");
        return sb.toString();
    }

    private static String par(String a, String b) {
        int hueco = ANCHO - a.length() - b.length();
        return hueco >= 1 ? a + " ".repeat(hueco) + b + "\n" : a + "\n" + " ".repeat(Math.max(0, ANCHO - b.length())) + b + "\n";
    }

    private static List<String> partir(String s, int n) {
        List<String> r = new ArrayList<>();
        String linea = "";
        for (String pal : s.trim().split("\\s+")) {
            while (pal.length() > n) { if (!linea.isEmpty()) { r.add(linea); linea = ""; } r.add(pal.substring(0, n)); pal = pal.substring(n); }
            if (linea.isEmpty()) linea = pal;
            else if (linea.length() + 1 + pal.length() <= n) linea += " " + pal;
            else { r.add(linea); linea = pal; }
        }
        if (!linea.isEmpty()) r.add(linea);
        return r;
    }

    private static String cabecera() {
        StringBuilder sb = new StringBuilder(centro(ConfigTienda.nombre().toUpperCase()));
        if (!ConfigTienda.direccion().isBlank()) sb.append(centro(ConfigTienda.direccion()));
        if (!ConfigTienda.telefono().isBlank()) sb.append(centro("Tel. " + ConfigTienda.telefono()));
        return sb.append(RAYA).toString();
    }

    private static String cajero(String username) {
        return GestorDatos.getInstancia().getUsuarios().stream().filter(u -> u.getUsername().equals(username))
                .map(dominio.Usuario::getNombre).findFirst().orElse(username);
    }

    public static String deVenta(Venta v) {
        StringBuilder sb = new StringBuilder(cabecera());
        sb.append("Folio: ").append(v.getFolio()).append("\nFecha: ").append(v.getFecha())
                .append("\nAtendió: ").append(cajero(v.getVendedor())).append("\n").append(RAYA);
        for (Venta.Item it : v.getItems()) {
            for (String l : partir(it.nombre, ANCHO)) sb.append(l).append("\n");
            sb.append(par("  " + it.cantidad + " x " + Dinero.fmt(it.precioUnit), Dinero.fmt(it.subtotal())));
        }
        sb.append(RAYA);
        double iva = ConfigTienda.iva();
        if (iva > 0) {
            double base = v.getTotal() / (1 + iva / 100);
            sb.append(par("Subtotal", Dinero.fmt(base)));
            sb.append(par("IVA " + Dinero.campo(iva) + "% incluido", Dinero.fmt(v.getTotal() - base)));
        }
        sb.append(par("TOTAL", Dinero.fmt(v.getTotal())));
        if (v.esCredito()) {
            Cliente c = GestorDatos.getInstancia().buscarCliente(v.getClienteId());
            sb.append("Fiado a: ").append(c == null ? "cliente" : c.getNombre()).append("\n");
        } else if (v.esEfectivo() && v.getRecibido() > 0) {
            sb.append(par("Efectivo", Dinero.fmt(v.getRecibido()))).append(par("Cambio", Dinero.fmt(v.getCambio())));
        } else if (!v.esEfectivo()) sb.append("Pago con tarjeta/transferencia\n");
        if (v.isCancelada()) sb.append(RAYA).append(centro("*** CANCELADA ***")).append(centro(v.getMotivoCancel()));
        sb.append(RAYA);
        if (!ConfigTienda.mensajeTicket().isBlank()) sb.append(centro(ConfigTienda.mensajeTicket()));
        return sb.toString();
    }

    public static String deCierre(TurnoCaja t, boolean jefe) {
        GestorDatos.ResumenTurno r = GestorDatos.getInstancia().resumenTurno(t);
        StringBuilder sb = new StringBuilder(cabecera()).append(centro("CIERRE DE CAJA"));
        sb.append("Cajero: ").append(cajero(t.getVendedor())).append("\nAbrió: ").append(t.getApertura())
                .append("\nCerró: ").append(t.getCierre()).append("\n").append(RAYA);
        sb.append(par("Ventas (" + r.numVentas() + ")", Dinero.fmt(t.getTotalVentas())));
        sb.append(par("  En efectivo", Dinero.fmt(r.efectivo()))).append(par("  Con tarjeta", Dinero.fmt(r.tarjeta())))
                .append(par("  Fiado", Dinero.fmt(r.fiado())));
        if (jefe) sb.append(par("Ganancia", Dinero.fmt(t.getTotalGanancia())));
        sb.append(RAYA).append(par("Dinero inicial", Dinero.fmt(t.getFondoInicial())))
                .append(par("+ Ventas en efectivo", Dinero.fmt(r.efectivo())))
                .append(par("+ Pagos de fiado", Dinero.fmt(r.abonos())));
        if (r.devoluciones() > 0) sb.append(par("- Devoluciones", Dinero.fmt(r.devoluciones())));
        sb.append(par("Debía haber", Dinero.fmt(t.getEfectivoEsperado()))).append(par("Se contó", Dinero.fmt(t.getEfectivoContado())));
        sb.append(par(diferencia(t.getDiferencia()), Dinero.fmt(Math.abs(t.getDiferencia())))).append(RAYA);
        return sb.toString();
    }

    public static String diferencia(double d) { return Math.abs(d) < 0.005 ? "Cuadra" : d > 0 ? "Sobra" : "Falta"; }

    public static String deReporte() { return cabecera() + GestorDatos.getInstancia().reporteDiaTicket(); }

    /** Vista previa en "papel" con botón para imprimir. */
    public static void mostrar(Component padre, String titulo, String ticket) {
        Dialogo d = new Dialogo(padre, titulo, null, 340);
        JPanel cuerpo = Ui.limpio(new BorderLayout());
        cuerpo.add(papel(ticket));
        d.campoLibre(cuerpo);
        d.botones(Ui.al(Ui.secundario("Cerrar", null), d::dispose), Ui.al(Ui.primario("Imprimir", "printer"), () -> imprimir(d, ticket)));
        d.abrir();
    }

    public static JComponent papel(String ticket) {
        JTextArea a = new JTextArea(ticket.stripTrailing());
        a.setEditable(false);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
        a.setBackground(new Color(0xFFFDF6));
        a.setForeground(Tema.TINTA);
        a.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Tema.BORDE), Ui.margen(18, 20, 18)));
        return a;
    }

    public static void imprimir(Component padre, String ticket) {
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setJobName("Ticket");
            String[] lineas = ticket.split("\n");
            job.setPrintable((g, pf, pagina) -> {
                Graphics2D g2 = (Graphics2D) g;
                g2.translate(pf.getImageableX(), pf.getImageableY());
                // Ajusta la letra al ancho del papel (58 mm, 80 mm u hoja)
                Font f = new Font(Font.MONOSPACED, Font.PLAIN, 10);
                double w = g2.getFontMetrics(f).stringWidth("0".repeat(ANCHO));
                f = f.deriveFont((float) Math.min(10, 10 * pf.getImageableWidth() / w));
                g2.setFont(f);
                FontMetrics fm = g2.getFontMetrics();
                int porPagina = Math.max(1, (int) (pf.getImageableHeight() / fm.getHeight()));
                if (pagina * porPagina >= lineas.length) return Printable.NO_SUCH_PAGE;
                int y = fm.getAscent();
                for (int i = pagina * porPagina; i < Math.min(lineas.length, (pagina + 1) * porPagina); i++) {
                    g2.drawString(lineas[i], 0, y);
                    y += fm.getHeight();
                }
                return Printable.PAGE_EXISTS;
            });
            if (job.printDialog()) {
                job.print();
                Toast.exito(padre, "Enviado a la impresora.");
            }
        } catch (Exception ex) {
            Toast.error(padre, "No se pudo imprimir. Revisa que la impresora esté encendida y conectada.");
        }
    }
}

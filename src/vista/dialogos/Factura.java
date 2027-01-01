package vista.dialogos;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.Venta;
import java.awt.*;
import java.awt.font.FontRenderContext;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.awt.print.PrinterJob;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.DeflaterOutputStream;
import javax.swing.*;
import servicio.Bitacora;
import servicio.ConfigTienda;
import servicio.Dinero;
import vista.componentes.Dialogo;
import vista.componentes.Tema;
import vista.componentes.Toast;
import vista.componentes.Ui;

/** Factura de una venta en hoja completa: vista previa, impresión y PDF salen del mismo dibujo. */
public final class Factura {
    /** Hoja carta en puntos (1/72 de pulgada). El contenido siempre se dibuja a 540 de ancho y se escala al papel. */
    private static final int HOJA_W = 612, HOJA_H = 792, MARGEN = 36, ANCHO = HOJA_W - 2 * MARGEN;
    private static final double ALTO = HOJA_H - 2 * MARGEN;
    private static final Color TINTA = Tema.TINTA, GRIS = new Color(0x566860), RAYA = new Color(0xC9D3CC),
            VERDE = new Color(0x0B7A4B), ROJO = new Color(0xB3261E);
    private static final int COL_CANT = 320, COL_PRECIO = 430;
    // Medidas iguales en pantalla, impresora y PDF
    private static final FontRenderContext FRC = new FontRenderContext(null, true, true);

    private final Venta v;

    public Factura(Venta v) { this.v = v; }

    // ---------- flujo ----------
    /** Pide a nombre de quién va, guarda ese dato en la venta y abre la vista previa. */
    public static void hacer(Component padre, Venta v, boolean puedeEditar) {
        if (puedeEditar && !pedirDatos(padre, v)) return;
        new Factura(v).mostrar(padre);
    }

    private static boolean pedirDatos(Component padre, Venta v) {
        boolean[] ok = {false};
        Cliente c = v.getClienteId().isEmpty() ? null : GestorDatos.getInstancia().buscarCliente(v.getClienteId());
        Dialogo d = new Dialogo(padre, "¿A nombre de quién?", "Si el cliente no quiere dar sus datos, déjalo vacío.", 420);
        JTextField nombre = Ui.campo(v.getFacturaNombre().isEmpty() && c != null ? c.getNombre() : v.getFacturaNombre(), "Consumidor final");
        JTextField doc = Ui.campo(v.getFacturaDocumento(), "Opcional"), dir = Ui.campo(v.getFacturaDireccion(), "Opcional");
        d.campo("Nombre o empresa", nombre, null).campo("Cédula o NIT", doc, null).campo("Dirección", dir, null);
        d.confirmarCon(Ui.primario("Ver factura", "receipt"), () -> {
            v.setFactura(nombre.getText(), doc.getText(), dir.getText());
            GestorDatos.getInstancia().guardarTodo();
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        return ok[0];
    }

    private void mostrar(Component padre) {
        Dialogo d = new Dialogo(padre, "Factura", null, 560);
        Ui.Columna hojas = new Ui.Columna();
        for (int i = 0; i < paginas(ALTO).size(); i++) hojas.mas(new Hoja(i), i == 0 ? 0 : 14);
        d.campoLibre(hojas);
        d.botones(Ui.al(Ui.secundario("Cerrar", null), d::dispose),
                Ui.al(Ui.secundario("Guardar PDF", "download"), () -> guardarPdf(d)),
                Ui.al(Ui.primario("Imprimir", "printer"), () -> imprimir(d)));
        d.abrir();
    }

    private final class Hoja extends JPanel {
        private final int pagina;
        Hoja(int pagina) {
            this.pagina = pagina;
            setBackground(Color.WHITE);
            setBorder(BorderFactory.createLineBorder(Tema.BORDE));
            setPreferredSize(new Dimension(560, 560 * HOJA_H / HOJA_W));
            getAccessibleContext().setAccessibleName("Factura " + v.getFolio() + ", hoja " + (pagina + 1));
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            double e = (double) getWidth() / HOJA_W;
            g2.scale(e, e);
            g2.translate(MARGEN, MARGEN);
            dibujar(g2, pagina, ALTO);
            g2.dispose();
        }
    }

    private void imprimir(Component padre) {
        try {
            PrinterJob job = PrinterJob.getPrinterJob();
            job.setJobName("Factura " + v.getFolio());
            PageFormat hoja = job.defaultPage();
            Paper p = hoja.getPaper();
            double m = Math.min(MARGEN, p.getWidth() * .06); // margen chico para aprovechar el papel
            p.setImageableArea(m, m, p.getWidth() - 2 * m, p.getHeight() - 2 * m);
            hoja.setPaper(p);
            job.setPrintable((g, pf, pagina) -> {
                double e = pf.getImageableWidth() / ANCHO, alto = pf.getImageableHeight() / e;
                if (pagina >= paginas(alto).size()) return Printable.NO_SUCH_PAGE;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.translate(pf.getImageableX(), pf.getImageableY());
                g2.scale(e, e);
                dibujar(g2, pagina, alto);
                g2.dispose();
                return Printable.PAGE_EXISTS;
            }, job.validatePage(hoja));
            if (job.printDialog()) {
                job.print();
                Bitacora.registrar("Factura impresa: " + v.getFolio());
                Toast.exito(padre, "Enviada a la impresora.");
            }
        } catch (Exception ex) {
            Toast.error(padre, "No se pudo imprimir. Revisa la impresora, o usa Guardar PDF.");
        }
    }

    private void guardarPdf(Component padre) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File("factura-" + v.getFolio() + ".pdf"));
        if (fc.showSaveDialog(padre) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile();
        if (!f.getName().toLowerCase().endsWith(".pdf")) f = new File(f.getPath() + ".pdf");
        if (f.exists() && !Dialogo.confirmar(padre, "¿Reemplazar el archivo?", "Ya existe " + f.getName() + " en esa carpeta.", "Reemplazar")) return;
        try {
            escribirPdf(f.toPath());
            Bitacora.registrar("Factura en PDF: " + v.getFolio());
            Toast.exito(padre, "Guardada: " + f.getName());
        } catch (IOException ex) { Toast.error(padre, "No se pudo guardar. Prueba en otra carpeta."); }
    }

    // ---------- dibujo ----------
    private record Renglon(List<String> nombre, Venta.Item item) {
        double alto() { return nombre.size() * 14 + 12; }
    }

    /** Reparte los productos en hojas; la última deja sitio para los totales. */
    private List<List<Renglon>> paginas(double alto) {
        List<List<Renglon>> r = new ArrayList<>();
        List<Renglon> hoja = new ArrayList<>();
        double y = altoCabecera(0), pie = 24;
        for (Venta.Item it : v.getItems()) {
            Renglon x = new Renglon(partir(it.nombre, Tema.fuente(11), COL_CANT - 50), it);
            if (!hoja.isEmpty() && y + x.alto() > alto - pie) { r.add(hoja); hoja = new ArrayList<>(); y = altoCabecera(r.size()); }
            hoja.add(x);
            y += x.alto();
        }
        r.add(hoja);
        if (y + altoTotales() > alto - pie) r.add(new ArrayList<>());
        return r;
    }

    private List<String> datosTienda() {
        List<String> l = new ArrayList<>();
        if (!ConfigTienda.documento().isBlank()) l.add("NIT " + ConfigTienda.documento());
        if (!ConfigTienda.direccion().isBlank()) l.addAll(partir(ConfigTienda.direccion(), Tema.fuente(10), 300));
        if (!ConfigTienda.telefono().isBlank()) l.add("Tel. " + ConfigTienda.telefono());
        return l;
    }

    private List<String> datosCliente() {
        List<String> l = new ArrayList<>();
        if (!v.getFacturaDocumento().isEmpty()) l.add("Cédula o NIT: " + v.getFacturaDocumento());
        if (!v.getFacturaDireccion().isEmpty()) l.addAll(partir(v.getFacturaDireccion(), Tema.fuente(11), 300));
        return l;
    }

    private List<String> nombreTienda() { return partir(ConfigTienda.nombre(), Tema.negrita(22), 320); }
    private List<String> nombreCliente() {
        return partir(v.getFacturaNombre().isEmpty() ? "Consumidor final" : v.getFacturaNombre(), Tema.negrita(13), 320);
    }

    private double altoEncabezado() { return Math.max(74, 18 + nombreTienda().size() * 26 + datosTienda().size() * 14 + 10); }
    private double altoCabecera(int pagina) {
        return pagina > 0 ? 62 : altoEncabezado() + Math.max(62, 30 + nombreCliente().size() * 16 + datosCliente().size() * 14 + 16) + 26;
    }

    private double altoTotales() {
        return 130 + (ConfigTienda.iva() > 0 ? 34 : 0) + partir(ConfigTienda.mensajeTicket(), Tema.fuente(11), ANCHO).size() * 15;
    }

    private void dibujar(Graphics2D g, int pagina, double alto) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        List<List<Renglon>> ps = paginas(alto);
        g.setColor(VERDE);
        g.fill(new Rectangle2D.Double(0, 0, ANCHO, 4));
        if (pagina == 0) encabezado(g);
        else {
            izq(g, ConfigTienda.nombre(), 0, 26, Tema.negrita(12), TINTA);
            der(g, "Factura " + v.getFolio(), ANCHO, 26, Tema.fuente(11), GRIS);
        }
        double y = altoCabecera(pagina);
        if (!ps.get(pagina).isEmpty()) {
            Font t = Tema.negrita(10);
            izq(g, "Producto", 0, y - 9, t, GRIS);
            der(g, "Cantidad", COL_CANT, y - 9, t, GRIS);
            der(g, "Precio", COL_PRECIO, y - 9, t, GRIS);
            der(g, "Importe", ANCHO, y - 9, t, GRIS);
            raya(g, 0, y);
        }
        for (Renglon r : ps.get(pagina)) {
            double b = y + 17;
            for (int i = 0; i < r.nombre.size(); i++) izq(g, r.nombre.get(i), 0, b + i * 14, Tema.fuente(11), TINTA);
            der(g, String.valueOf(r.item.cantidad), COL_CANT, b, Tema.fuente(11), TINTA);
            der(g, Dinero.fmt(r.item.precioUnit), COL_PRECIO, b, Tema.fuente(11), TINTA);
            der(g, Dinero.fmt(r.item.subtotal()), ANCHO, b, Tema.negrita(11), TINTA);
            y += r.alto();
            raya(g, 0, y);
        }
        if (pagina == ps.size() - 1) totales(g, y);
        if (ps.size() > 1) der(g, "Hoja " + (pagina + 1) + " de " + ps.size(), ANCHO, alto - 4, Tema.fuente(9), GRIS);
    }

    private void encabezado(Graphics2D g) {
        double y = 36;
        for (String l : nombreTienda()) { izq(g, l, 0, y, Tema.negrita(22), TINTA); y += 26; }
        y -= 8;
        for (String l : datosTienda()) { izq(g, l, 0, y, Tema.fuente(10), GRIS); y += 14; }
        der(g, "Factura de compra", ANCHO, 34, Tema.negrita(16), VERDE);
        der(g, "N.º " + v.getFolio(), ANCHO, 52, Tema.negrita(11), TINTA);
        String f = v.getFecha();
        der(g, f.length() < 16 ? f : f.substring(8, 10) + "/" + f.substring(5, 7) + "/" + f.substring(0, 4) + " " + f.substring(11), ANCHO, 67, Tema.fuente(10), GRIS);

        double base = altoEncabezado();
        raya(g, 0, base);
        izq(g, "Cliente", 0, base + 18, Tema.fuente(10), GRIS);
        y = base + 35;
        for (String l : nombreCliente()) { izq(g, l, 0, y, Tema.negrita(13), TINTA); y += 16; }
        for (String l : datosCliente()) { izq(g, l, 0, y, Tema.fuente(11), TINTA); y += 14; }
        der(g, "Forma de pago", ANCHO, base + 18, Tema.fuente(10), GRIS);
        der(g, v.esCredito() ? "Fiado" : v.esEfectivo() ? "Efectivo" : "Tarjeta o transferencia", ANCHO, base + 35, Tema.negrita(13), TINTA);
        if (v.isCancelada()) der(g, "CANCELADA", ANCHO, base + 54, Tema.negrita(14), ROJO);
    }

    private void totales(Graphics2D g, double y) {
        double iva = ConfigTienda.iva();
        y += 24;
        if (iva > 0) {
            double base = v.getTotal() / (1 + iva / 100);
            y = total(g, "Subtotal", base, y);
            y = total(g, "IVA " + Dinero.campo(iva) + "% incluido", v.getTotal() - base, y);
        }
        raya(g, COL_CANT - 20, y - 6);
        y += 20;
        izq(g, "Total", COL_CANT - 20, y, Tema.negrita(18), TINTA);
        der(g, Dinero.fmt(v.getTotal()), ANCHO, y, Tema.negrita(18), VERDE);
        y += 34;
        izq(g, "Te atendió " + Ticket.cajero(v.getVendedor()), 0, y, Tema.fuente(10), GRIS);
        y += 24;
        for (String l : partir(ConfigTienda.mensajeTicket(), Tema.fuente(11), ANCHO)) { izq(g, l, 0, y, Tema.fuente(11), TINTA); y += 15; }
    }

    private static double total(Graphics2D g, String que, double monto, double y) {
        izq(g, que, COL_CANT - 20, y, Tema.fuente(11), GRIS);
        der(g, Dinero.fmt(monto), ANCHO, y, Tema.fuente(11), TINTA);
        return y + 17;
    }

    private static double medir(String s, Font f) { return f.getStringBounds(s, FRC).getWidth(); }

    private static void izq(Graphics2D g, String s, double x, double y, Font f, Color c) {
        g.setFont(f);
        g.setColor(c);
        g.drawString(s, (float) x, (float) y);
    }

    private static void der(Graphics2D g, String s, double x, double y, Font f, Color c) { izq(g, s, x - medir(s, f), y, f, c); }

    private static void raya(Graphics2D g, double x, double y) {
        g.setColor(RAYA);
        g.fill(new Rectangle2D.Double(x, y, ANCHO - x, .7));
    }

    private static List<String> partir(String s, Font f, double ancho) {
        List<String> r = new ArrayList<>();
        String linea = "";
        for (String pal : s.trim().split("\\s+")) {
            if (!linea.isEmpty() && medir(linea + " " + pal, f) > ancho) { r.add(linea); linea = ""; }
            linea = linea.isEmpty() ? pal : linea + " " + pal;
            while (medir(linea, f) > ancho && linea.length() > 1) { // palabra más larga que la columna
                int n = linea.length() - 1;
                while (n > 1 && medir(linea.substring(0, n), f) > ancho) n--;
                r.add(linea.substring(0, n));
                linea = linea.substring(n);
            }
        }
        if (!linea.isEmpty()) r.add(linea);
        return r;
    }

    // ---------- PDF ----------
    /** PDF mínimo con cada hoja como imagen a 200 ppp; así no hace falta otra librería. Devuelve cuántas hojas son. */
    public int escribirPdf(Path destino) throws IOException {
        int n = paginas(ALTO).size(), w = HOJA_W * 200 / 72, h = HOJA_H * 200 / 72;
        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        List<Integer> pos = new ArrayList<>();
        texto(pdf, "%PDF-1.4\n");
        objeto(pdf, pos, "<< /Type /Catalog /Pages 2 0 R >>", null);
        StringBuilder hijos = new StringBuilder();
        for (int i = 0; i < n; i++) hijos.append(3 + i * 3).append(" 0 R ");
        objeto(pdf, pos, "<< /Type /Pages /Count " + n + " /Kids [" + hijos + "] >>", null);
        for (int i = 0; i < n; i++) {
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, w, h);
            g.scale((double) w / HOJA_W, (double) h / HOJA_H);
            g.translate(MARGEN, MARGEN);
            dibujar(g, i, ALTO);
            g.dispose();
            int[] px = img.getRGB(0, 0, w, h, null, 0, w);
            byte[] rgb = new byte[px.length * 3];
            for (int k = 0, j = 0; k < px.length; k++) { rgb[j++] = (byte) (px[k] >> 16); rgb[j++] = (byte) (px[k] >> 8); rgb[j++] = (byte) px[k]; }
            ByteArrayOutputStream z = new ByteArrayOutputStream();
            try (DeflaterOutputStream def = new DeflaterOutputStream(z)) { def.write(rgb); }
            int o = 3 + i * 3;
            objeto(pdf, pos, "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + HOJA_W + " " + HOJA_H + "] /Contents " + (o + 1)
                    + " 0 R /Resources << /XObject << /H " + (o + 2) + " 0 R >> >> >>", null);
            byte[] orden = ("q " + HOJA_W + " 0 0 " + HOJA_H + " 0 0 cm /H Do Q").getBytes(StandardCharsets.US_ASCII);
            objeto(pdf, pos, "<< /Length " + orden.length + " >>", orden);
            objeto(pdf, pos, "<< /Type /XObject /Subtype /Image /Width " + w + " /Height " + h
                    + " /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode /Length " + z.size() + " >>", z.toByteArray());
        }
        int xref = pdf.size();
        texto(pdf, "xref\n0 " + (pos.size() + 1) + "\n0000000000 65535 f \n");
        for (int p : pos) texto(pdf, "0".repeat(10 - String.valueOf(p).length()) + p + " 00000 n \n");
        texto(pdf, "trailer\n<< /Size " + (pos.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + xref + "\n%%EOF\n");
        Files.write(destino, pdf.toByteArray());
        return n;
    }

    private static void texto(ByteArrayOutputStream o, String s) { o.writeBytes(s.getBytes(StandardCharsets.US_ASCII)); }

    private static void objeto(ByteArrayOutputStream o, List<Integer> pos, String dic, byte[] datos) {
        pos.add(o.size());
        texto(o, pos.size() + " 0 obj\n" + dic + "\n");
        if (datos != null) { texto(o, "stream\n"); o.writeBytes(datos); texto(o, "\nendstream\n"); }
        texto(o, "endobj\n");
    }
}

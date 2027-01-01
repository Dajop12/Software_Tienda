package vista.pantallas;

import datos.GestorDatos;
import dominio.Producto;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import servicio.ConfigTienda;
import servicio.Dinero;
import vista.MainFrame;
import vista.componentes.*;

/** Lo primero que se ve: qué hacer ahora, cómo va el día y qué necesita atención. */
public class InicioPantalla extends Pantalla {
    private final Ui.Columna cuerpo = new Ui.Columna();

    public InicioPantalla(MainFrame app) {
        super(app, null, null);
        add(Ui.scroll(Dialogo.ajustado(cuerpo)), BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        GestorDatos g = GestorDatos.getInstancia();
        cuerpo.vaciar();
        int h = LocalTime.now().getHour();
        String saludo = h < 12 ? "Buenos días" : h < 19 ? "Buenas tardes" : "Buenas noches";
        String fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", Locale.forLanguageTag("es")));
        cuerpo.mas(Ui.fuerte(saludo + ", " + yo.getNombre().split("\\s+")[0], 30), 0);
        cuerpo.mas(Ui.nota(Character.toUpperCase(fecha.charAt(0)) + fecha.substring(1)), 2);

        if (yo.esAdmin() && !"si".equals(ConfigTienda.get("guia_oculta", ""))) {
            JComponent guia = guia(g);
            if (guia != null) cuerpo.mas(guia, 18);
        }
        cuerpo.mas(accesos(), 18);

        JPanel cifras = Ui.limpio(new GridLayout(1, 0, 14, 0));
        long n = g.getVentas().stream().filter(v -> !v.isCancelada() && v.getFecha().startsWith(LocalDate.now().toString())).count();
        cifras.add(cifra("Vendido hoy", Dinero.fmt(g.ventasHoy()), n == 1 ? "1 venta" : n + " ventas"));
        if (yo.esAdmin()) {
            cifras.add(cifra("Ganancia de hoy", Dinero.fmt(g.gananciaHoy()), "Lo vendido menos lo que te costó"));
            long deben = g.getClientes().stream().filter(c -> c.getDeuda() > 0.005).count();
            cifras.add(cifra("Te deben", Dinero.fmt(g.deudasTotales()), deben == 1 ? "1 cliente" : deben + " clientes"));
        }
        cuerpo.mas(cifras, 14);

        JPanel abajo = Ui.limpio(new GridLayout(1, 2, 14, 0));
        Ui.Tarjeta semana = new Ui.Tarjeta(new BorderLayout(0, 10), 20);
        semana.add(Ui.fuerte("Ventas de la semana", 18), BorderLayout.NORTH);
        semana.add(new Grafica(g.ventasUltimos7Dias()), BorderLayout.CENTER);
        abajo.add(semana);
        abajo.add(pendientes(g));
        cuerpo.mas(abajo, 14);
        cuerpo.revalidate();
        cuerpo.repaint();
    }

    private JPanel accesos() {
        JPanel p = Ui.limpio(new GridLayout(1, 0, 14, 0));
        if (yo.puedeVender()) p.add(acceso("Vender", "Cobrar a un cliente", "shopping-cart", true, () -> app.mostrar("VENDER")));
        if (yo.esAdmin()) p.add(acceso("Agregar producto", "Algo nuevo para vender", "plus", false, app::nuevoProducto));
        else p.add(acceso("Ver productos", "Precios y existencias", "package", false, () -> app.mostrar("PRODUCTOS")));
        if (yo.puedeVender()) p.add(acceso("Recibir pago", "Un cliente paga su fiado", "hand-coins", false, () -> app.mostrar("CLIENTES")));
        else p.add(acceso("Ver ventas", "Lo que se ha vendido", "receipt", false, () -> app.mostrar("VENTAS")));
        return p;
    }

    private static JButton acceso(String t, String ayuda, String icono, boolean principal, Runnable r) {
        Color fg = principal ? Color.WHITE : Tema.TEXTO;
        JButton b = Ui.al(principal ? Ui.primario("", null) : Ui.secundario("", null), r);
        b.setText("<html><b style='font-size:15px'>" + t + "</b><br><span style='font-weight:normal;font-size:11px;color:"
                + Tema.hex(principal ? new Color(0xDDF3E8) : Tema.TEXTO_SEC) + "'>" + ayuda + "</span></html>");
        b.setIcon(Iconos.de(icono, 36, principal ? Tema.SOL : Tema.PRIMARIO_TXT));
        b.setIconTextGap(16);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setForeground(fg);
        b.setMargin(new Insets(20, 20, 20, 16));
        b.getAccessibleContext().setAccessibleName(t);
        return b;
    }

    private static JPanel cifra(String t, String valor, String pie) {
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.nota(t), 0).mas(Ui.fuerte(valor, 30), 2).mas(Ui.nota(pie), 2);
        Ui.Tarjeta k = new Ui.Tarjeta(new BorderLayout(), 20);
        k.add(c, BorderLayout.NORTH);
        return k;
    }

    /** Primeros pasos: desaparece sola al completarse. */
    private JComponent guia(GestorDatos g) {
        boolean[] hecho = {ConfigTienda.tieneNombre(), !g.getProductos().isEmpty(), !g.getTurnos().isEmpty(),
                g.getVentas().stream().anyMatch(v -> v.getFolio().startsWith("T-"))};
        String[][] pasos = {{"Ponle nombre a tu tienda", "AJUSTES"}, {"Agrega tus productos", "PRODUCTOS"}, {"Abre la caja", "VENDER"}, {"Haz tu primera venta", "VENDER"}};
        int listos = 0, siguiente = -1;
        for (int i = 0; i < 4; i++) { if (hecho[i]) listos++; else if (siguiente < 0) siguiente = i; }
        if (listos == 4) return null;
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(16, 14), 20).color(Tema.AMBAR_SUAVE, Tema.AMBAR_SUAVE);
        JPanel cab = Ui.limpio(new BorderLayout());
        cab.add(Ui.fuerte("Primeros pasos: llevas " + listos + " de 4", 18), BorderLayout.WEST);
        JButton x = Ui.icono("x", "Ocultar esta guía");
        x.setContentAreaFilled(false);
        x.setBorderPainted(false);
        x.setMargin(new Insets(2, 2, 2, 2));
        x.addActionListener(e -> { ConfigTienda.set("guia_oculta", "si"); ConfigTienda.guardar(); refrescar(); });
        cab.add(x, BorderLayout.EAST);
        t.add(cab, BorderLayout.NORTH);
        JPanel fila = Ui.limpio(new GridLayout(1, 4, 10, 0));
        for (int i = 0; i < 4; i++) {
            String destino = pasos[i][1];
            JButton b = Ui.al(i == siguiente ? Ui.primario("", null) : Ui.secundario("", null), () -> app.mostrar(destino));
            b.setText("<html><b>" + pasos[i][0] + "</b></html>");
            b.setHorizontalAlignment(SwingConstants.LEFT);
            if (hecho[i]) {
                b.setIcon(Iconos.de("circle-check", 24, Tema.PRIMARIO_TXT));
                b.setDisabledIcon(Iconos.de("circle-check", 24, Tema.PRIMARIO_TXT));
                b.setEnabled(false);
            } else b.setIcon(Iconos.de("chevron-right", 24, i == siguiente ? Color.WHITE : Tema.TEXTO_SEC));
            fila.add(b);
        }
        t.add(fila, BorderLayout.CENTER);
        return t;
    }

    private JPanel pendientes(GestorDatos g) {
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(0, 10), 20);
        t.add(Ui.fuerte("Necesita tu atención", 18), BorderLayout.NORTH);
        Ui.Columna c = new Ui.Columna();
        int n = 0;
        List<Producto> vencen = g.proximosAVencer(7);
        List<Producto> bajos = g.productosStockBajo().stream().filter(p -> !vencen.contains(p)).sorted((a, b) -> a.getStock() - b.getStock()).toList();
        // Reparte los 5 lugares para que ni faltantes ni vencimientos se tapen entre sí
        int cupoVencen = Math.min(vencen.size(), Math.max(2, 5 - bajos.size()));
        for (Producto p : vencen.subList(0, Math.min(cupoVencen, 5))) {
            long d = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(p.getFechaVence().trim()));
            String txt = d < 0 ? "Ya venció" : d == 0 ? "Vence hoy" : d == 1 ? "Vence mañana" : "Vence en " + d + " días";
            c.mas(aviso(p, txt, d <= 0), n++ == 0 ? 0 : 4);
        }
        for (Producto p : bajos) {
            if (n >= 5) break;
            c.mas(aviso(p, p.getStock() == 0 ? "Se acabó" : "Quedan " + p.getStock(), p.getStock() == 0), n++ == 0 ? 0 : 4);
        }
        if (n == 0) t.add(Ui.vacio("circle-check", "Todo en orden", "No falta nada ni hay productos por vencer.", null), BorderLayout.CENTER);
        else {
            t.add(c, BorderLayout.CENTER);
            int resto = bajos.size() + vencen.size() - n;
            if (resto > 0) t.add(Ui.al(Ui.secundario("Ver " + resto + " más", null), () -> app.mostrar("PRODUCTOS")), BorderLayout.SOUTH);
        }
        return t;
    }

    private JComponent aviso(Producto p, String txt, boolean grave) {
        JButton b = Ui.al(Ui.secundario("", null), () -> app.verProducto(p));
        b.setLayout(new BorderLayout(12, 0));
        b.setMargin(new Insets(8, 10, 8, 12));
        b.setBorderPainted(false);
        b.add(new JLabel(Iconos.producto(p, 24)), BorderLayout.WEST);
        b.add(Ui.fuerte(p.getNombre(), 15), BorderLayout.CENTER);
        b.add(Ui.pastilla(txt, grave ? Tema.ROJO : Tema.AMBAR, grave ? Tema.ROJO_SUAVE : Tema.AMBAR_SUAVE), BorderLayout.EAST);
        b.getAccessibleContext().setAccessibleName(p.getNombre() + ": " + txt);
        b.setPreferredSize(new Dimension(100, 44));
        return b;
    }

    /** Barras de los últimos 7 días; hoy resaltado. */
    static class Grafica extends JPanel {
        private final double[] datos;
        private int sobre = -1;

        Grafica(double[] datos) {
            this.datos = datos;
            setOpaque(false);
            setPreferredSize(new Dimension(300, 230));
            StringBuilder sb = new StringBuilder("Ventas por día: ");
            for (int i = 0; i < 7; i++) sb.append(dia(i)).append(" ").append(Dinero.fmt(datos[i])).append("; ");
            getAccessibleContext().setAccessibleName(sb.toString());
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override public void mouseMoved(java.awt.event.MouseEvent e) { marcar(e.getX() * 7 / Math.max(1, getWidth())); }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseExited(java.awt.event.MouseEvent e) { marcar(-1); }
            });
        }

        private void marcar(int i) { if (i != sobre) { sobre = i; repaint(); } }

        private static String dia(int i) {
            if (i == 6) return "Hoy";
            String d = LocalDate.now().minusDays(6 - i).format(DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("es"))).replace(".", "");
            return Character.toUpperCase(d.charAt(0)) + d.substring(1);
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.suave(g);
            int w = getWidth(), h = getHeight(), base = h - 28, arriba = 26;
            double max = 0;
            int mejor = -1;
            for (int i = 0; i < 7; i++) if (datos[i] > max) { max = datos[i]; mejor = i; }
            g2.setColor(Tema.BORDE);
            g2.drawLine(0, base, w, base);
            double paso = w / 7.0;
            int barra = (int) Math.min(46, paso * .6);
            for (int i = 0; i < 7; i++) {
                int x = (int) (i * paso + (paso - barra) / 2);
                int alto = max == 0 ? 0 : (int) Math.round((base - arriba) * datos[i] / max);
                if (datos[i] > 0) alto = Math.max(alto, 4);
                g2.setColor(i == 6 || i == sobre ? Tema.PRIMARIO : Tema.mezcla(Tema.PRIMARIO, Tema.TARJETA, .38));
                Shape clip = g2.getClip();
                g2.clipRect(x, 0, barra, base);
                g2.fillRoundRect(x, base - alto, barra, alto + 8, 10, 10);
                g2.setClip(clip);
                String d = dia(i);
                g2.setFont(i == 6 ? Tema.negrita(13) : Tema.fuente(13));
                g2.setColor(i == 6 ? Tema.TEXTO : Tema.TEXTO_SEC);
                g2.drawString(d, (float) (i * paso + (paso - g2.getFontMetrics().stringWidth(d)) / 2), h - 8f);
                // Solo el mejor día, hoy y el que se señala llevan número: los demás serían ruido
                if (datos[i] > 0 && (sobre >= 0 ? i == sobre : i == 6 || i == mejor)) {
                    String v = Dinero.fmt(datos[i]);
                    g2.setFont(Tema.negrita(13));
                    g2.setColor(Tema.TEXTO);
                    float tw = g2.getFontMetrics().stringWidth(v);
                    g2.drawString(v, (float) Math.max(0, Math.min(w - tw, i * paso + (paso - tw) / 2)), base - alto - 8f);
                }
            }
            if (max == 0) {
                g2.setFont(Tema.fuente(15));
                g2.setColor(Tema.TEXTO_SEC);
                String t = "Aquí verás tus ventas de cada día";
                g2.drawString(t, (w - g2.getFontMetrics().stringWidth(t)) / 2f, base / 2f);
            }
            g2.dispose();
        }
    }
}

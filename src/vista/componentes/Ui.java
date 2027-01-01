package vista.componentes;

import com.formdev.flatlaf.FlatClientProperties;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

/** Piezas con las que se arman todas las pantallas. */
public final class Ui {
    private Ui() {}

    // ---------- texto ----------
    public static JLabel texto(String t) { return etiqueta(t, Tema.fuente(15), Tema.TEXTO); }
    public static JLabel fuerte(String t, float tam) { return etiqueta(t, Tema.negrita(tam), Tema.TEXTO); }
    public static JLabel nota(String t) { return etiqueta(t, Tema.fuente(14), Tema.TEXTO_SEC); }

    public static JLabel etiqueta(String t, Font f, Color c) {
        boolean html = t.startsWith("<html>");
        // El motor HTML de Swing ignora el peso de la letra: hay que pedirlo con <b>, y dentro del bloque
        if (html && f.getFontName().contains("Bold"))
            t = t.replaceFirst("^<html>(<div[^>]*>)?", "$0<b>").replaceFirst("(</div>)?</html>$", "</b>$0");
        JLabel l = new JLabel(t);
        l.putClientProperty("html.disable", !html);
        l.setFont(f);
        l.setForeground(c);
        return l;
    }

    /** Párrafo que se parte en renglones al ancho dado. */
    public static JLabel parrafo(String t, int ancho) {
        return etiqueta("<html><div style='width:" + (int) (ancho * .75) + "px'>" + escapar(t) + "</div></html>",
                Tema.fuente(15), Tema.TEXTO_SEC);
    }

    public static String escapar(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
    }

    // ---------- botones ----------
    public static JButton primario(String t, String icono) { return boton(t, icono, Tema.PRIMARIO, Color.WHITE, Tema.PRIMARIO_HOVER, null); }
    public static JButton secundario(String t, String icono) {
        return boton(t, icono, Tema.TARJETA, Tema.TEXTO, Tema.mezcla(Tema.TEXTO, Tema.TARJETA, .06), Tema.BORDE);
    }
    public static JButton peligro(String t, String icono) {
        return boton(t, icono, Tema.TARJETA, Tema.ROJO, Tema.ROJO_SUAVE, Tema.BORDE);
    }
    public static JButton peligroFuerte(String t, String icono) {
        return boton(t, icono, Tema.ROJO_FUERTE, Color.WHITE, Tema.mezcla(Tema.ROJO_FUERTE, Color.BLACK, .85), null);
    }

    private static JButton boton(String t, String icono, Color fondo, Color fg, Color hover, Color borde) {
        JButton b = new JButton(t);
        if (icono != null) {
            b.setIcon(Iconos.de(icono, 20, fg));
            b.setDisabledIcon(Iconos.de(icono, 20, Tema.TEXTO_SEC));
            b.setIconTextGap(9);
        }
        b.setFont(Tema.negrita(15));
        b.setForeground(fg);
        b.setMargin(new Insets(10, 16, 10, 16));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        String c = Tema.hex(fondo), h = Tema.hex(hover), f = Tema.hex(fg);
        Color apagado = Tema.mezcla(Tema.TEXTO, Tema.TARJETA, .08);
        b.putClientProperty(FlatClientProperties.STYLE, "arc:18; background:" + c + "; foreground:" + f
                + "; hoverBackground:" + h + "; pressedBackground:" + h + "; focusedBackground:" + c
                + "; default.background:" + c + "; default.foreground:" + f + "; default.hoverBackground:" + h
                + "; default.pressedBackground:" + h + "; default.focusedBackground:" + c + "; default.boldText:false"
                + "; disabledBackground:" + Tema.hex(apagado) + "; disabledText:" + Tema.hex(Tema.TEXTO_SEC)
                + "; borderColor:" + Tema.hex(borde == null ? fondo : borde) + "; default.borderColor:" + Tema.hex(borde == null ? fondo : borde)
                + "; default.borderWidth:1; disabledBorderColor:" + Tema.hex(apagado));
        return b;
    }

    public static JButton grande(JButton b) {
        b.setFont(Tema.negrita(18));
        b.setMargin(new Insets(15, 20, 15, 20));
        return b;
    }

    /** Botón cuadrado solo con icono; el nombre se lee al pasar el ratón y en lectores de pantalla. */
    public static JButton icono(String icono, String nombre) {
        JButton b = secundario("", null);
        b.setIcon(Iconos.de(icono, 20, Tema.TEXTO));
        b.setToolTipText(nombre);
        b.getAccessibleContext().setAccessibleName(nombre);
        b.setMargin(new Insets(8, 8, 8, 8));
        return b;
    }

    public static <T extends AbstractButton> T al(T b, Runnable accion) {
        b.addActionListener(e -> accion.run());
        return b;
    }

    /** Grupo de opciones donde siempre hay una elegida. */
    public static JPanel opciones(List<String> nombres, int elegida, Consumer<Integer> alElegir) {
        JPanel p = fila(6);
        ButtonGroup g = new ButtonGroup();
        for (int i = 0; i < nombres.size(); i++) {
            final int n = i;
            JToggleButton b = chip(nombres.get(i));
            b.setSelected(i == elegida);
            b.addActionListener(e -> alElegir.accept(n));
            g.add(b);
            p.add(b);
        }
        return p;
    }

    public static JToggleButton chip(String t) {
        JToggleButton b = new JToggleButton(t);
        b.setFont(Tema.negrita(14));
        b.setMargin(new Insets(7, 14, 7, 14));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.putClientProperty(FlatClientProperties.STYLE, "arc:999; background:" + Tema.hex(Tema.TARJETA)
                + "; selectedBackground:" + Tema.hex(Tema.PRIMARIO)
                + "; selectedForeground:#ffffff; hoverBackground:" + Tema.hex(Tema.PRIMARIO_SUAVE));
        return b;
    }

    // ---------- campos ----------
    public static JTextField campo(String valor, String ejemplo) { return prep(new JTextField(valor), ejemplo); }
    public static JPasswordField clave() {
        JPasswordField c = prep(new JPasswordField(), null);
        c.putClientProperty(FlatClientProperties.STYLE, "showRevealButton:true; showCapsLock:true");
        return c;
    }
    public static JTextField buscador(String ejemplo) {
        JTextField c = campo("", ejemplo);
        c.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, Iconos.de("search", 20, Tema.TEXTO_SEC));
        c.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        return c;
    }
    private static <T extends JTextField> T prep(T c, String ejemplo) {
        if (ejemplo != null) c.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, ejemplo);
        c.setFont(Tema.fuente(16));
        c.setPreferredSize(new Dimension(220, 46));
        c.putClientProperty(FlatClientProperties.SELECT_ALL_ON_FOCUS_POLICY, FlatClientProperties.SELECT_ALL_ON_FOCUS_POLICY_ALWAYS);
        return c;
    }
    public static <T> JComboBox<T> lista(List<T> valores) {
        JComboBox<T> c = new JComboBox<>(new DefaultComboBoxModel<>(new java.util.Vector<>(valores)));
        c.setFont(Tema.fuente(16));
        c.setPreferredSize(new Dimension(220, 46));
        c.setMaximumRowCount(10);
        return c;
    }

    public static void alCambiar(JTextComponent c, Runnable r) {
        c.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { r.run(); }
            @Override public void removeUpdate(DocumentEvent e) { r.run(); }
            @Override public void changedUpdate(DocumentEvent e) { r.run(); }
        });
    }

    public static void tecla(JComponent c, String tecla, Runnable r) {
        c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(tecla), tecla);
        c.getActionMap().put(tecla, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (c.isShowing()) r.run(); }
        });
    }

    // ---------- acomodo ----------
    public static JPanel limpio(LayoutManager l) {
        JPanel p = new JPanel(l);
        p.setOpaque(false);
        return p;
    }
    /** En renglón, desde la izquierda; baja al siguiente si no cabe. */
    public static JPanel fila(int hueco) { return limpio(new Fila(hueco)); }

    private record Fila(int hueco) implements LayoutManager {
        @Override public void addLayoutComponent(String n, Component c) {}
        @Override public void removeLayoutComponent(Component c) {}
        @Override public Dimension minimumLayoutSize(Container c) { return preferredLayoutSize(c); }
        @Override public Dimension preferredLayoutSize(Container c) {
            // Con ancho fijado por quien la contiene, la altura depende de los renglones
            Object fijo = ((JComponent) c).getClientProperty("ancho");
            return acomodar(c, fijo instanceof Integer i ? i : Integer.MAX_VALUE, false);
        }
        @Override public void layoutContainer(Container c) { acomodar(c, c.getWidth(), true); }
        private Dimension acomodar(Container c, int ancho, boolean mover) {
            int x = 0, y = 0, alto = 0, max = 0;
            for (Component k : c.getComponents()) {
                if (!k.isVisible()) continue;
                Dimension d = k.getPreferredSize();
                if (x > 0 && x + d.width > ancho) { x = 0; y += alto + hueco; alto = 0; }
                if (mover) k.setBounds(x, y, d.width, d.height);
                x += d.width + hueco;
                max = Math.max(max, x - hueco);
                alto = Math.max(alto, d.height);
            }
            return new Dimension(max, y + alto);
        }
    }

    /** Apila a lo alto; cada hijo ocupa todo el ancho y conserva su altura. */
    public static class Columna extends JPanel {
        private final java.util.Map<Component, Integer> huecos = new java.util.HashMap<>();
        public Columna() {
            setOpaque(false);
            setLayout(new LayoutManager() {
                @Override public void addLayoutComponent(String n, Component c) {}
                @Override public void removeLayoutComponent(Component c) { huecos.remove(c); }
                @Override public Dimension minimumLayoutSize(Container p) { return preferredLayoutSize(p); }
                @Override public Dimension preferredLayoutSize(Container p) {
                    Insets m = getInsets();
                    int w = 0, h = m.top + m.bottom;
                    for (Component c : getComponents()) {
                        if (!c.isVisible()) continue;
                        Dimension d = c.getPreferredSize();
                        w = Math.max(w, d.width);
                        h += d.height + huecos.getOrDefault(c, 0);
                    }
                    return new Dimension(w + m.left + m.right, h);
                }
                @Override public void layoutContainer(Container p) {
                    Insets m = getInsets();
                    int y = m.top;
                    for (Component c : getComponents()) {
                        if (!c.isVisible()) continue;
                        y += huecos.getOrDefault(c, 0);
                        int h = c.getPreferredSize().height;
                        c.setBounds(m.left, y, getWidth() - m.left - m.right, h);
                        y += h;
                    }
                }
            });
        }
        public Columna mas(Component c, int huecoArriba) { huecos.put(c, huecoArriba); add(c); return this; }
        public void vaciar() { removeAll(); huecos.clear(); }
    }

    public static Border margen(int arriba, int lados, int abajo) { return BorderFactory.createEmptyBorder(arriba, lados, abajo, lados); }
    public static Border margen(int m) { return margen(m, m, m); }

    /** Superficie redondeada sobre la que va el contenido. */
    public static class Tarjeta extends JPanel {
        private Color fondo = Tema.TARJETA, borde = Tema.BORDE;
        public Tarjeta(LayoutManager l, int relleno) { super(l); setOpaque(false); setBorder(margen(relleno)); }
        public Tarjeta color(Color f, Color b) { fondo = f; borde = b; repaint(); return this; }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.suave(g);
            g2.setColor(fondo);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Tema.RADIO * 2, Tema.RADIO * 2);
            g2.setColor(borde);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Tema.RADIO * 2, Tema.RADIO * 2);
            g2.dispose();
        }
    }

    /** Estado corto en una pastilla de color: "Quedan 3", "Cancelada". */
    public static JLabel pastilla(String t, Color fg, Color bg) {
        JLabel l = new JLabel(t) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.suave(g);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        l.setFont(Tema.negrita(13));
        l.setForeground(fg);
        l.setBackground(bg);
        l.setBorder(margen(4, 10, 4));
        return l;
    }

    /** Círculo con las iniciales de una persona. */
    public static JComponent inicial(String nombre, int tam) {
        String[] p = nombre.trim().split("\\s+");
        String ini = p[0].isEmpty() ? "?" : p[0].substring(0, 1).toUpperCase();
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.suave(g);
                int y = (getHeight() - tam) / 2;
                g2.setColor(Tema.SOL);
                g2.fillOval(0, y, tam, tam);
                g2.setColor(Tema.TINTA);
                g2.setFont(Tema.negrita(tam * .46f));
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(ini, (tam - fm.stringWidth(ini)) / 2f, y + (tam - fm.getHeight()) / 2f + fm.getAscent());
                g2.dispose();
            }
        };
        c.setPreferredSize(new Dimension(tam, tam));
        return c;
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane s = new JScrollPane(c, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setOpaque(false);
        s.getViewport().setOpaque(false);
        s.getVerticalScrollBar().setUnitIncrement(24);
        s.getVerticalScrollBar().setOpaque(false);
        s.getVerticalScrollBar().setPreferredSize(new Dimension(18, 0));
        s.getVerticalScrollBar().putClientProperty(FlatClientProperties.STYLE, "track:#00000000; hoverTrackColor:#00000000; thumbInsets:2,9,2,2");
        return s;
    }

    /** Dato con su nombre a la izquierda y el valor a la derecha. */
    public static JPanel dato(String nombre, String valor) { return dato(nombre, valor, Tema.TEXTO); }
    public static JPanel dato(String nombre, String valor, Color color) {
        JPanel p = limpio(new BorderLayout(12, 0));
        p.add(nota(nombre), BorderLayout.WEST);
        JLabel v = etiqueta(valor, Tema.negrita(15), color);
        v.setHorizontalAlignment(SwingConstants.RIGHT);
        v.setToolTipText(valor);
        p.add(v, BorderLayout.CENTER);
        return p;
    }

    /** "2026-12-30 14:05" -> "Ayer 14:05" o "30/12/2026 14:05". */
    public static String cuando(String fecha) {
        String d = fecha.substring(0, 10), h = fecha.substring(11);
        java.time.LocalDate hoy = java.time.LocalDate.now();
        if (d.equals(hoy.toString())) return "Hoy " + h;
        if (d.equals(hoy.minusDays(1).toString())) return "Ayer " + h;
        return d.substring(8) + "/" + d.substring(5, 7) + "/" + d.substring(0, 4) + " " + h;
    }

    public static JComponent linea() {
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) { g.setColor(Tema.BORDE); g.fillRect(0, 0, getWidth(), 1); }
        };
        c.setPreferredSize(new Dimension(1, 1));
        return c;
    }

    /** Pantalla o panel sin contenido: dice qué es y qué hacer. */
    public static JPanel vacio(String icono, String titulo, String ayuda, JButton accion) {
        JPanel c = limpio(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0;
        c.add(new JLabel(Iconos.de(icono, 44, Tema.mezcla(Tema.PRIMARIO_TXT, Tema.TARJETA, .6))), g);
        g.insets = new Insets(14, 12, 0, 12);
        c.add(fuerte(titulo, 18), g);
        g.insets = new Insets(4, 12, 0, 12);
        c.add(etiqueta("<html><div style='text-align:center;width:190px'>" + escapar(ayuda) + "</div></html>", Tema.fuente(15), Tema.TEXTO_SEC), g);
        if (accion != null) { g.insets = new Insets(18, 12, 0, 12); c.add(accion, g); }
        return c;
    }
}

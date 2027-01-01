package vista.componentes;

import java.awt.*;
import javax.swing.*;

/** Ventana emergente con título, contenido y botones grandes. Esc cierra, Enter confirma. */
public class Dialogo extends JDialog {
    protected final Ui.Columna cuerpo = new Ui.Columna();
    private final JPanel pie = Ui.limpio(new GridLayout(1, 0, 10, 0));
    private final JLabel error = Ui.etiqueta("<html></html>", Tema.negrita(14), Tema.ROJO);
    private final int ancho;
    private final JLabel encabezado;

    public Dialogo(Component padre, String titulo, String ayuda, int ancho) {
        super(padre instanceof Window w ? w : SwingUtilities.getWindowAncestor(padre), titulo, ModalityType.APPLICATION_MODAL);
        this.ancho = ancho;
        JPanel raiz = new JPanel(new BorderLayout(0, 18));
        raiz.setBackground(Tema.TARJETA);
        raiz.setBorder(Ui.margen(24, 28, 24));
        Ui.Columna cab = new Ui.Columna();
        encabezado = Ui.fuerte(titulo, 24);
        cab.mas(encabezado, 0);
        if (ayuda != null) cab.mas(Ui.parrafo(ayuda, ancho), 4);
        raiz.add(cab, BorderLayout.NORTH);
        JScrollPane sc = Ui.scroll(envolver(cuerpo));
        raiz.add(sc, BorderLayout.CENTER);
        Ui.Columna sur = new Ui.Columna();
        sur.mas(error, 0).mas(pie, 10);
        error.setVisible(false);
        raiz.add(sur, BorderLayout.SOUTH);
        setContentPane(raiz);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        Ui.tecla(getRootPane(), "ESCAPE", this::dispose);
    }

    /** Ajusta el contenido al ancho visible para que nunca haya scroll horizontal. */
    private static JPanel envolver(JComponent c) {
        class Ancho extends JPanel implements Scrollable {
            Ancho() { super(new BorderLayout()); setOpaque(false); add(c, BorderLayout.NORTH); }
            @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
            @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
            @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 200; }
            @Override public boolean getScrollableTracksViewportWidth() { return true; }
            @Override public boolean getScrollableTracksViewportHeight() { return false; }
        }
        return new Ancho();
    }

    public static JComponent ajustado(JComponent c) { return envolver(c); }

    public void titulo(String t) { setTitle(t); encabezado.setText(t); }

    /** Campo con nombre arriba y, si hace falta, una aclaración debajo. */
    public Dialogo campo(String nombre, JComponent c, String ayuda) {
        cuerpo.mas(campoCon(nombre, c, ayuda), cuerpo.getComponentCount() == 0 ? 0 : 14);
        return this;
    }

    public static JPanel campoCon(String nombre, JComponent c, String ayuda) {
        Ui.Columna f = new Ui.Columna();
        JLabel l = Ui.fuerte(nombre, 15);
        l.setLabelFor(c);
        c.getAccessibleContext().setAccessibleName(nombre);
        f.mas(l, 0).mas(c, 5);
        if (ayuda != null) f.mas(Ui.nota(ayuda), 4);
        return f;
    }

    public Dialogo campoLibre(JComponent c) {
        cuerpo.mas(c, cuerpo.getComponentCount() == 0 ? 0 : 14);
        return this;
    }

    /** Dos campos lado a lado. */
    public Dialogo pareja(JPanel a, JPanel b) {
        JPanel p = Ui.limpio(new GridLayout(1, 2, 14, 0));
        p.add(a);
        p.add(b);
        cuerpo.mas(p, cuerpo.getComponentCount() == 0 ? 0 : 14);
        return this;
    }

    public Dialogo botones(JButton... bs) {
        pie.removeAll();
        for (JButton b : bs) pie.add(b);
        getRootPane().setDefaultButton(bs[bs.length - 1]);
        return this;
    }

    /** Cancelar + acción principal. */
    public Dialogo confirmarCon(JButton accion, Runnable r) {
        return botones(Ui.al(Ui.secundario("Cancelar", null), this::dispose), Ui.al(accion, r));
    }

    /** Muestra qué corregir y lleva el cursor al campo. */
    public void error(String mensaje, JComponent foco) {
        error.setText("<html><div style='width:" + (int) (ancho * .75) + "px'><b>" + Ui.escapar(mensaje) + "</b></div></html>");
        error.setVisible(true);
        ajustar();
        if (foco != null) foco.requestFocusInWindow();
    }

    public void sinError() { if (error.isVisible()) { error.setVisible(false); ajustar(); } }

    public void ajustar() {
        pack();
        Rectangle max = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(Math.max(getWidth(), ancho + 56 + getInsets().left * 2), max.width - 20), Math.min(getHeight(), max.height - 20));
        Window w = getOwner();
        if (w != null && w.isShowing()) {
            int x = w.getX() + (w.getWidth() - getWidth()) / 2, y = w.getY() + (w.getHeight() - getHeight()) / 2;
            setLocation(Math.max(max.x, Math.min(x, max.x + max.width - getWidth())), Math.max(max.y, Math.min(y, max.y + max.height - getHeight())));
        } else setLocationRelativeTo(null);
    }

    /** Oscurece la ventana de atrás mientras está abierta. */
    public void abrir() {
        ajustar();
        JRootPane fondo = getOwner() instanceof RootPaneContainer r ? r.getRootPane() : null;
        Component vidrioPrevio = null;
        if (fondo != null) {
            vidrioPrevio = fondo.getGlassPane();
            JComponent velo = new JComponent() {
                @Override protected void paintComponent(Graphics g) {
                    g.setColor(new Color(8, 20, 15, 120));
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
            };
            fondo.setGlassPane(velo);
            velo.setVisible(true);
        }
        try {
            setVisible(true);
        } finally {
            if (fondo != null) { fondo.getGlassPane().setVisible(false); fondo.setGlassPane(vidrioPrevio); vidrioPrevio.setVisible(false); }
        }
    }

    // ---------- diálogos listos ----------
    public static boolean confirmar(Component padre, String titulo, String mensaje, String accion) {
        return preguntar(padre, titulo, mensaje, Ui.primario(accion, null));
    }

    public static boolean confirmarPeligro(Component padre, String titulo, String mensaje, String accion) {
        return preguntar(padre, titulo, mensaje, Ui.peligroFuerte(accion, null));
    }

    private static boolean preguntar(Component padre, String titulo, String mensaje, JButton accion) {
        boolean[] r = {false};
        Dialogo d = new Dialogo(padre, titulo, mensaje, 420);
        d.confirmarCon(accion, () -> { r[0] = true; d.dispose(); });
        d.abrir();
        return r[0];
    }
}

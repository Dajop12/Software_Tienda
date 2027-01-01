package vista.componentes;

import java.awt.*;
import javax.swing.JPanel;
import javax.swing.Scrollable;

/** Cuadrícula que decide sola cuántas columnas caben y baja en vertical. */
public class Rejilla extends JPanel implements Scrollable {
    private final int minAncho, alto, hueco;

    public Rejilla(int minAncho, int alto, int hueco) {
        this.minAncho = minAncho;
        this.alto = alto;
        this.hueco = hueco;
        setOpaque(false);
        setLayout(new LayoutManager() {
            @Override public void addLayoutComponent(String n, Component c) {}
            @Override public void removeLayoutComponent(Component c) {}
            @Override public Dimension minimumLayoutSize(Container c) { return new Dimension(minAncho, alto); }
            @Override public Dimension preferredLayoutSize(Container c) {
                int cols = columnas(ancho()), filas = (c.getComponentCount() + cols - 1) / cols;
                return new Dimension(minAncho, Math.max(0, filas * (alto + hueco) - hueco));
            }
            @Override public void layoutContainer(Container c) {
                int cols = columnas(getWidth());
                double w = (getWidth() - (cols - 1) * hueco) / (double) cols;
                for (int i = 0; i < c.getComponentCount(); i++) {
                    int x = (int) Math.round((i % cols) * (w + hueco));
                    c.getComponent(i).setBounds(x, (i / cols) * (alto + hueco), (int) w, alto);
                }
            }
        });
    }

    private int ancho() { return getParent() != null && getParent().getWidth() > 0 ? getParent().getWidth() : getWidth(); }
    private int columnas(int w) { return Math.max(1, (w + hueco) / (minAncho + hueco)); }

    @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
    @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 40; }
    @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return alto + hueco; }
    @Override public boolean getScrollableTracksViewportWidth() { return true; }
    @Override public boolean getScrollableTracksViewportHeight() { return false; }
}

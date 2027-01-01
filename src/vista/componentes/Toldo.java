package vista.componentes;

import java.awt.*;
import java.awt.geom.Path2D;
import javax.swing.JComponent;

/** El toldo de la tienda: franjas amarillas y blancas con borde ondulado. Firma visual de la app. */
public class Toldo extends JComponent {
    private final int ancho;

    public Toldo(int anchoFranja, int alto) { ancho = anchoFranja; setPreferredSize(new Dimension(10, alto)); }

    @Override protected void paintComponent(Graphics g) {
        Graphics2D g2 = Tema.suave(g);
        int n = Math.max(1, Math.round((float) getWidth() / ancho));
        double ideal = (double) getWidth() / n;
        for (int i = 0; i < n; i++) {
            // Bordes en pixeles enteros para que no se vean rendijas entre franjas
            double x = Math.round(i * ideal), x2 = Math.round((i + 1) * ideal), w = x2 - x, recto = getHeight() - ideal / 2;
            Path2D p = new Path2D.Double();
            p.moveTo(x, 0);
            p.lineTo(x2, 0);
            p.lineTo(x2, recto);
            p.append(new java.awt.geom.Arc2D.Double(x, recto - ideal / 2, w, ideal, 0, -180, java.awt.geom.Arc2D.OPEN), true);
            p.closePath();
            g2.setColor(i % 2 == 0 ? Tema.SOL : new Color(0xFFF9EA));
            g2.fill(p);
        }
        g2.dispose();
    }
}

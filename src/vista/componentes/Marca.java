package vista.componentes;

import java.awt.*;
import java.awt.image.BufferedImage;

/** Icono de la aplicación, dibujado: una tiendita con su toldo. */
public final class Marca {
    private Marca() {}

    public static Image icono() {
        BufferedImage b = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Tema.suave(b.createGraphics());
        g.setColor(new Color(0x0E3B2C));
        g.fillRoundRect(0, 0, 128, 128, 36, 36);
        g.clip(new java.awt.geom.RoundRectangle2D.Float(0, 0, 128, 128, 36, 36));
        Toldo t = new Toldo(32, 60);
        t.setSize(128, 60);
        t.paint(g);
        g.setColor(new Color(0xFFF9EA));
        g.fillRoundRect(28, 74, 40, 30, 8, 8);
        g.fillRoundRect(78, 74, 24, 60, 8, 8);
        g.dispose();
        return b;
    }
}

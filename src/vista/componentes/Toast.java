package vista.componentes;

import java.awt.*;
import javax.swing.*;

/** Aviso breve dentro de la ventana; no interrumpe y desaparece solo. */
public final class Toast {
    private Toast() {}

    public static void exito(Component p, String m) { mostrar(p, m, "circle-check", new Color(0x6ADBA4)); }
    public static void error(Component p, String m) { mostrar(p, m, "triangle-alert", Tema.SOL); }
    public static void info(Component p, String m) { mostrar(p, m, "info", new Color(0x92C0F2)); }

    private static void mostrar(Component padre, String mensaje, String icono, Color color) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> mostrar(padre, mensaje, icono, color));
            return;
        }
        JRootPane raiz = padre instanceof RootPaneContainer r ? r.getRootPane() : SwingUtilities.getRootPane(padre);
        if (raiz == null) return;
        JLayeredPane capa = raiz.getLayeredPane();
        for (Component c : capa.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if ("toast".equals(c.getName())) capa.remove(c);
        }
        JPanel p = new JPanel(new BorderLayout(12, 0)) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.suave(g);
                g2.setColor(Tema.esOscuro() ? new Color(0x33453C) : Tema.TINTA);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), Tema.RADIO * 2, Tema.RADIO * 2);
                g2.dispose();
            }
        };
        p.setName("toast");
        p.setOpaque(false);
        p.setBorder(Ui.margen(14, 18, 14));
        p.add(new JLabel(Iconos.de(icono, 22, color)), BorderLayout.WEST);
        JLabel l = Ui.etiqueta(mensaje, Tema.negrita(15), Color.WHITE);
        if (l.getPreferredSize().width > 460) {
            l = Ui.etiqueta("<html><div style='width:340px'>" + Ui.escapar(mensaje) + "</div></html>", Tema.negrita(15), Color.WHITE);
        }
        p.add(l, BorderLayout.CENTER);
        Dimension d = p.getPreferredSize();
        int w = Math.min(d.width, capa.getWidth() - 24);
        p.setBounds((capa.getWidth() - w) / 2, capa.getHeight() - d.height - 28, w, d.height);
        capa.add(p, JLayeredPane.POPUP_LAYER);
        capa.repaint(p.getBounds());
        Timer t = new Timer(Math.max(2600, mensaje.length() * 65), e -> {
            capa.remove(p);
            capa.repaint(p.getBounds());
        });
        t.setRepeats(false);
        t.start();
    }
}

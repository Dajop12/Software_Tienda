package vista.pantallas;

import dominio.Usuario;
import java.awt.BorderLayout;
import java.awt.Dimension;
import javax.swing.JComponent;
import javax.swing.JPanel;
import vista.MainFrame;
import vista.componentes.Dialogo;
import vista.componentes.Tema;
import vista.componentes.Ui;

/** Base de cada sección: título arriba, acciones a la derecha y contenido debajo. */
public abstract class Pantalla extends JPanel {
    protected final MainFrame app;
    protected final Usuario yo;
    private final Ui.Columna titulos = new Ui.Columna();

    protected Pantalla(MainFrame app, String titulo, String ayuda) {
        super(new BorderLayout(0, 18));
        this.app = app;
        this.yo = app.getUsuario();
        setBackground(Tema.FONDO);
        setBorder(Ui.margen(24, 28, 24));
        if (titulo != null) {
            JPanel cab = Ui.limpio(new BorderLayout(16, 0));
            titulos.mas(Ui.fuerte(titulo, 28), 0);
            if (ayuda != null) titulos.mas(Ui.nota(ayuda), 2);
            cab.add(titulos, BorderLayout.CENTER);
            JComponent a = acciones();
            if (a != null) cab.add(centrado(a), BorderLayout.EAST);
            add(cab, BorderLayout.NORTH);
        }
    }

    /** Botones del encabezado. Se llama al construir: no usar campos propios aquí. */
    protected JComponent acciones() { return null; }

    /** Vuelve a leer los datos. */
    public abstract void refrescar();

    protected static JComponent centrado(JComponent c) {
        JPanel p = Ui.limpio(new java.awt.GridBagLayout());
        p.add(c);
        return p;
    }

    /** Lista a la izquierda y ficha del elegido a la derecha. */
    protected static JPanel listaYFicha(JComponent lista, JPanel ficha) {
        JPanel p = Ui.limpio(new BorderLayout(16, 0));
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(), 6);
        t.add(lista);
        p.add(t, BorderLayout.CENTER);
        ficha.setPreferredSize(new Dimension(320, 0));
        p.add(ficha, BorderLayout.EAST);
        return p;
    }

    protected static void poner(JPanel donde, JComponent que) {
        donde.removeAll();
        donde.add(que instanceof Ui.Columna ? Ui.scroll(Dialogo.ajustado(que)) : que);
        donde.revalidate();
        donde.repaint();
    }
}

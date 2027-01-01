package vista.componentes;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.*;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableCellRenderer;

/** Lista de filas altas y fáciles de tocar, con columnas definidas por funciones. */
public class Tabla<T> extends JTable {
    /** dibujo: cómo se ve la celda; ancho 0 = ocupa lo que sobra. */
    private record Columna<T>(String titulo, int ancho, boolean derecha, Function<T, JComponent> dibujo) {}

    private final List<Columna<T>> columnas = new ArrayList<>();
    private List<T> filas = new ArrayList<>();
    private final BiFunction<T, T, Boolean> mismo;
    private boolean cargando;
    private final AbstractTableModel modelo = new AbstractTableModel() {
        @Override public int getRowCount() { return filas.size(); }
        @Override public int getColumnCount() { return columnas.size(); }
        @Override public String getColumnName(int c) { return columnas.get(c).titulo; }
        @Override public Object getValueAt(int r, int c) { return filas.get(r); }
    };

    public Tabla(BiFunction<T, T, Boolean> mismo, Consumer<T> alElegir) {
        this.mismo = mismo;
        setRowHeight(60);
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setIntercellSpacing(new Dimension(0, 1));
        setFillsViewportHeight(true);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setBackground(Tema.TARJETA);
        getTableHeader().setReorderingAllowed(false);
        getTableHeader().setResizingAllowed(false);
        getTableHeader().setPreferredSize(new Dimension(0, 40));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // Tab sale de la tabla en vez de recorrer celdas
        setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !cargando) alElegir.accept(elegido());
        });
    }

    public Tabla<T> columna(String titulo, int ancho, boolean derecha, Function<T, JComponent> dibujo) {
        columnas.add(new Columna<>(titulo, ancho, derecha, dibujo));
        return this;
    }

    public Tabla<T> lista() {
        setModel(modelo);
        for (int i = 0; i < columnas.size(); i++) {
            Columna<T> c = columnas.get(i);
            var col = getColumnModel().getColumn(i);
            if (c.ancho > 0) { col.setMinWidth(c.ancho); col.setMaxWidth(c.ancho); }
            col.setCellRenderer(celda(c));
            col.setHeaderRenderer((t, v, s, f, r, k) -> {
                JLabel l = Ui.etiqueta(c.titulo, Tema.negrita(13), Tema.TEXTO_SEC);
                l.setHorizontalAlignment(c.derecha ? SwingConstants.RIGHT : SwingConstants.LEFT);
                l.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Tema.BORDE), Ui.margen(0, 12, 0)));
                return l;
            });
        }
        return this;
    }

    private TableCellRenderer celda(Columna<T> c) {
        JPanel caja = new JPanel(new BorderLayout());
        caja.setBorder(Ui.margen(0, 12, 0));
        return (t, v, sel, foc, r, k) -> {
            caja.removeAll();
            caja.setBackground(sel ? Tema.mezcla(Tema.PRIMARIO_SUAVE, Tema.TARJETA, .55) : Tema.TARJETA);
            @SuppressWarnings("unchecked") JComponent x = c.dibujo.apply((T) v);
            if (x instanceof JLabel l && c.derecha) l.setHorizontalAlignment(SwingConstants.RIGHT);
            caja.add(x, BorderLayout.CENTER);
            return caja;
        };
    }

    /** Cambia las filas conservando la elegida si sigue existiendo. */
    public void poner(List<T> nuevas) {
        T antes = elegido();
        cargando = true;
        filas = new ArrayList<>(nuevas);
        modelo.fireTableDataChanged();
        if (antes != null) elegir(antes);
        cargando = false;
    }

    public void elegir(T x) {
        for (int i = 0; i < filas.size(); i++) {
            if (mismo.apply(filas.get(i), x)) {
                setRowSelectionInterval(i, i);
                scrollRectToVisible(getCellRect(i, 0, true));
                return;
            }
        }
        clearSelection();
    }

    public T elegido() {
        int i = getSelectedRow();
        return i < 0 || i >= filas.size() ? null : filas.get(i);
    }

    /** Dos renglones: lo principal y un detalle. */
    public static JComponent doble(String arriba, String abajo, JComponent izquierda) {
        JPanel p = Ui.limpio(new BorderLayout(12, 0));
        if (izquierda != null) p.add(izquierda, BorderLayout.WEST);
        JPanel t = Ui.limpio(new GridLayout(2, 1, 0, 0));
        t.setBorder(Ui.margen(8, 0, 8));
        t.add(Ui.fuerte(arriba, 15));
        t.add(Ui.nota(abajo));
        p.add(t, BorderLayout.CENTER);
        return p;
    }

    /** Pone una pastilla sin que se estire a toda la celda. */
    public static JComponent suelta(JComponent c, boolean derecha) {
        JPanel p = Ui.limpio(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.weightx = 1;
        g.anchor = derecha ? GridBagConstraints.EAST : GridBagConstraints.WEST;
        p.add(c, g);
        return p;
    }
}

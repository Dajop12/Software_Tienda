package vista.pantallas;

import datos.GestorDatos;
import dominio.Producto;
import dominio.TurnoCaja;
import dominio.Venta;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import javax.swing.*;
import servicio.Dinero;
import vista.MainFrame;
import vista.componentes.*;
import vista.dialogos.CajaDialogo;
import vista.dialogos.CobrarDialogo;

/** Punto de venta: toca un producto, mira el total y cobra. */
public class VenderPantalla extends Pantalla {
    private static final int MAX_FICHAS = 150; // con catálogos enormes, el resto se encuentra buscando
    private final CardLayout cartas = new CardLayout();
    private final JPanel marco = Ui.limpio(cartas);
    private final JTextField buscar = Ui.buscador("Busca por nombre o escanea el código");
    private final JPanel categorias = Ui.fila(6);
    private final Rejilla rejilla = new Rejilla(148, 184, 12);
    private final JPanel zona = Ui.limpio(new BorderLayout());
    private final JScrollPane scRejilla = Ui.scroll(rejilla);
    private final Ui.Columna lineas = new Ui.Columna();
    private final JPanel zonaCarrito = Ui.limpio(new BorderLayout());
    private final JLabel lblTotal = Ui.fuerte("", 34), lblPiezas = Ui.nota("");
    private final JLabel lblCaja = Ui.nota("");
    private final JButton cobrar = Ui.grande(Ui.primario("Cobrar", "banknote"));
    private final JButton vaciar = Ui.secundario("Vaciar", "trash-2");
    private final List<Venta.Item> carrito = new ArrayList<>();
    private String categoria = "";

    public VenderPantalla(MainFrame app) {
        super(app, null, null);
        cobrar.setFont(Tema.negrita(22));
        JPanel venta = Ui.limpio(new BorderLayout(18, 0));

        JPanel izq = Ui.limpio(new BorderLayout(0, 14));
        JPanel arriba = Ui.limpio(new BorderLayout(0, 12));
        buscar.setPreferredSize(new Dimension(200, 52));
        buscar.getAccessibleContext().setAccessibleName("Buscar producto");
        arriba.add(buscar, BorderLayout.NORTH);
        arriba.add(categorias, BorderLayout.CENTER);
        izq.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentResized(java.awt.event.ComponentEvent e) {
                categorias.putClientProperty("ancho", izq.getWidth()); // las categorías bajan de renglón si no caben
                categorias.revalidate();
            }
        });
        izq.add(arriba, BorderLayout.NORTH);
        izq.add(zona, BorderLayout.CENTER);
        venta.add(izq, BorderLayout.CENTER);
        venta.add(panelCarrito(), BorderLayout.EAST);

        Ui.alCambiar(buscar, this::pintarProductos);
        buscar.addActionListener(e -> enterEnBuscar());
        Ui.tecla(this, "F2", buscar::requestFocusInWindow);
        Ui.tecla(this, "F4", this::cobrar);

        JPanel cerrada = Ui.limpio(new GridBagLayout());
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(), 40);
        t.add(Ui.vacio("store", "La caja está cerrada", "Ábrela para empezar a vender. Solo toma un momento.",
                Ui.al(Ui.grande(Ui.primario("Abrir la caja", "lock-open")), () -> {
                    if (CajaDialogo.abrirCaja(this, yo.getUsername())) { refrescar(); Toast.exito(this, "Caja abierta. ¡A vender!"); }
                })));
        cerrada.add(t);
        marco.add(cerrada, "CERRADA");
        marco.add(venta, "ABIERTA");
        add(marco, BorderLayout.CENTER);
    }

    private JPanel panelCarrito() {
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(0, 12), 18);
        t.setPreferredSize(new Dimension(350, 0));
        JPanel cab = Ui.limpio(new BorderLayout());
        cab.add(Ui.fuerte("Esta venta", 20), BorderLayout.WEST);
        vaciar.setMargin(new Insets(6, 10, 6, 10));
        vaciar.addActionListener(e -> {
            if (carrito.size() > 1 && !Dialogo.confirmar(this, "¿Vaciar esta venta?", "Se quitarán todos los productos que agregaste.", "Vaciar")) return;
            carrito.clear();
            pintarTodo();
        });
        cab.add(vaciar, BorderLayout.EAST);
        t.add(cab, BorderLayout.NORTH);
        t.add(zonaCarrito, BorderLayout.CENTER);
        Ui.Columna pie = new Ui.Columna();
        pie.mas(Ui.linea(), 0);
        JPanel tot = Ui.limpio(new BorderLayout(10, 0));
        Ui.Columna tl = new Ui.Columna();
        tl.mas(Ui.fuerte("Total", 18), 0).mas(lblPiezas, 0);
        tot.add(centrado(tl), BorderLayout.WEST);
        lblTotal.setHorizontalAlignment(SwingConstants.RIGHT);
        tot.add(lblTotal, BorderLayout.CENTER);
        pie.mas(tot, 10);
        cobrar.setToolTipText("También con la tecla F4");
        pie.mas(Ui.al(cobrar, this::cobrar), 12);
        JPanel caja = Ui.limpio(new BorderLayout(8, 0));
        caja.add(lblCaja, BorderLayout.CENTER);
        JButton cerrar = Ui.secundario("Cerrar caja", "lock");
        cerrar.setMargin(new Insets(6, 10, 6, 10));
        cerrar.setFont(Tema.negrita(14));
        caja.add(Ui.al(cerrar, () -> {
            if (!carrito.isEmpty()) { Toast.error(this, "Termina o vacía esta venta antes de cerrar la caja."); return; }
            if (CajaDialogo.cerrarCaja(this, yo.getUsername())) refrescar();
        }), BorderLayout.EAST);
        pie.mas(caja, 14);
        t.add(pie, BorderLayout.SOUTH);
        return t;
    }

    @Override public void refrescar() {
        TurnoCaja t = GestorDatos.getInstancia().turnoAbierto(yo.getUsername());
        cartas.show(marco, t == null ? "CERRADA" : "ABIERTA");
        if (t != null) lblCaja.setText("Abierta desde " + t.getApertura().substring(11));
        // El catálogo pudo cambiar en otra pantalla: precios y existencias al día
        carrito.removeIf(it -> {
            Producto p = GestorDatos.getInstancia().buscarProducto(it.productoId);
            if (p == null || p.getStock() <= 0) return true;
            it.nombre = p.getNombre();
            it.precioUnit = p.getPrecioVenta();
            it.cantidad = Math.min(it.cantidad, p.getStock());
            return false;
        });
        pintarCategorias();
        pintarTodo();
        if (t != null) SwingUtilities.invokeLater(buscar::requestFocusInWindow);
    }

    private void pintarTodo() { pintarProductos(); pintarCarrito(); }

    private void pintarCategorias() {
        TreeSet<String> cats = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Producto p : GestorDatos.getInstancia().getProductos()) cats.add(p.getCategoria());
        if (!cats.contains(categoria)) categoria = "";
        categorias.removeAll();
        ButtonGroup g = new ButtonGroup();
        List<String> todas = new ArrayList<>(List.of(""));
        todas.addAll(cats);
        for (String c : todas) {
            JToggleButton b = Ui.chip(c.isEmpty() ? "Todo" : c);
            b.setSelected(c.equals(categoria));
            b.addActionListener(e -> { categoria = c; pintarProductos(); buscar.requestFocusInWindow(); });
            g.add(b);
            categorias.add(b);
        }
        categorias.setVisible(cats.size() > 1);
        categorias.revalidate();
    }

    private List<Producto> encontrados() {
        String q = Iconos.sinAcentos(buscar.getText()).trim();
        List<Producto> r = new ArrayList<>();
        for (Producto p : GestorDatos.getInstancia().getProductos()) {
            if (q.isEmpty() && !categoria.isEmpty() && !p.getCategoria().equals(categoria)) continue;
            if (!q.isEmpty() && !Iconos.sinAcentos(p.getNombre() + " " + p.getCategoria()).contains(q) && !p.getCodigoBarras().startsWith(q)) continue;
            r.add(p);
        }
        r.sort((a, b) -> a.getStock() > 0 == b.getStock() > 0 ? a.getNombre().compareToIgnoreCase(b.getNombre()) : a.getStock() > 0 ? -1 : 1);
        return r;
    }

    private void pintarProductos() {
        List<Producto> ps = encontrados();
        zona.removeAll();
        if (ps.isEmpty()) {
            boolean hay = !GestorDatos.getInstancia().getProductos().isEmpty();
            zona.add(hay ? Ui.vacio("search", "No lo encontramos", "Prueba con menos letras o busca otra palabra.",
                            Ui.al(Ui.secundario("Ver todos", null), () -> { categoria = ""; buscar.setText(""); pintarCategorias(); pintarProductos(); }))
                    : Ui.vacio("package", "Aún no tienes productos", yo.esAdmin() ? "Agrega el primero para empezar a vender." : "Pide al jefe que agregue productos.",
                            yo.esAdmin() ? Ui.al(Ui.primario("Agregar producto", "plus"), app::nuevoProducto) : null));
        } else {
            rejilla.removeAll();
            for (Producto p : ps.subList(0, Math.min(MAX_FICHAS, ps.size()))) rejilla.add(new Ficha(p));
            zona.add(scRejilla, BorderLayout.CENTER);
            if (ps.size() > MAX_FICHAS) zona.add(Ui.nota("Se muestran " + MAX_FICHAS + " de " + ps.size() + ". Escribe para encontrar el resto."), BorderLayout.SOUTH);
        }
        zona.revalidate();
        zona.repaint();
    }

    private void enterEnBuscar() {
        String t = buscar.getText().trim();
        if (t.isEmpty()) return;
        Producto p = GestorDatos.getInstancia().buscarPorCodigo(t);
        if (p == null) {
            List<Producto> e = encontrados();
            if (e.size() == 1) p = e.get(0);
            else {
                Toast.info(this, e.isEmpty() ? "No hay ningún producto con \"" + t + "\"." : "Hay " + e.size() + " parecidos. Toca el que buscas.");
                if (e.isEmpty()) buscar.selectAll();
                return;
            }
        }
        agregar(p);
        buscar.setText("");
    }

    private int enCarrito(Producto p) {
        for (Venta.Item it : carrito) if (it.productoId.equals(p.getId())) return it.cantidad;
        return 0;
    }

    private void agregar(Producto p) { cantidad(p, enCarrito(p) + 1); }

    private void cantidad(Producto p, int n) {
        if (n > p.getStock()) {
            Toast.error(this, p.getStock() == 0 ? "Ya no hay " + p.getNombre() + "." : "Solo quedan " + p.getStock() + " de " + p.getNombre() + ".");
            n = p.getStock();
        }
        final int fin = n;
        Venta.Item it = carrito.stream().filter(x -> x.productoId.equals(p.getId())).findFirst().orElse(null);
        if (fin <= 0) carrito.remove(it);
        else if (it == null) carrito.add(new Venta.Item(p.getId(), p.getNombre(), fin, p.getPrecioVenta(), p.getCostoProveedor()));
        else it.cantidad = fin;
        pintarCarrito();
        rejilla.repaint();
    }

    private void pintarCarrito() {
        zonaCarrito.removeAll();
        double total = 0;
        int piezas = 0;
        if (carrito.isEmpty()) {
            zonaCarrito.add(Ui.vacio("shopping-basket", "Nada todavía", "Toca un producto para agregarlo.", null));
        } else {
            lineas.vaciar();
            for (Venta.Item it : carrito) {
                total += it.subtotal();
                piezas += it.cantidad;
                lineas.mas(linea(it), 0);
            }
            JScrollPane sc = Ui.scroll(Dialogo.ajustado(lineas));
            zonaCarrito.add(sc);
            SwingUtilities.invokeLater(() -> sc.getVerticalScrollBar().setValue(sc.getVerticalScrollBar().getMaximum()));
        }
        lblTotal.setText(Dinero.fmt(total));
        lblTotal.setFont(Tema.negrita(lblTotal.getText().length() > 10 ? 26 : 34));
        lblPiezas.setText(piezas == 0 ? " " : piezas == 1 ? "1 pieza" : piezas + " piezas");
        cobrar.setEnabled(!carrito.isEmpty());
        vaciar.setVisible(!carrito.isEmpty());
        zonaCarrito.revalidate();
        zonaCarrito.repaint();
    }

    private JComponent linea(Venta.Item it) {
        Producto p = GestorDatos.getInstancia().buscarProducto(it.productoId);
        Ui.Columna c = new Ui.Columna();
        c.setBorder(Ui.margen(10, 0, 10));
        JPanel a = Ui.limpio(new BorderLayout(8, 0));
        JLabel n = Ui.fuerte(it.nombre, 15);
        n.setToolTipText(it.nombre);
        a.add(n, BorderLayout.CENTER);
        a.add(Ui.fuerte(Dinero.fmt(it.subtotal()), 16), BorderLayout.EAST);
        c.mas(a, 0);
        JPanel b = Ui.limpio(new BorderLayout());
        b.add(Ui.nota(Dinero.fmt(it.precioUnit) + " c/u"), BorderLayout.WEST);
        JPanel q = Ui.fila(6);
        JButton menos = Ui.icono(it.cantidad == 1 ? "trash-2" : "minus", it.cantidad == 1 ? "Quitar " + it.nombre : "Uno menos");
        JButton mas = Ui.icono("plus", "Uno más");
        menos.addActionListener(e -> cantidad(p, it.cantidad - 1));
        mas.addActionListener(e -> cantidad(p, it.cantidad + 1));
        JButton num = Ui.secundario(String.valueOf(it.cantidad), null);
        num.setBorderPainted(false);
        num.setFont(Tema.negrita(17));
        num.setMargin(new Insets(8, 6, 8, 6));
        num.setPreferredSize(new Dimension(52, 38));
        num.setToolTipText("Escribir la cantidad");
        num.addActionListener(e -> escribirCantidad(p, it.cantidad));
        q.add(menos); q.add(num); q.add(mas);
        b.add(q, BorderLayout.EAST);
        c.mas(b, 4);
        return c;
    }

    private void escribirCantidad(Producto p, int actual) {
        Dialogo d = new Dialogo(this, "¿Cuántos?", p.getNombre() + ". Hay " + p.getStock() + ".", 320);
        JTextField f = Ui.campo(String.valueOf(actual), "1");
        d.campo("Cantidad", f, null);
        d.confirmarCon(Ui.primario("Listo", "check"), () -> {
            String t = f.getText().trim();
            if (!t.matches("\\d{1,6}")) { d.error("Escribe un número entero.", f); return; }
            int n = Integer.parseInt(t);
            if (n > p.getStock()) { d.error("Solo hay " + p.getStock() + ".", f); return; }
            d.dispose();
            cantidad(p, n);
        });
        d.abrir();
    }

    private void cobrar() {
        if (carrito.isEmpty()) return;
        boolean ok = new CobrarDialogo(this, yo.getUsername(), new ArrayList<>(carrito)).ejecutar();
        if (ok) carrito.clear();
        refrescar();
        app.actualizarAvisos();
    }

    /** Ficha grande de un producto: dibujo o foto, nombre y precio. */
    private class Ficha extends JButton {
        private final Producto p;

        Ficha(Producto p) {
            this.p = p;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setEnabled(p.getStock() > 0);
            setCursor(Cursor.getPredefinedCursor(p.getStock() > 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            setToolTipText(p.getNombre());
            getAccessibleContext().setAccessibleName(p.getNombre() + ", " + Dinero.fmt(p.getPrecio()) + (p.getStock() > 0 ? "" : ", agotado"));
            addActionListener(e -> agregar(p));
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.suave(g);
            int w = getWidth(), h = getHeight(), r = Tema.RADIO * 2, alto = 84;
            boolean agotado = p.getStock() <= 0;
            int n = enCarrito(p);
            g2.setColor(getModel().isRollover() && !agotado ? Tema.PRIMARIO_SUAVE : Tema.TARJETA);
            g2.fillRoundRect(0, 0, w - 1, h - 1, r, r);
            Shape clip = g2.getClip();
            g2.clip(new java.awt.geom.RoundRectangle2D.Float(6, 6, w - 13, alto, r - 10, r - 10));
            if (agotado) g2.setComposite(AlphaComposite.SrcOver.derive(.4f));
            BufferedImage f = Iconos.foto(p, w - 13, alto);
            if (f != null) g2.drawImage(f, 6, 6, null);
            else {
                g2.setColor(Iconos.fondo(p));
                g2.fillRect(6, 6, w - 13, alto);
                Iconos.producto(p, 44).paintIcon(this, g2, (w - 44) / 2, 6 + (alto - 44) / 2);
            }
            g2.setComposite(AlphaComposite.SrcOver);
            g2.setClip(clip);

            g2.setFont(Tema.negrita(14.5f));
            g2.setColor(agotado ? Tema.TEXTO_SEC : Tema.TEXTO);
            FontMetrics fm = g2.getFontMetrics();
            int y = alto + 24;
            for (String l : renglones(p.getNombre(), fm, w - 24)) { g2.drawString(l, 12, y); y += 18; }

            g2.setFont(Tema.negrita(18));
            g2.setColor(agotado ? Tema.TEXTO_SEC : Tema.PRIMARIO_TXT);
            String precio = Dinero.fmt(p.getPrecio());
            g2.drawString(precio, 12, h - 14);
            if (agotado || p.stockBajo()) {
                g2.setFont(Tema.negrita(12));
                String t = agotado ? "Agotado" : "Quedan " + p.getStock();
                int tw = g2.getFontMetrics().stringWidth(t);
                int px = w - tw - 22, py = h - 31;
                if (px < 16 + g2.getFontMetrics(Tema.negrita(18)).stringWidth(precio)) { px = 12; py = 12; } // no cabe junto al precio
                g2.setColor(agotado ? Tema.ROJO_SUAVE : Tema.AMBAR_SUAVE);
                g2.fillRoundRect(px, py, tw + 14, 21, 21, 21);
                g2.setColor(agotado ? Tema.ROJO : Tema.AMBAR);
                g2.drawString(t, px + 7, py + 15);
            }
            g2.setColor(n > 0 || isFocusOwner() ? Tema.PRIMARIO : Tema.BORDE);
            g2.setStroke(new BasicStroke(n > 0 || isFocusOwner() ? 2.4f : 1));
            g2.drawRoundRect(1, 1, w - 3, h - 3, r, r);
            if (n > 0) {
                String t = String.valueOf(n);
                g2.setFont(Tema.negrita(15));
                int bw = Math.max(28, g2.getFontMetrics().stringWidth(t) + 16);
                g2.setColor(Tema.PRIMARIO);
                g2.fillRoundRect(w - bw - 10, 10, bw, 28, 28, 28);
                g2.setColor(Color.WHITE);
                g2.drawString(t, w - 10 - (bw + g2.getFontMetrics().stringWidth(t)) / 2, 29);
            }
            g2.dispose();
        }
    }

    /** Parte el nombre en hasta 2 renglones, con puntos suspensivos si no cabe. */
    private static List<String> renglones(String s, FontMetrics fm, int ancho) {
        List<String> r = new ArrayList<>();
        String resto = s;
        while (!resto.isEmpty() && r.size() < 2) {
            int fin = resto.length();
            while (fin > 1 && fm.stringWidth(resto.substring(0, fin)) > ancho) fin--;
            if (fin < resto.length()) {
                if (r.size() == 1) { r.add(resto.substring(0, Math.max(1, fin - 1)).trim() + "…"); break; }
                int esp = resto.lastIndexOf(' ', fin);
                if (esp > 0) fin = esp;
            }
            r.add(resto.substring(0, fin).trim());
            resto = resto.substring(fin).trim();
        }
        return r;
    }
}

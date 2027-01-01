package vista.pantallas;

import datos.GestorDatos;
import dominio.Producto;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import javax.swing.*;
import servicio.Bitacora;
import servicio.Dinero;
import vista.MainFrame;
import vista.componentes.*;
import vista.dialogos.ProductoDialogo;

/** Catálogo e inventario. El jefe edita; los demás consultan. */
public class ProductosPantalla extends Pantalla {
    private final JTextField buscar = Ui.buscador("Buscar producto");
    private final Tabla<Producto> tabla;
    private final JPanel lista = Ui.limpio(new BorderLayout());
    private final JScrollPane scroll;
    private final Ui.Tarjeta ficha = new Ui.Tarjeta(new BorderLayout(), 20);
    private final JPanel filtros;
    private int filtro; // 0 todos, 1 por acabarse, 2 por vencer

    public ProductosPantalla(MainFrame app) {
        super(app, "Productos", "Lo que vendes y cuánto te queda");
        tabla = new Tabla<Producto>((a, b) -> a.getId().equals(b.getId()), p -> pintarFicha())
                .columna("Producto", 0, false, p -> Tabla.doble(p.getNombre(), p.getCategoria(), miniatura(p, 40)))
                .columna("Precio", 120, true, p -> Ui.fuerte(Dinero.fmt(p.getPrecio()), 15))
                .columna("Quedan", 120, true, p -> Tabla.suelta(quedan(p), true)).lista();
        scroll = Ui.scroll(tabla);
        buscar.getAccessibleContext().setAccessibleName("Buscar producto");
        Ui.alCambiar(buscar, this::pintarLista);
        filtros = Ui.opciones(List.of("Todos", "Por acabarse", "Por vencer"), 0, i -> { filtro = i; pintarLista(); });
        JPanel centro = Ui.limpio(new BorderLayout(0, 14));
        JPanel barra = Ui.limpio(new BorderLayout(14, 0));
        barra.add(buscar, BorderLayout.CENTER);
        barra.add(centrado(filtros), BorderLayout.EAST);
        centro.add(barra, BorderLayout.NORTH);
        centro.add(listaYFicha(lista, ficha), BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);
    }

    @Override protected JComponent acciones() {
        return yo.esAdmin() ? Ui.al(Ui.primario("Agregar producto", "plus"), this::nuevo) : null;
    }

    public void nuevo() {
        Producto p = ProductoDialogo.editar(this, null, "");
        if (p == null) return;
        ver(p);
        Toast.exito(this, p.getNombre() + " ya está en tu tienda.");
    }

    /** Muestra un producto concreto, quitando filtros. */
    public void ver(Producto p) {
        filtro = 0;
        ((JToggleButton) filtros.getComponent(0)).setSelected(true);
        buscar.setText("");
        refrescar();
        tabla.elegir(p);
        pintarFicha();
    }

    @Override public void refrescar() { pintarLista(); app.actualizarAvisos(); }

    private void pintarLista() {
        GestorDatos g = GestorDatos.getInstancia();
        String q = Iconos.sinAcentos(buscar.getText()).trim();
        List<Producto> base = filtro == 1 ? g.productosStockBajo() : filtro == 2 ? g.proximosAVencer(30) : g.getProductos();
        List<Producto> ps = base.stream().filter(p -> q.isEmpty() || p.getCodigoBarras().startsWith(q)
                || Iconos.sinAcentos(p.getNombre() + " " + p.getCategoria()).contains(q))
                .sorted((a, b) -> filtro == 1 ? a.getStock() - b.getStock() : filtro == 2 ? a.getFechaVence().compareTo(b.getFechaVence())
                        : a.getNombre().compareToIgnoreCase(b.getNombre())).toList();
        tabla.poner(ps);
        JComponent ver = scroll;
        if (ps.isEmpty()) {
            if (g.getProductos().isEmpty()) ver = Ui.vacio("package", "Aún no hay productos", "Agrega el primero: solo necesitas el nombre, el precio y cuántos tienes.",
                    yo.esAdmin() ? Ui.al(Ui.primario("Agregar producto", "plus"), this::nuevo) : null);
            else if (!q.isEmpty()) ver = Ui.vacio("search", "No lo encontramos", "Prueba con menos letras o busca otra palabra.", null);
            else ver = Ui.vacio("circle-check", "Todo en orden", filtro == 1 ? "Ningún producto está por acabarse." : "Nada vence en los próximos 30 días.", null);
        }
        poner(lista, ver);
        pintarFicha();
    }

    private static JLabel quedan(Producto p) {
        if (p.getStock() == 0) return Ui.pastilla("Se acabó", Tema.ROJO, Tema.ROJO_SUAVE);
        if (p.stockBajo()) return Ui.pastilla("Quedan " + p.getStock(), Tema.AMBAR, Tema.AMBAR_SUAVE);
        return Ui.fuerte(String.valueOf(p.getStock()), 15);
    }

    static JComponent miniatura(Producto p, int t) {
        JComponent c = new JComponent() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = Tema.suave(g);
                int y = (getHeight() - t) / 2, x = (getWidth() - t) / 2;
                BufferedImage f = Iconos.foto(p, t, t);
                g2.clip(new java.awt.geom.RoundRectangle2D.Float(x, y, t, t, t * .4f, t * .4f));
                if (f != null) g2.drawImage(f, x, y, null);
                else {
                    g2.setColor(Iconos.fondo(p));
                    g2.fillRect(x, y, t, t);
                    int i = (int) (t * .56);
                    Iconos.producto(p, i).paintIcon(this, g2, x + (t - i) / 2, y + (t - i) / 2);
                }
                g2.dispose();
            }
        };
        c.setPreferredSize(new Dimension(t, t));
        return c;
    }

    private void pintarFicha() {
        Producto p = tabla.elegido();
        if (p == null) {
            poner(ficha, Ui.vacio("package", "Toca un producto", "Aquí verás sus detalles y lo que puedes hacer con él.", null));
            return;
        }
        Ui.Columna c = new Ui.Columna();
        c.mas(miniatura(p, 96), 0);
        JLabel n = Ui.etiqueta("<html><div style='text-align:center;width:200px'>" + Ui.escapar(p.getNombre()) + "</div></html>", Tema.negrita(20), Tema.TEXTO);
        n.setHorizontalAlignment(SwingConstants.CENTER);
        c.mas(n, 12);
        c.mas(Ui.dato("Precio", Dinero.fmt(p.getPrecio()), Tema.PRIMARIO_TXT), 18);
        if (yo.esAdmin()) {
            c.mas(Ui.dato("Te cuesta", Dinero.fmt(p.getCostoProveedor())), 10);
            c.mas(Ui.dato("Ganas en cada uno", Dinero.fmt(p.getMargen()), p.getMargen() < 0 ? Tema.ROJO : Tema.TEXTO), 10);
        }
        c.mas(Ui.dato("Quedan", String.valueOf(p.getStock()), p.getStock() == 0 ? Tema.ROJO : p.stockBajo() ? Tema.AMBAR : Tema.TEXTO), 10);
        if (!p.getFechaVence().isBlank()) {
            long d = 999;
            try { d = ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(p.getFechaVence().trim())); } catch (Exception ignored) {}
            c.mas(Ui.dato(d < 0 ? "Venció" : "Vence", ProductoDialogo.fechaLegible(p.getFechaVence()), d < 0 ? Tema.ROJO : d <= 30 ? Tema.AMBAR : Tema.TEXTO), 10);
        }
        if (!p.getCodigoBarras().isBlank()) c.mas(Ui.dato("Código", p.getCodigoBarras()), 10);
        if (yo.esAdmin()) {
            c.mas(Ui.al(Ui.primario("Llegó mercancía", "truck"), () -> {
                if (ProductoDialogo.entrada(this, p)) { refrescar(); Toast.exito(this, "Ahora tienes " + p.getStock() + " de " + p.getNombre() + "."); }
            }), 22);
            c.mas(Ui.al(Ui.secundario("Editar", "pencil"), () -> {
                if (ProductoDialogo.editar(this, p, "") != null) { refrescar(); Toast.exito(this, "Cambios guardados."); }
            }), 8);
        }
        c.mas(Ui.al(Ui.secundario("Entradas y salidas", "history"), () -> ProductoDialogo.historial(this, p)), 8);
        if (yo.esAdmin()) c.mas(Ui.al(Ui.peligro("Eliminar", "trash-2"), () -> eliminar(p)), 8);
        poner(ficha, c);
    }

    private void eliminar(Producto p) {
        if (!Dialogo.confirmarPeligro(this, "¿Eliminar " + p.getNombre() + "?", "Dejará de aparecer para vender. Las ventas que ya hiciste no se borran.", "Eliminar")) return;
        GestorDatos.getInstancia().getProductos().remove(p);
        GestorDatos.getInstancia().guardarTodo();
        Bitacora.registrar("Producto eliminado: " + p.getNombre());
        refrescar();
        Toast.exito(this, p.getNombre() + " se eliminó.");
    }
}

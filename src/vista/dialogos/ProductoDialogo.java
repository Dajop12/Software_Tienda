package vista.dialogos;

import datos.GestorDatos;
import dominio.CompraProveedor;
import dominio.MovimientoInventario;
import dominio.Producto;
import dominio.Proveedor;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import servicio.Bitacora;
import servicio.Dinero;
import vista.componentes.*;

/** Alta y edición de productos, llegada de mercancía e historial. */
public final class ProductoDialogo {
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private ProductoDialogo() {}

    /** yyyy-MM-dd guardado -> 31/12/2026 para leer. */
    public static String fechaLegible(String iso) {
        try { return LocalDate.parse(iso.trim()).format(DateTimeFormatter.ofPattern("dd/MM/uuuu")); } catch (Exception e) { return ""; }
    }

    private static String leerFecha(String t) {
        String f = t.trim().replace('-', '/').replace('.', '/');
        if (f.isEmpty()) return "";
        try { return LocalDate.parse(f, DIA).toString(); }
        catch (DateTimeParseException e) { return LocalDate.parse(t.trim()).toString(); } // también acepta 2026-12-31
    }

    private static int entero(JTextField c) {
        String t = c.getText().trim();
        if (!t.matches("\\d{1,7}")) throw new NumberFormatException();
        return Integer.parseInt(t);
    }

    public static Producto editar(Component padre, Producto p, String codigoInicial) {
        GestorDatos g = GestorDatos.getInstancia();
        Producto[] r = {null};
        Dialogo d = new Dialogo(padre, p == null ? "Producto nuevo" : "Editar producto", null, 560);
        JTextField nombre = Ui.campo(p == null ? "" : p.getNombre(), "Ej. Leche entera 1 L");
        TreeSet<String> cats = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Producto x : g.getProductos()) cats.add(x.getCategoria());
        if (cats.isEmpty()) cats.addAll(List.of("Lácteos", "Panadería", "Frutas y verduras", "Bebidas", "Botanas y dulces", "Despensa", "Limpieza"));
        JComboBox<String> cat = Ui.lista(new ArrayList<>(cats));
        cat.setEditable(true);
        cat.setSelectedItem(p == null ? "" : p.getCategoria());
        JTextField precio = Ui.campo(p == null ? "" : Dinero.campo(p.getPrecio()), "0");
        JTextField costo = Ui.campo(p == null ? "" : Dinero.campo(p.getCostoProveedor()), "0");
        JTextField stock = Ui.campo(p == null ? "" : String.valueOf(p.getStock()), "0");
        JTextField min = Ui.campo(p == null ? "5" : String.valueOf(p.getStockMin()), "5");
        JTextField codigo = Ui.campo(p == null ? codigoInicial : p.getCodigoBarras(), "Opcional");
        JTextField vence = Ui.campo(p == null ? "" : fechaLegible(p.getFechaVence()), "día/mes/año");
        JLabel gana = Ui.nota("Te sirve para saber cuánto ganas");
        Runnable calc = () -> {
            try {
                double a = Dinero.leer(precio.getText()), b = Dinero.leer(costo.getText());
                gana.setText(a >= b ? "Ganas " + Dinero.fmt(a - b) + " en cada uno" : "Pierdes " + Dinero.fmt(b - a) + " en cada uno");
                gana.setForeground(a >= b ? Tema.PRIMARIO_TXT : Tema.ROJO);
            } catch (NumberFormatException e) { gana.setText("Te sirve para saber cuánto ganas"); gana.setForeground(Tema.TEXTO_SEC); }
        };
        Ui.alCambiar(precio, calc);
        Ui.alCambiar(costo, calc);
        calc.run();

        // foto
        File[] nuevaFoto = {null};
        boolean[] quitar = {false};
        JLabel vista = new JLabel();
        vista.setPreferredSize(new Dimension(84, 84));
        vista.setHorizontalAlignment(SwingConstants.CENTER);
        BufferedImage actual = p == null ? null : Iconos.foto(p, 84, 84);
        vista.setIcon(actual != null ? new ImageIcon(actual) : Iconos.de("package", 40, Tema.TEXTO_SEC));
        JButton quitarFoto = Ui.secundario("Quitar foto", null);
        quitarFoto.setVisible(actual != null);
        JButton elegir = Ui.al(Ui.secundario(actual != null ? "Cambiar foto" : "Poner foto", "image-plus"), () -> {
            JFileChooser fc = new JFileChooser();
            fc.setFileFilter(new FileNameExtensionFilter("Fotos (JPG, PNG)", "jpg", "jpeg", "png"));
            if (fc.showOpenDialog(d) != JFileChooser.APPROVE_OPTION) return;
            try {
                BufferedImage img = ImageIO.read(fc.getSelectedFile());
                if (img == null) throw new java.io.IOException();
                nuevaFoto[0] = fc.getSelectedFile();
                quitar[0] = false;
                vista.setIcon(new ImageIcon(Iconos.cubrir(img, 84, 84)));
                quitarFoto.setVisible(true);
            } catch (Exception ex) { d.error("Esa foto no se pudo abrir. Prueba con otra en JPG o PNG.", null); }
        });
        quitarFoto.addActionListener(e -> {
            nuevaFoto[0] = null; quitar[0] = true;
            vista.setIcon(Iconos.de("package", 40, Tema.TEXTO_SEC));
            quitarFoto.setVisible(false);
        });
        JPanel foto = Ui.limpio(new BorderLayout(16, 0));
        foto.add(vista, BorderLayout.WEST);
        Ui.Columna fb = new Ui.Columna();
        JPanel fila = Ui.fila(8);
        fila.add(elegir); fila.add(quitarFoto);
        fb.mas(fila, 8).mas(Ui.nota("Ayuda a encontrarlo rápido al vender"), 6);
        foto.add(fb, BorderLayout.CENTER);

        d.campo("Nombre", nombre, null).campoLibre(foto);
        d.pareja(Dialogo.campoCon("¿A cuánto lo vendes?", precio, null), campoConEtiqueta("¿Cuánto te cuesta?", costo, gana));
        d.pareja(Dialogo.campoCon("¿Cuántos tienes?", stock, null), Dialogo.campoCon("Avísame cuando queden", min, null));
        d.pareja(Dialogo.campoCon("Categoría", cat, "Elige una o escribe otra"), Dialogo.campoCon("Fecha de vencimiento", vence, "Vacío si no vence"));
        d.campo("Código de barras", codigo, "Escanéalo aquí con el lector");
        // El lector "pulsa Enter" al terminar: no debe guardar el formulario a medias.
        codigo.addActionListener(e -> codigo.transferFocus());

        d.confirmarCon(Ui.primario("Guardar producto", "check"), () -> {
            String n = nombre.getText().trim();
            if (n.isEmpty()) { d.error("Escribe el nombre del producto.", nombre); return; }
            double pr, co;
            int st, mi;
            String fv, cod = codigo.getText().trim();
            try { pr = Dinero.leer(precio.getText()); if (pr <= 0) throw new NumberFormatException(); }
            catch (NumberFormatException e) { d.error("Escribe a cuánto lo vendes, solo con números.", precio); return; }
            try { co = costo.getText().isBlank() ? pr * 0.7 : Dinero.leer(costo.getText()); }
            catch (NumberFormatException e) { d.error("El costo debe ser un número. Si no lo sabes, déjalo vacío.", costo); return; }
            try { st = stock.getText().isBlank() ? 0 : entero(stock); }
            catch (NumberFormatException e) { d.error("Escribe cuántos tienes con un número entero.", stock); return; }
            try { mi = min.getText().isBlank() ? 5 : Math.max(1, entero(min)); }
            catch (NumberFormatException e) { d.error("El aviso debe ser un número entero, por ejemplo 5.", min); return; }
            try { fv = leerFecha(vence.getText()); }
            catch (DateTimeParseException e) { d.error("Escribe la fecha así: 31/12/" + LocalDate.now().getYear(), vence); return; }
            if (!cod.isEmpty()) {
                Producto otro = g.buscarPorCodigo(cod);
                if (otro != null && otro != p) { d.error("Ese código ya es de \"" + otro.getNombre() + "\".", codigo); return; }
            }
            Object c = cat.getEditor().getItem();
            String categoria = c == null || c.toString().isBlank() ? "Otros" : c.toString().trim();
            for (String x : cats) if (x.equalsIgnoreCase(categoria)) categoria = x; // evita "bebidas" y "Bebidas"
            Producto x = p;
            if (x == null) {
                x = new Producto(GestorDatos.nuevoId("P"), n, categoria, co, pr, 0, mi, cod, "", fv);
                g.getProductos().add(x);
            } else {
                x.setNombre(n); x.setCategoria(categoria); x.setPrecio(pr); x.setCostoProveedor(co);
                x.setStockMin(mi); x.setCodigoBarras(cod); x.setFechaVence(fv);
            }
            g.ajustarStock(x, st, p == null ? "Cantidad inicial" : "Corregido a mano");
            if (nuevaFoto[0] != null) {
                try { x.setFoto(guardarFoto(x, nuevaFoto[0])); }
                catch (Exception e) { Toast.error(padre, "El producto se guardó, pero la foto no."); }
            } else if (quitar[0]) x.setFoto("");
            g.guardarTodo();
            Bitacora.registrar((p == null ? "Producto agregado: " : "Producto editado: ") + n);
            r[0] = x;
            d.dispose();
        });
        d.abrir();
        return r[0];
    }

    private static JPanel campoConEtiqueta(String nombre, JComponent c, JLabel ayuda) {
        Ui.Columna f = new Ui.Columna();
        f.mas(Dialogo.campoCon(nombre, c, null), 0).mas(ayuda, 4);
        return f;
    }

    /** Guarda una copia reducida en data/fotos para no depender del archivo original. */
    private static String guardarFoto(Producto p, File origen) throws Exception {
        BufferedImage o = ImageIO.read(origen);
        double e = Math.min(1, 480.0 / Math.max(o.getWidth(), o.getHeight()));
        Path dir = Paths.get("data/fotos");
        Files.createDirectories(dir);
        String archivo = p.getId() + "-" + System.currentTimeMillis() + ".jpg";
        ImageIO.write(Iconos.cubrir(o, Math.max(1, (int) (o.getWidth() * e)), Math.max(1, (int) (o.getHeight() * e))), "jpg", dir.resolve(archivo).toFile());
        if (!p.getFoto().isBlank()) Files.deleteIfExists(dir.resolve(p.getFoto()));
        return archivo;
    }

    /** Llegó mercancía: suma al inventario y actualiza costo y vencimiento. */
    public static boolean entrada(Component padre, Producto p) {
        GestorDatos g = GestorDatos.getInstancia();
        boolean[] ok = {false};
        Dialogo d = new Dialogo(padre, "Llegó mercancía", p.getNombre() + ". Ahora tienes " + p.getStock() + ".", 460);
        JTextField cant = Ui.campo("", "0");
        JTextField costo = Ui.campo(Dinero.campo(p.getCostoProveedor()), "0");
        JTextField vence = Ui.campo("", "día/mes/año");
        JTextField prov = Ui.campo("", "Opcional");
        for (Proveedor x : g.getProveedores()) if (x.getId().equals(p.getProveedorId())) prov.setText(x.getNombre());
        d.campo("¿Cuántos llegaron?", cant, null);
        d.pareja(Dialogo.campoCon("¿Cuánto te costó cada uno?", costo, null), Dialogo.campoCon("¿Cuándo vencen?", vence, "Vacío si no vencen"));
        d.campo("¿Quién te lo trajo?", prov, null);
        d.confirmarCon(Ui.primario("Sumar al inventario", "plus"), () -> {
            int c;
            double co;
            String fv;
            try { c = entero(cant); if (c <= 0) throw new NumberFormatException(); }
            catch (NumberFormatException e) { d.error("Escribe cuántos llegaron, con un número entero.", cant); return; }
            try { co = costo.getText().isBlank() ? p.getCostoProveedor() : Dinero.leer(costo.getText()); }
            catch (NumberFormatException e) { d.error("El costo debe ser un número.", costo); return; }
            try { fv = leerFecha(vence.getText()); }
            catch (DateTimeParseException e) { d.error("Escribe la fecha así: 31/12/" + LocalDate.now().getYear(), vence); return; }
            String np = prov.getText().trim();
            Proveedor pv = null;
            for (Proveedor x : g.getProveedores()) if (x.getNombre().equalsIgnoreCase(np)) pv = x;
            if (pv == null && !np.isEmpty()) { pv = new Proveedor(GestorDatos.nuevoId("PR"), np, ""); g.getProveedores().add(pv); }
            if (pv != null) p.setProveedorId(pv.getId());
            // Si todavía queda producto viejo, manda la fecha más próxima: es la que hay que vigilar.
            if (!fv.isEmpty() && (p.getStock() == 0 || p.getFechaVence().isBlank() || fv.compareTo(p.getFechaVence()) < 0)) p.setFechaVence(fv);
            g.registrarCompra(pv == null ? "" : pv.getId(), List.of(new CompraProveedor.ItemC(p.getId(), c, co)), fv);
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        return ok[0];
    }

    public static void historial(Component padre, Producto p) {
        List<MovimientoInventario> movs = GestorDatos.getInstancia().movimientosDe(p.getId());
        Dialogo d = new Dialogo(padre, "Entradas y salidas", p.getNombre(), 560);
        if (movs.isEmpty()) {
            d.campoLibre(Ui.vacio("history", "Sin movimientos todavía", "Aquí verás cada venta y cada llegada de mercancía.", null));
        } else {
            Tabla<MovimientoInventario> t = new Tabla<MovimientoInventario>((a, b) -> a == b, x -> {})
                    .columna("Qué pasó", 0, false, m -> Tabla.doble(m.getMotivo().isBlank() ? nombre(m) : m.getMotivo(), Ui.cuando(m.getFecha()), null))
                    .columna("Cambio", 110, true, m -> {
                        int dif = m.getStockDespues() - m.getStockAntes();
                        return Ui.etiqueta((dif > 0 ? "+" : "") + dif, Tema.negrita(16), dif >= 0 ? Tema.PRIMARIO_TXT : Tema.ROJO);
                    })
                    .columna("Quedaron", 110, true, m -> Ui.fuerte(String.valueOf(m.getStockDespues()), 15)).lista();
            t.poner(movs);
            JScrollPane sp = Ui.scroll(t);
            sp.setPreferredSize(new Dimension(560, 360));
            d.campoLibre(sp);
        }
        d.botones(Ui.al(Ui.primario("Cerrar", null), d::dispose));
        d.abrir();
    }

    private static String nombre(MovimientoInventario m) {
        return switch (m.getTipo()) { case ENTRADA -> "Entrada"; case VENTA -> "Venta"; case AJUSTE -> "Corregido a mano"; };
    }
}

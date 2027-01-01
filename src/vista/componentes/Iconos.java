package vista.componentes;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import dominio.Producto;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import javax.swing.Icon;

/** Iconos vectoriales (Lucide) y el dibujo y color que representan a cada producto. */
public final class Iconos {
    private static final Map<String, FlatSVGIcon> CACHE = new HashMap<>();
    private static final Map<String, BufferedImage> FOTOS = new HashMap<>();

    private Iconos() {}

    public static Icon de(String nombre, int tam, Color color) {
        return CACHE.computeIfAbsent(nombre + tam + color.getRGB(), k -> {
            try (InputStream in = Recursos.abrir("iconos/" + nombre + ".svg")) {
                FlatSVGIcon ic = new FlatSVGIcon(in).derive(tam, tam);
                ic.setColorFilter(new FlatSVGIcon.ColorFilter(c -> color));
                return ic;
            } catch (Exception e) {
                throw new IllegalStateException("Falta el icono " + nombre, e);
            }
        });
    }

    // palabra clave -> icono. El orden importa: gana la primera coincidencia.
    private static final String[][] DIBUJOS = {
        {"helad|paleta helada", "ice-cream-cone"}, {"cafe|te |chocolate caliente", "coffee"},
        {"leche|yogur|crema|queso|lacteo", "milk"}, {"huevo", "egg"}, {"jamon|carne|pollo|salchich|embutid", "beef"},
        {"pan |panad|croissant|tortilla|bolillo|arepa", "croissant"}, {"manzana|fruta|platano|naranja (|limon|uva", "apple"},
        {"zanahoria|verdura|tomate|cebolla|papa (|chile", "carrot"}, {"cerveza|vino|licor", "beer"},
        {"refresco|agua|jugo|bebida|gaseosa|soda", "cup-soda"}, {"galleta", "cookie"},
        {"dulce|paleta|caramelo|chicle|chocolate|papas|botana|snack", "candy"},
        {"atun|sardina|pescado|marisco", "fish"}, {"arroz|frijol|harina|pasta|cereal|azucar|sal |grano|avena", "wheat"},
        {"jabon|shampoo|champu|bano|higienico|higiene", "bath"}, {"detergente|limpi|cloro|suavizante", "spray-can"},
        {"panal|bebe", "baby"}, {"perro|gato|mascota|croqueta", "dog"}, {"medicina|pastilla|farmacia", "pill"},
        {"cuaderno|lapiz|papeleria|pluma", "pencil"}, {"electronica|cable|audifono|laptop|mouse|monitor|pila", "cable"},
        {"silla|oficina|mueble", "armchair"}, {"abarrote|despensa|enlatad", "shopping-basket"}
    };

    private static final Color[] CLAROS = {new Color(0x1D5A9E), new Color(0xA04A00), new Color(0x2C7020),
        new Color(0x00707A), new Color(0xA82C5C), new Color(0x7A5600), new Color(0x6A45A8), new Color(0x4D5F57)};
    private static final Color[] OSCUROS = {new Color(0x92C0F2), new Color(0xF5AE78), new Color(0x9BD58C),
        new Color(0x74D0D9), new Color(0xF29BBD), new Color(0xE3C26A), new Color(0xC3ABF0), new Color(0xB5C6BD)};

    public static String sinAcentos(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static String dibujo(Producto p) {
        for (String texto : new String[]{sinAcentos(p.getNombre()) + " ", sinAcentos(p.getCategoria()) + " "}) {
            for (String[] d : DIBUJOS) {
                for (String clave : d[0].split("\\|")) {
                    if (texto.startsWith(clave) || texto.contains(" " + clave)) return d[1];
                }
            }
        }
        return "package";
    }

    private static int tono(String categoria) {
        String c = sinAcentos(categoria);
        String[] fijas = {"lacteo", "pan", "fruta", "bebida", "botana", "despensa", "limpieza"};
        for (int i = 0; i < fijas.length; i++) if (c.startsWith(fijas[i])) return i;
        return Math.floorMod(c.hashCode(), CLAROS.length);
    }

    public static Color color(Producto p) {
        return (Tema.esOscuro() ? OSCUROS : CLAROS)[tono(p.getCategoria())];
    }

    public static Color fondo(Producto p) { return Tema.mezcla(color(p), Tema.TARJETA, Tema.esOscuro() ? .16 : .11); }

    public static Icon producto(Producto p, int tam) { return de(dibujo(p), tam, color(p)); }

    /** Foto del producto recortada al tamaño pedido, o null si no tiene. */
    public static BufferedImage foto(Producto p, int w, int h) {
        if (p.getFoto().isBlank() || w <= 0 || h <= 0) return null;
        String clave = p.getFoto() + "@" + w + "x" + h;
        if (FOTOS.containsKey(clave)) return FOTOS.get(clave);
        if (FOTOS.size() > 600) FOTOS.clear();
        BufferedImage r = null;
        try {
            Path ruta = Paths.get("data/fotos", p.getFoto());
            BufferedImage o = ImageIO.read(ruta.toFile());
            if (o != null) r = cubrir(o, w, h);
        } catch (Exception ignored) {} // foto borrada o dañada: se usa el dibujo
        FOTOS.put(clave, r);
        return r;
    }

    /** Escala y centra para llenar w x h sin deformar. */
    public static BufferedImage cubrir(BufferedImage o, int w, int h) {
        double e = Math.max((double) w / o.getWidth(), (double) h / o.getHeight());
        int nw = (int) Math.ceil(o.getWidth() * e), nh = (int) Math.ceil(o.getHeight() * e);
        BufferedImage r = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = r.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, w, h);
        g.drawImage(o, (w - nw) / 2, (h - nh) / 2, nw, nh, null);
        g.dispose();
        return r;
    }
}

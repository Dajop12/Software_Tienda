package servicio;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

/** Ajustes de la tienda (nombre, moneda, impuesto, apariencia) en data/tienda.properties. */
public class ConfigTienda {
    private static final Path ARCHIVO = Paths.get("data/tienda.properties");
    private static final Properties P = new Properties();

    static { recargar(); }

    private ConfigTienda() {}

    public static synchronized void recargar() {
        P.clear();
        if (!Files.exists(ARCHIVO)) return;
        try (Reader r = Files.newBufferedReader(ARCHIVO, StandardCharsets.UTF_8)) {
            P.load(r);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("No se pudo leer " + ARCHIVO + ": " + e.getMessage());
        }
    }

    public static synchronized void guardar() {
        try {
            Files.createDirectories(ARCHIVO.getParent());
            try (Writer w = Files.newBufferedWriter(ARCHIVO, StandardCharsets.UTF_8)) {
                P.store(w, "Ajustes de la tienda");
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudieron guardar los ajustes: " + e.getMessage(), e);
        }
    }

    public static synchronized String get(String clave, String porDefecto) { return P.getProperty(clave, porDefecto); }
    public static synchronized void set(String clave, String valor) { P.setProperty(clave, valor == null ? "" : valor); }

    public static boolean tieneNombre() { return !get("nombre", "").isBlank(); }
    public static String nombre() { return tieneNombre() ? get("nombre", "") : "Mi Tienda"; }
    public static String direccion() { return get("direccion", ""); }
    public static String telefono() { return get("telefono", ""); }
    /** NIT o identificación fiscal de la tienda, para la factura. */
    public static String documento() { return get("documento", ""); }
    public static String mensajeTicket() { return get("mensaje", "¡Gracias por su compra!"); }
    public static String simbolo() { return get("simbolo", "$"); }
    /** true: 1.500 (sin centavos). false: 1,500.00 */
    public static boolean sinCentavos() { return "sin_centavos".equals(get("formato", "con_centavos")); }
    public static boolean oscuro() { return "oscuro".equals(get("tema", "claro")); }
    public static boolean bienvenidaPendiente() { return "pendiente".equals(get("bienvenida", "")); }

    /** Porcentaje de impuesto ya incluido en los precios (0 = no mostrar en el ticket). */
    public static double iva() {
        try { return Math.max(0, Double.parseDouble(get("iva", "16"))); }
        catch (NumberFormatException e) { return 0; }
    }
}

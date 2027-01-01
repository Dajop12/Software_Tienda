package servicio;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Formato y lectura de dinero según los ajustes de la tienda, sin depender del idioma del equipo. */
public class Dinero {
    private Dinero() {}

    /** $1,234.50 o $1.235 según el formato elegido. */
    public static String fmt(double monto) {
        boolean sin = ConfigTienda.sinCentavos();
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.US);
        if (sin) { s.setGroupingSeparator('.'); s.setDecimalSeparator(','); }
        DecimalFormat f = new DecimalFormat(sin ? "#,##0" : "#,##0.00", s);
        f.setRoundingMode(java.math.RoundingMode.HALF_UP);
        String n = f.format(Math.abs(monto));
        boolean cero = n.chars().noneMatch(c -> c >= '1' && c <= '9');
        return (monto < 0 && !cero ? "-" : "") + ConfigTienda.simbolo() + n;
    }

    /** Texto editable para un campo: sin símbolo ni separador de miles. */
    public static String campo(double monto) {
        if (monto == Math.rint(monto)) return String.valueOf((long) monto);
        return String.format(Locale.ROOT, "%.2f", monto);
    }

    /** Número plano con punto decimal, para CSV. */
    public static String plano(double monto) { return String.format(Locale.ROOT, "%.2f", monto); }

    /**
     * Lee lo que escribió la persona: "1,234.50", "$ 12.5", "12,50" o "1.500" (sin centavos).
     * Lanza NumberFormatException si no es un monto.
     */
    public static double leer(String texto) {
        String t = texto == null ? "" : texto.replace(ConfigTienda.simbolo(), "").replaceAll("\\s", "");
        if (!t.matches("[0-9][0-9.,]*|[.,][0-9]+")) throw new NumberFormatException("monto");
        int ult = Math.max(t.lastIndexOf('.'), t.lastIndexOf(','));
        if (ult < 0) return Double.parseDouble(t);
        char sep = t.charAt(ult);
        int cola = t.length() - ult - 1;
        boolean unico = t.indexOf(sep) == ult;
        boolean mezcla = t.indexOf(sep == '.' ? ',' : '.') >= 0;
        boolean miles = !unico || (!mezcla && cola == 3 && (sep == ',' || ConfigTienda.sinCentavos()));
        if (miles) return Double.parseDouble(t.replaceAll("[.,]", ""));
        String entero = t.substring(0, ult).replaceAll("[.,]", "");
        return Double.parseDouble((entero.isEmpty() ? "0" : entero) + "." + (cola == 0 ? "0" : t.substring(ult + 1)));
    }

    /** Montos redondos con los que suele pagar un cliente (mayores que el total). */
    public static List<Double> sugerencias(double total, int max) {
        List<Double> r = new ArrayList<>();
        for (double paso : new double[]{10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000}) {
            double m = Math.ceil((total + 0.001) / paso) * paso;
            if (!r.contains(m) && r.size() < max) r.add(m);
        }
        r.sort(null);
        return r;
    }
}

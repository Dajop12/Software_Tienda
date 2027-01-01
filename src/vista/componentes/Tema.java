package vista.componentes;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.swing.UIManager;

/**
 * Identidad visual: colores, tipografía y medidas. Todo color de la app sale de aquí.
 * Los colores cambian con aplicar(); las ventanas se reconstruyen después para tomarlos.
 */
public final class Tema {
    private Tema() {}

    public static Color FONDO, TARJETA, HUNDIDO, BORDE, TEXTO, TEXTO_SEC;
    public static Color PRIMARIO, PRIMARIO_HOVER, PRIMARIO_TXT, PRIMARIO_SUAVE;
    public static Color ROJO, ROJO_FUERTE, ROJO_SUAVE, AMBAR, AMBAR_SUAVE, AZUL, AZUL_SUAVE;
    public static Color MARCA, MARCA_HOVER, MARCA_ACTIVO, MARCA_TXT;
    /** Amarillo de etiqueta de precio: se reserva para la marca y los números que importan. */
    public static final Color SOL = new Color(0xFFC533);
    public static final Color TINTA = new Color(0x16241D);

    public static final int RADIO = 14;
    private static boolean oscuro;
    private static Font regular, negrita;

    public static boolean esOscuro() { return oscuro; }

    public static void aplicar(boolean modoOscuro) {
        oscuro = modoOscuro;
        cargarFuentes();
        if (oscuro) {
            FONDO = new Color(0x101714); TARJETA = new Color(0x19231E); HUNDIDO = new Color(0x131B17);
            BORDE = new Color(0x2D3B34); TEXTO = new Color(0xEDF3EF); TEXTO_SEC = new Color(0xA3B5AB);
            PRIMARIO = new Color(0x147A4D); PRIMARIO_HOVER = new Color(0x198F5B);
            PRIMARIO_TXT = new Color(0x6ADBA4); PRIMARIO_SUAVE = new Color(0x1B3A2C);
            ROJO = new Color(0xFF9485); ROJO_FUERTE = new Color(0xB93A2A); ROJO_SUAVE = new Color(0x43231E);
            AMBAR = new Color(0xFFD166); AMBAR_SUAVE = new Color(0x3F3316);
            AZUL = new Color(0x92C0F2); AZUL_SUAVE = new Color(0x1D3147);
            MARCA = new Color(0x0B2A20); MARCA_HOVER = new Color(0x123B2D);
            MARCA_ACTIVO = new Color(0x1A5240); MARCA_TXT = new Color(0xCFE3D9);
        } else {
            FONDO = new Color(0xF2F5F1); TARJETA = Color.WHITE; HUNDIDO = new Color(0xF7F9F6);
            BORDE = new Color(0xD9E1DA); TEXTO = TINTA; TEXTO_SEC = new Color(0x566860);
            PRIMARIO = new Color(0x0B7A4B); PRIMARIO_HOVER = new Color(0x08663E);
            PRIMARIO_TXT = new Color(0x0A6B42); PRIMARIO_SUAVE = new Color(0xE0F1E8);
            ROJO = new Color(0xB02E1F); ROJO_FUERTE = new Color(0xB93222); ROJO_SUAVE = new Color(0xFBE5E1);
            AMBAR = new Color(0x805300); AMBAR_SUAVE = new Color(0xFFF0C9);
            AZUL = new Color(0x1D5A9E); AZUL_SUAVE = new Color(0xE3EDF9);
            MARCA = new Color(0x0E3B2C); MARCA_HOVER = new Color(0x164C3A);
            MARCA_ACTIVO = new Color(0x1F5F49); MARCA_TXT = new Color(0xD5E7DE);
        }
        Map<String, String> d = new HashMap<>();
        d.put("@accentColor", hex(PRIMARIO));
        d.put("@background", hex(TARJETA));
        d.put("@foreground", hex(TEXTO));
        d.put("@disabledForeground", hex(TEXTO_SEC));
        d.put("@selectionBackground", hex(PRIMARIO_SUAVE));
        d.put("@selectionForeground", hex(TEXTO));
        d.put("@selectionInactiveBackground", hex(PRIMARIO_SUAVE));
        d.put("@selectionInactiveForeground", hex(TEXTO));
        d.put("Component.borderColor", hex(BORDE));
        d.put("Component.focusColor", hex(mezcla(PRIMARIO, TARJETA, .45)));
        d.put("Component.focusWidth", "1");
        d.put("Component.innerFocusWidth", "1");
        d.put("Component.arc", "18");
        d.put("TextComponent.arc", "18");
        d.put("Button.arc", "18");
        d.put("CheckBox.arc", "6");
        d.put("TextField.background", hex(HUNDIDO));
        d.put("PasswordField.background", hex(HUNDIDO));
        d.put("ComboBox.background", hex(HUNDIDO));
        d.put("ComboBox.buttonBackground", hex(HUNDIDO));
        d.put("TextField.placeholderForeground", hex(TEXTO_SEC));
        d.put("PasswordField.placeholderForeground", hex(TEXTO_SEC));
        d.put("TextField.margin", "6,12,6,12");
        d.put("PasswordField.margin", "6,12,6,12");
        d.put("ComboBox.padding", "6,12,6,12");
        d.put("ScrollBar.width", "12");
        d.put("ScrollBar.thumbArc", "999");
        d.put("ScrollBar.showButtons", "false");
        d.put("TableHeader.background", hex(TARJETA));
        d.put("TableHeader.foreground", hex(TEXTO_SEC));
        d.put("TableHeader.separatorColor", hex(TARJETA));
        d.put("TableHeader.bottomSeparatorColor", hex(BORDE));
        d.put("Table.gridColor", hex(BORDE));
        d.put("ToolTip.background", hex(oscuro ? BORDE : TINTA));
        d.put("ToolTip.foreground", "#ffffff");
        FlatLaf.setGlobalExtraDefaults(d);
        if (oscuro) FlatDarkLaf.setup(); else FlatLightLaf.setup();
        UIManager.put("defaultFont", fuente(15));
        // Textos de los diálogos del sistema en español, sin depender del idioma del equipo
        UIManager.put("FileChooser.openButtonText", "Abrir");
        UIManager.put("FileChooser.saveButtonText", "Guardar");
        UIManager.put("FileChooser.cancelButtonText", "Cancelar");
        UIManager.put("FileChooser.openDialogTitleText", "Elegir archivo");
        UIManager.put("FileChooser.saveDialogTitleText", "Guardar archivo");
        UIManager.put("FileChooser.lookInLabelText", "Buscar en:");
        UIManager.put("FileChooser.saveInLabelText", "Guardar en:");
        UIManager.put("FileChooser.fileNameLabelText", "Nombre:");
        UIManager.put("FileChooser.filesOfTypeLabelText", "Tipo:");
    }

    private static void cargarFuentes() {
        if (regular != null) return;
        regular = leerFuente("AtkinsonHyperlegible-Regular.ttf", Font.PLAIN);
        negrita = leerFuente("AtkinsonHyperlegible-Bold.ttf", Font.BOLD);
    }

    private static Font leerFuente(String archivo, int respaldo) {
        try (InputStream in = Recursos.abrir("fuentes/" + archivo)) {
            Font f = Font.createFont(Font.TRUETYPE_FONT, in);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(f);
            return f;
        } catch (Exception e) {
            return new Font(Font.SANS_SERIF, respaldo, 15);
        }
    }

    public static Font fuente(float tamano) { return regular.deriveFont(tamano); }
    public static Font negrita(float tamano) { return negrita.deriveFont(tamano); }

    public static String hex(Color c) { return String.format("#%06x", c.getRGB() & 0xFFFFFF); }

    /** Mezcla a sobre b: 1 = todo a, 0 = todo b. */
    public static Color mezcla(Color a, Color b, double p) {
        return new Color((int) (a.getRed() * p + b.getRed() * (1 - p)),
                (int) (a.getGreen() * p + b.getGreen() * (1 - p)),
                (int) (a.getBlue() * p + b.getBlue() * (1 - p)));
    }

    public static Graphics2D suave(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g2;
    }
}

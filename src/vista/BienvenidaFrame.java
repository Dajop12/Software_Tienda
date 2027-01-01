package vista;

import datos.GestorDatos;
import dominio.Usuario;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;
import servicio.AuthService;
import servicio.ConfigTienda;
import servicio.Sesion;
import vista.componentes.*;

/** Primer uso: nombre de la tienda, contraseña del jefe y con qué empezar. */
public class BienvenidaFrame extends JFrame {
    private final JPanel derecha = new JPanel(new GridBagLayout());
    private final JTextField tienda = Ui.campo("", "Ej. Abarrotes Lupita"), nombre = Ui.campo("", "Ej. Lupita");
    private final JPasswordField c1 = Ui.clave(), c2 = Ui.clave();
    private final JLabel error = Ui.etiqueta(" ", Tema.negrita(14), Tema.ROJO);

    public BienvenidaFrame() {
        super("Bienvenido");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Marca.icono());
        setSize(980, 660);
        setMinimumSize(new Dimension(820, 620));
        setLocationRelativeTo(null);
        JPanel raiz = new JPanel(new GridLayout(1, 2));
        raiz.add(LoginFrame.fachada());
        derecha.setBackground(Tema.TARJETA);
        raiz.add(derecha);
        setContentPane(raiz);
        paso1();
    }

    private void paso(int n, String titulo, String ayuda, JComponent cuerpo, JComponent botones) {
        error.setText(" ");
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.nota("Paso " + n + " de 3"), 0).mas(Ui.fuerte(titulo, 25), 4).mas(Ui.parrafo(ayuda, 340), 6);
        c.mas(cuerpo, 22).mas(error, 10).mas(botones, 8);
        c.setPreferredSize(new Dimension(350, c.getPreferredSize().height));
        derecha.removeAll();
        derecha.add(c);
        derecha.revalidate();
        derecha.repaint();
    }

    private JPanel botones(Runnable atras, JButton seguir) {
        JPanel p = Ui.limpio(new BorderLayout(10, 0));
        if (atras != null) p.add(Ui.al(Ui.grande(Ui.secundario("Atrás", null)), atras), BorderLayout.WEST);
        p.add(Ui.grande(seguir), BorderLayout.CENTER);
        getRootPane().setDefaultButton(seguir);
        return p;
    }

    private void foco(JComponent c) { SwingUtilities.invokeLater(c::requestFocusInWindow); }

    private void paso1() {
        paso(1, "¿Cómo se llama tu tienda?", "Saldrá en la pantalla y en tus tickets.", Dialogo.campoCon("Nombre de la tienda", tienda, null),
                botones(null, Ui.al(Ui.primario("Siguiente", null), () -> {
                    if (tienda.getText().isBlank()) { error.setText("Escribe el nombre de tu tienda."); foco(tienda); return; }
                    paso2();
                })));
        foco(tienda);
    }

    private void paso2() {
        Ui.Columna c = new Ui.Columna();
        c.mas(Dialogo.campoCon("Tu nombre", nombre, null), 0);
        c.mas(Dialogo.campoCon("Contraseña", c1, "Al menos " + AuthService.MIN_PASS + " letras o números"), 12);
        c.mas(Dialogo.campoCon("Escríbela otra vez", c2, null), 12);
        paso(2, "¿Quién es el jefe?", "Con esta contraseña entrarás a tu tienda. Guárdala bien.", c, botones(this::paso1, Ui.al(Ui.primario("Siguiente", null), () -> {
            if (nombre.getText().isBlank()) { error.setText("Escribe tu nombre."); foco(nombre); return; }
            if (c1.getPassword().length < AuthService.MIN_PASS) { error.setText("La contraseña es muy corta."); foco(c1); return; }
            if (!Arrays.equals(c1.getPassword(), c2.getPassword())) { error.setText("Las dos contraseñas no son iguales."); foco(c2); return; }
            paso3();
        })));
        foco(nombre);
    }

    private void paso3() {
        Ui.Columna c = new Ui.Columna();
        JButton ejemplo = opcion("Probar con ejemplos", "Productos de muestra para aprender", "shopping-basket", () -> terminar(true));
        c.mas(ejemplo, 0);
        c.mas(opcion("Empezar con mi tienda vacía", "Agregas tus propios productos", "store", () -> terminar(false)), 10);
        paso(3, "¿Cómo quieres empezar?", "Si pruebas con ejemplos, después puedes vaciar todo en Ajustes.", c,
                Ui.al(Ui.secundario("Atrás", null), this::paso2));
        getRootPane().setDefaultButton(null);
        foco(ejemplo);
    }

    private static JButton opcion(String t, String ayuda, String icono, Runnable r) {
        JButton b = Ui.al(Ui.secundario("", null), r);
        b.setLayout(new BorderLayout(14, 0));
        b.setMargin(new Insets(10, 16, 10, 16));
        b.add(new JLabel(Iconos.de(icono, 32, Tema.PRIMARIO_TXT)), BorderLayout.WEST);
        b.add(Tabla.doble(t, ayuda, null), BorderLayout.CENTER);
        b.setPreferredSize(new Dimension(340, 82));
        b.getAccessibleContext().setAccessibleName(t);
        return b;
    }

    private void terminar(boolean ejemplos) {
        GestorDatos g = GestorDatos.getInstancia();
        Usuario jefe = g.getUsuarios().get(0);
        jefe.setNombre(nombre.getText().trim());
        jefe.cambiarPass(new String(c1.getPassword()));
        if (ejemplos) g.guardarTodo(); else g.vaciar();
        ConfigTienda.set("nombre", tienda.getText().trim());
        ConfigTienda.set("bienvenida", "lista");
        ConfigTienda.guardar();
        Sesion.setActual(jefe);
        LoginFrame.abrirTienda(this, jefe);
    }
}

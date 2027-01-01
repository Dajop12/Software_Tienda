package vista;

import datos.GestorDatos;
import dominio.Usuario;
import java.awt.*;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.*;
import servicio.AuthService;
import servicio.ConfigTienda;
import vista.componentes.*;
import vista.dialogos.ClaveDialogo;

/** Entrada: toca tu nombre y escribe tu contraseña. */
public class LoginFrame extends JFrame {
    private final AuthService auth = AuthService.get();
    private final JPanel derecha = new JPanel(new GridBagLayout());
    private final Timer bloqueo = new Timer(500, e -> revisarBloqueo());
    private final JLabel mensaje = Ui.etiqueta(" ", Tema.negrita(15), Tema.ROJO);
    private JPasswordField clave;
    private JButton entrar;
    private boolean estabaBloqueado;

    public LoginFrame() {
        super(ConfigTienda.nombre());
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Marca.icono());
        setSize(980, 640);
        setMinimumSize(new Dimension(820, 560));
        setLocationRelativeTo(null);
        JPanel raiz = new JPanel(new GridLayout(1, 2));
        raiz.add(fachada());
        derecha.setBackground(Tema.TARJETA);
        raiz.add(derecha);
        setContentPane(raiz);
        List<Usuario> us = activos();
        if (us.size() == 1) pedirClave(us.get(0)); else elegirPersona();
        bloqueo.start();
    }

    @Override public void dispose() { bloqueo.stop(); super.dispose(); }

    private static List<Usuario> activos() { return GestorDatos.getInstancia().getUsuarios().stream().filter(Usuario::isActivo).toList(); }

    static JPanel fachada() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(new Color(0x0E3B2C));
        p.add(new Toldo(54, 110), BorderLayout.NORTH);
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.etiqueta("<html><div style='width:270px'>" + Ui.escapar(ConfigTienda.nombre()) + "</div></html>", Tema.negrita(42), Color.WHITE), 0);
        c.mas(Ui.etiqueta("<html><div style='width:250px'>Vende, cobra y lleva las cuentas de tu tienda sin complicarte.</div></html>", Tema.fuente(18), new Color(0xCFE3D9)), 14);
        c.setBorder(Ui.margen(0, 44, 48));
        p.add(c, BorderLayout.SOUTH);
        return p;
    }

    private void contenido(JComponent c) {
        derecha.removeAll();
        c.setPreferredSize(new Dimension(340, c.getPreferredSize().height));
        derecha.add(c);
        derecha.revalidate();
        derecha.repaint();
    }

    private void elegirPersona() {
        clave = null;
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte("¿Quién eres?", 30), 0).mas(Ui.nota("Toca tu nombre para entrar"), 4);
        Ui.Columna l = new Ui.Columna();
        for (Usuario u : activos()) {
            JButton b = Ui.al(Ui.secundario("", null), () -> pedirClave(u));
            b.setLayout(new BorderLayout(14, 0));
            b.setMargin(new Insets(12, 14, 12, 14));
            b.add(Ui.inicial(u.getNombre(), 42), BorderLayout.WEST);
            b.add(Ui.fuerte(u.getNombre(), 17), BorderLayout.CENTER);
            b.add(new JLabel(Iconos.de("chevron-right", 20, Tema.TEXTO_SEC)), BorderLayout.EAST);
            b.setPreferredSize(new Dimension(320, 70));
            b.getAccessibleContext().setAccessibleName("Entrar como " + u.getNombre());
            l.mas(b, l.getComponentCount() == 0 ? 0 : 10);
        }
        JScrollPane s = Ui.scroll(Dialogo.ajustado(l));
        s.setPreferredSize(new Dimension(340, Math.min(330, l.getPreferredSize().height + 2)));
        c.mas(s, 24);
        contenido(c);
    }

    private void pedirClave(Usuario u) {
        Ui.Columna c = new Ui.Columna();
        JPanel cab = Ui.limpio(new BorderLayout(14, 0));
        cab.add(Ui.inicial(u.getNombre(), 56), BorderLayout.WEST);
        cab.add(Ui.fuerte("Hola, " + u.getNombre().split("\\s+")[0], 28), BorderLayout.CENTER);
        c.mas(cab, 0);
        clave = Ui.clave();
        c.mas(Dialogo.campoCon("Tu contraseña", clave, null), 26);
        mensaje.setText(" ");
        c.mas(mensaje, 8);
        entrar = Ui.grande(Ui.primario("Entrar", null));
        c.mas(Ui.al(entrar, () -> entrar(u)), 8);
        if (activos().size() > 1) c.mas(Ui.al(Ui.secundario("No soy " + u.getNombre().split("\\s+")[0], "arrow-left"), this::elegirPersona), 10);
        c.mas(Ui.nota("¿La olvidaste? Pide una nueva al jefe de la tienda."), 18);
        contenido(c);
        getRootPane().setDefaultButton(entrar);
        SwingUtilities.invokeLater(clave::requestFocusInWindow);
        revisarBloqueo();
    }

    private void revisarBloqueo() {
        if (clave == null) return;
        boolean b = auth.bloqueado();
        if (b) { mensaje.setText("Demasiados intentos. Espera " + auth.segundosRestantes() + " segundos."); entrar.setEnabled(false); }
        else if (estabaBloqueado) { mensaje.setText(" "); entrar.setEnabled(true); }
        estabaBloqueado = b;
    }

    private void entrar(Usuario u) {
        String p = new String(clave.getPassword());
        if (p.isEmpty()) { mensaje.setText("Escribe tu contraseña."); clave.requestFocusInWindow(); return; }
        entrar.setEnabled(false);
        entrar.setText("Entrando…");
        new SwingWorker<AuthService.Resultado, Void>() { // comprobar la clave tarda a propósito: fuera del hilo de la ventana
            @Override protected AuthService.Resultado doInBackground() { return auth.login(u.getUsername(), p); }
            @Override protected void done() {
                AuthService.Resultado r;
                try { r = get(); }
                catch (InterruptedException | ExecutionException e) { r = new AuthService.Resultado(false, "No se pudo entrar. Cierra y abre la app.", null); }
                entrar.setText("Entrar");
                entrar.setEnabled(!auth.bloqueado());
                if (!r.ok) { mensaje.setText(r.mensaje); clave.selectAll(); clave.requestFocusInWindow(); return; }
                if (r.debeCambiar && !ClaveDialogo.obligada(LoginFrame.this, r.usuario)) {
                    servicio.Sesion.limpiar();
                    mensaje.setText("Crea tu contraseña para poder entrar.");
                    return;
                }
                abrirTienda(LoginFrame.this, r.usuario);
            }
        }.execute();
    }

    static void abrirTienda(JFrame desde, Usuario u) {
        MainFrame m = new MainFrame(u);
        m.setVisible(true);
        desde.dispose();
        m.alEntrar();
    }
}

package vista;

import datos.GestorDatos;
import dominio.Usuario;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;
import servicio.BackupService;
import servicio.Bitacora;
import servicio.ConfigTienda;
import servicio.PushService;
import servicio.Sesion;
import vista.componentes.*;
import vista.dialogos.ClaveDialogo;
import vista.pantallas.*;

/** Ventana principal: menú a la izquierda y la sección elegida a la derecha. */
public class MainFrame extends JFrame {
    private final Usuario usuario;
    private final CardLayout cartas = new CardLayout();
    private final JPanel centro = new JPanel(cartas);
    private final Map<String, Pantalla> pantallas = new LinkedHashMap<>();
    private final Map<String, BotonMenu> menu = new LinkedHashMap<>();
    private String actual = "INICIO";

    public MainFrame(Usuario usuario) {
        super(ConfigTienda.nombre());
        this.usuario = usuario;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Marca.icono());
        setMinimumSize(new Dimension(1000, 640));
        setSize(1280, 800);
        setLocationRelativeTo(null);

        Ui.Columna lat = new Ui.Columna();
        agregar(lat, "INICIO", "Inicio", "house", new InicioPantalla(this));
        if (usuario.puedeVender()) agregar(lat, "VENDER", "Vender", "shopping-cart", new VenderPantalla(this));
        agregar(lat, "PRODUCTOS", "Productos", "package", new ProductosPantalla(this));
        if (usuario.puedeVender()) agregar(lat, "CLIENTES", "Clientes", "hand-coins", new ClientesPantalla(this));
        agregar(lat, "VENTAS", "Ventas", "receipt", new VentasPantalla(this));
        if (usuario.esAdmin()) {
            agregar(lat, "EQUIPO", "Equipo", "users", new EquipoPantalla(this));
            agregar(lat, "AJUSTES", "Ajustes", "settings", new AjustesPantalla(this));
        }
        centro.setBackground(Tema.FONDO);
        JPanel raiz = new JPanel(new BorderLayout());
        raiz.add(lateral(lat), BorderLayout.WEST);
        raiz.add(centro, BorderLayout.CENTER);
        setContentPane(raiz);

        int i = 1;
        for (String k : menu.keySet()) Ui.tecla(getRootPane(), "control " + i++, () -> mostrar(k));
        mostrar("INICIO");
    }

    /** Tareas de una sola vez al entrar; no se repiten al cambiar el tema. */
    public void alEntrar() {
        Bitacora.registrar("Entró al sistema: " + usuario.getUsername());
        new Thread(() -> {
            BackupService.copiaDiaria();
            PushService.alertarVencimientos(GestorDatos.getInstancia().proximosAVencer(7));
        }, "tareas-del-dia").start();
    }

    private void agregar(Ui.Columna lat, String clave, String nombre, String icono, Pantalla p) {
        pantallas.put(clave, p);
        centro.add(p, clave);
        BotonMenu b = new BotonMenu(nombre, icono);
        b.setToolTipText(nombre + " (Ctrl+" + (menu.size() + 1) + ")");
        b.addActionListener(e -> mostrar(clave));
        menu.put(clave, b);
        lat.mas(b, menu.size() == 1 ? 0 : 4);
    }

    private JPanel lateral(JPanel botones) {
        JPanel s = new JPanel(new BorderLayout());
        s.setBackground(Tema.MARCA);
        s.setPreferredSize(new Dimension(216, 0));
        Ui.Columna cab = new Ui.Columna();
        cab.mas(new Toldo(27, 34), 0);
        JLabel n = Ui.etiqueta("<html><div style='width:138px'>" + Ui.escapar(ConfigTienda.nombre()) + "</div></html>", Tema.negrita(20), Color.WHITE);
        n.setBorder(Ui.margen(18, 18, 20));
        cab.mas(n, 0);
        s.add(cab, BorderLayout.NORTH);
        JPanel medio = Ui.limpio(new BorderLayout());
        medio.setBorder(Ui.margen(0, 12, 0));
        medio.add(botones, BorderLayout.NORTH);
        s.add(medio, BorderLayout.CENTER);

        Ui.Columna pie = new Ui.Columna();
        pie.setBorder(Ui.margen(0, 12, 14));
        JPanel quien = Ui.limpio(new BorderLayout(10, 0));
        quien.setBorder(Ui.margen(0, 8, 8));
        quien.add(Ui.inicial(usuario.getNombre(), 36), BorderLayout.WEST);
        JPanel t = Ui.limpio(new GridLayout(2, 1));
        t.add(Ui.etiqueta(usuario.getNombre(), Tema.negrita(15), Color.WHITE));
        t.add(Ui.etiqueta(EquipoPantalla.papel(usuario.getRol())[1], Tema.fuente(13), Tema.MARCA_TXT));
        quien.add(t, BorderLayout.CENTER);
        pie.mas(quien, 0);
        BotonMenu clave = new BotonMenu("Mi contraseña", "key-round"), tema = new BotonMenu(Tema.esOscuro() ? "Modo claro" : "Modo oscuro", Tema.esOscuro() ? "sun" : "moon"),
                salir = new BotonMenu("Salir", "log-out");
        clave.addActionListener(e -> { if (ClaveDialogo.propia(this, usuario)) Toast.exito(this, "Contraseña actualizada."); });
        tema.addActionListener(e -> cambiarTema(!Tema.esOscuro()));
        salir.addActionListener(e -> salir());
        for (BotonMenu b : new BotonMenu[]{clave, tema, salir}) { b.compacto(); pie.mas(b, 0); }
        s.add(pie, BorderLayout.SOUTH);
        return s;
    }

    private void salir() {
        String aviso = GestorDatos.getInstancia().turnoAbierto(usuario.getUsername()) != null
                ? "Tu caja sigue abierta. Puedes salir y cerrarla después." : "Podrás volver a entrar con tu contraseña.";
        if (Dialogo.confirmar(this, "¿Salir?", aviso, "Salir")) cerrarSesion(null);
    }

    public void cerrarSesion(String mensaje) {
        Bitacora.registrar("Salió: " + usuario.getUsername());
        Sesion.limpiar();
        LoginFrame l = new LoginFrame();
        l.setVisible(true);
        dispose();
        if (mensaje != null) Toast.exito(l, mensaje);
    }

    public void cambiarTema(boolean oscuro) {
        ConfigTienda.set("tema", oscuro ? "oscuro" : "claro");
        ConfigTienda.guardar();
        Tema.aplicar(oscuro);
        reconstruir(actual, null);
    }

    /** Vuelve a crear la ventana en el mismo lugar para tomar nombre, moneda o colores nuevos. */
    public void reconstruir(String seccion, String mensaje) {
        MainFrame m = new MainFrame(usuario);
        m.setBounds(getBounds());
        m.setExtendedState(getExtendedState());
        m.mostrar(seccion);
        m.setVisible(true);
        dispose();
        if (mensaje != null) SwingUtilities.invokeLater(() -> Toast.exito(m, mensaje));
    }

    public void mostrar(String clave) {
        Pantalla p = pantallas.get(clave);
        if (p == null) return;
        actual = clave;
        menu.forEach((k, b) -> b.activo(k.equals(clave)));
        cartas.show(centro, clave);
        p.refrescar();
        actualizarAvisos();
    }

    public void nuevoProducto() { mostrar("PRODUCTOS"); ((ProductosPantalla) pantallas.get("PRODUCTOS")).nuevo(); }

    public void verProducto(dominio.Producto p) { mostrar("PRODUCTOS"); ((ProductosPantalla) pantallas.get("PRODUCTOS")).ver(p); }

    /** Número junto a "Productos" cuando algo está por acabarse. */
    public void actualizarAvisos() {
        BotonMenu b = menu.get("PRODUCTOS");
        if (b != null) b.aviso(GestorDatos.getInstancia().productosStockBajo().size());
    }

    public Usuario getUsuario() { return usuario; }

    private static class BotonMenu extends JButton {
        private final String icono;
        private boolean activo;
        private int aviso;

        BotonMenu(String t, String icono) {
            super(t);
            this.icono = icono;
            setFont(Tema.negrita(16));
            setIconTextGap(13);
            setHorizontalAlignment(SwingConstants.LEFT);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(Ui.margen(13, 14, 13));
            activo(false);
        }

        void compacto() { setFont(Tema.fuente(14)); setBorder(Ui.margen(8, 14, 8)); setIcon(Iconos.de(icono, 18, Tema.MARCA_TXT)); }

        void activo(boolean a) {
            activo = a;
            setForeground(a ? Color.WHITE : Tema.MARCA_TXT);
            setIcon(Iconos.de(icono, 22, a ? Tema.SOL : Tema.MARCA_TXT));
        }

        void aviso(int n) {
            aviso = n;
            getAccessibleContext().setAccessibleName(getText() + (n > 0 ? ", " + n + " por acabarse" : ""));
            repaint();
        }

        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = Tema.suave(g);
            if (activo || getModel().isRollover()) {
                g2.setColor(activo ? Tema.MARCA_ACTIVO : Tema.MARCA_HOVER);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 24, 24);
            }
            if (isFocusOwner()) {
                g2.setColor(Tema.SOL);
                g2.setStroke(new BasicStroke(2));
                g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 22, 22);
            }
            if (aviso > 0) {
                String t = aviso > 99 ? "99+" : String.valueOf(aviso);
                g2.setFont(Tema.negrita(13));
                int w = Math.max(24, g2.getFontMetrics().stringWidth(t) + 14), x = getWidth() - w - 10, y = (getHeight() - 24) / 2;
                g2.setColor(Tema.SOL);
                g2.fillRoundRect(x, y, w, 24, 24, 24);
                g2.setColor(Tema.TINTA);
                g2.drawString(t, x + (w - g2.getFontMetrics().stringWidth(t)) / 2, y + 17);
            }
            g2.dispose();
            super.paintComponent(g);
        }
    }
}

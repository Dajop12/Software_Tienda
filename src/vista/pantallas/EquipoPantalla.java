package vista.pantallas;

import datos.GestorDatos;
import dominio.Usuario;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import servicio.AuthService;
import servicio.Bitacora;
import vista.MainFrame;
import vista.componentes.*;
import vista.dialogos.ClaveDialogo;

/** Personas que usan la app y qué puede hacer cada una. Solo el jefe. */
public class EquipoPantalla extends Pantalla {
    private static final String[][] PAPELES = {
        {"ADMIN", "Jefe", "Puede hacer todo"},
        {"VENDEDOR", "Vendedor", "Vende, cobra y atiende el fiado. No ve costos ni ganancias"},
        {"CONSULTA", "Solo mirar", "Ve productos y ventas, sin cambiar nada"}
    };
    private final Tabla<Usuario> tabla;
    private final JPanel lista = Ui.limpio(new BorderLayout());
    private final Ui.Tarjeta ficha = new Ui.Tarjeta(new BorderLayout(), 20);

    public EquipoPantalla(MainFrame app) {
        super(app, "Equipo", "Quién puede usar la tienda y qué puede hacer");
        tabla = new Tabla<Usuario>((a, b) -> a.getId().equals(b.getId()), u -> pintarFicha())
                .columna("Persona", 0, false, u -> Tabla.doble(u.getNombre() + (esYo(u) ? " (tú)" : ""), "Usuario: " + u.getUsername(), Ui.inicial(u.getNombre(), 38)))
                .columna("Papel", 130, false, u -> Ui.texto(papel(u.getRol())[1]))
                .columna("Acceso", 130, true, u -> Tabla.suelta(u.isActivo() ? Ui.pastilla("Puede entrar", Tema.PRIMARIO_TXT, Tema.PRIMARIO_SUAVE)
                        : Ui.pastilla("Bloqueado", Tema.ROJO, Tema.ROJO_SUAVE), true)).lista();
        lista.add(Ui.scroll(tabla));
        add(listaYFicha(lista, ficha), BorderLayout.CENTER);
    }

    public static String[] papel(String rol) {
        for (String[] p : PAPELES) if (p[0].equals(rol)) return p;
        return PAPELES[2];
    }

    private boolean esYo(Usuario u) { return u.getUsername().equals(yo.getUsername()); }

    @Override protected JComponent acciones() { return Ui.al(Ui.primario("Agregar persona", "user-plus"), this::agregar); }

    @Override public void refrescar() {
        tabla.poner(GestorDatos.getInstancia().getUsuarios());
        pintarFicha();
    }

    private void pintarFicha() {
        Usuario u = tabla.elegido();
        if (u == null) {
            poner(ficha, Ui.vacio("users", "Toca una persona", "Aquí podrás cambiar su papel o su contraseña.", null));
            return;
        }
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte(u.getNombre(), 20), 0);
        c.mas(Ui.etiqueta("<html><div style='width:200px'><b>" + papel(u.getRol())[1] + ".</b> " + papel(u.getRol())[2] + ".</div></html>", Tema.fuente(15), Tema.TEXTO_SEC), 6);
        if (esYo(u)) {
            c.mas(Ui.al(Ui.secundario("Cambiar mi contraseña", "key-round"), () -> {
                if (ClaveDialogo.propia(this, u)) Toast.exito(this, "Contraseña actualizada.");
            }), 20);
            c.mas(Ui.parrafo("No puedes bloquearte ni eliminarte a ti mismo.", 250), 12);
        } else {
            c.mas(Ui.al(Ui.secundario("Cambiar papel", "user"), () -> cambiarPapel(u)), 20);
            c.mas(Ui.al(Ui.secundario("Contraseña nueva", "key-round"), () -> {
                if (ClaveDialogo.porJefe(this, u)) Toast.exito(this, "Contraseña nueva lista para " + u.getNombre() + ".");
            }), 8);
            c.mas(Ui.al(u.isActivo() ? Ui.secundario("Bloquear acceso", "lock") : Ui.primario("Permitir acceso", "lock-open"), () -> {
                u.setActivo(!u.isActivo());
                guardar("Usuario " + u.getUsername() + (u.isActivo() ? " activado" : " bloqueado"));
                Toast.exito(this, u.getNombre() + (u.isActivo() ? " ya puede entrar." : " ya no puede entrar."));
            }), 8);
            c.mas(Ui.al(Ui.peligro("Eliminar", "trash-2"), () -> {
                if (!Dialogo.confirmarPeligro(this, "¿Eliminar a " + u.getNombre() + "?", "Ya no podrá entrar. Sus ventas siguen en el historial.", "Eliminar")) return;
                GestorDatos.getInstancia().getUsuarios().remove(u);
                guardar("Usuario eliminado: " + u.getUsername());
            }), 8);
        }
        poner(ficha, c);
    }

    private void guardar(String nota) {
        GestorDatos.getInstancia().guardarTodo();
        Bitacora.registrar(nota);
        refrescar();
    }

    private static JPanel elegirPapel(String[] elegido) {
        Ui.Columna c = new Ui.Columna();
        ButtonGroup g = new ButtonGroup();
        for (String[] p : PAPELES) {
            JRadioButton r = new JRadioButton("<html><b>" + p[1] + "</b><br><span style='color:" + Tema.hex(Tema.TEXTO_SEC) + "'>" + p[2] + "</span></html>");
            r.setFont(Tema.fuente(15));
            r.setIconTextGap(12);
            r.setOpaque(false);
            r.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            r.setSelected(p[0].equals(elegido[0]));
            r.addActionListener(e -> elegido[0] = p[0]);
            g.add(r);
            c.mas(r, c.getComponentCount() == 0 ? 0 : 8);
        }
        return c;
    }

    private void cambiarPapel(Usuario u) {
        String[] rol = {u.getRol()};
        Dialogo d = new Dialogo(this, "¿Qué puede hacer " + u.getNombre() + "?", null, 460);
        d.campoLibre(elegirPapel(rol));
        d.confirmarCon(Ui.primario("Guardar", "check"), () -> {
            u.setRol(rol[0]);
            guardar("Rol cambiado: " + u.getUsername() + " -> " + rol[0]);
            d.dispose();
            Toast.exito(this, u.getNombre() + " ahora es: " + papel(rol[0])[1] + ".");
        });
        d.abrir();
    }

    private void agregar() {
        Dialogo d = new Dialogo(this, "Agregar persona", null, 460);
        JTextField nombre = Ui.campo("", "Ej. Ana López"), user = Ui.campo("", "Ej. ana");
        JPasswordField pass = Ui.clave();
        String[] rol = {"VENDEDOR"};
        d.campo("Nombre", nombre, null).campo("Usuario", user, "Corto y sin espacios").campo("Contraseña", pass, "Al menos " + AuthService.MIN_PASS + " letras o números");
        d.campoLibre(Ui.fuerte("¿Qué puede hacer?", 15)).campoLibre(elegirPapel(rol));
        nombre.addFocusListener(new java.awt.event.FocusAdapter() { // propone el usuario a partir del nombre
            @Override public void focusLost(java.awt.event.FocusEvent e) {
                if (user.getText().isBlank()) user.setText(Iconos.sinAcentos(nombre.getText()).trim().split("\\s+")[0].replaceAll("[^a-z0-9._-]", ""));
            }
        });
        d.confirmarCon(Ui.primario("Agregar", "check"), () -> {
            String n = nombre.getText().trim(), u = user.getText().trim(), p = new String(pass.getPassword());
            if (n.isEmpty()) { d.error("Escribe el nombre.", nombre); return; }
            if (!u.matches("[\\p{L}0-9._-]+")) { d.error("El usuario debe ser una sola palabra, sin espacios.", user); return; }
            List<Usuario> us = GestorDatos.getInstancia().getUsuarios();
            if (us.stream().anyMatch(x -> x.getUsername().equalsIgnoreCase(u))) { d.error("Ese usuario ya existe. Elige otro.", user); return; }
            if (p.length() < AuthService.MIN_PASS) { d.error("La contraseña necesita al menos " + AuthService.MIN_PASS + " letras o números.", pass); return; }
            Usuario x = new Usuario(GestorDatos.nuevoId("U"), n, u, p, rol[0], true);
            us.add(x);
            guardar("Usuario creado: " + u + " por " + yo.getUsername());
            tabla.elegir(x);
            d.dispose();
            Toast.exito(this, n + " ya puede entrar.");
        });
        d.abrir();
    }
}

package vista.dialogos;

import datos.GestorDatos;
import dominio.Usuario;
import java.awt.Component;
import java.util.Arrays;
import javax.swing.JPasswordField;
import servicio.AuthService;
import servicio.Bitacora;
import servicio.Sesion;
import vista.componentes.Dialogo;
import vista.componentes.Ui;

/** Cambio de contraseña: propio (pide la actual), obligado (clave de fábrica) o hecho por el jefe. */
public final class ClaveDialogo {
    private ClaveDialogo() {}

    public static boolean propia(Component padre, Usuario u) {
        return abrir(padre, u, "Cambiar mi contraseña", null, null, true);
    }

    /** El usuario acaba de entrar con la clave de fábrica. */
    public static boolean obligada(Component padre, Usuario u) {
        return abrir(padre, u, "Crea tu contraseña", "La contraseña 1234 la conoce todo el mundo. Elige una tuya para proteger la tienda.", "1234", false);
    }

    /** El jefe pone una contraseña nueva a alguien que la olvidó. */
    public static boolean porJefe(Component padre, Usuario u) {
        if (!Sesion.esJefe()) return false;
        return abrir(padre, u, "Contraseña nueva para " + u.getNombre(), "Díctasela a esa persona. La anterior deja de servir.", null, false);
    }

    private static boolean abrir(Component padre, Usuario u, String titulo, String ayuda, String actualConocida, boolean pedirActual) {
        boolean[] ok = {false};
        Dialogo d = new Dialogo(padre, titulo, ayuda, 420);
        JPasswordField actual = Ui.clave(), n1 = Ui.clave(), n2 = Ui.clave();
        if (pedirActual) d.campo("Contraseña actual", actual, null);
        d.campo("Contraseña nueva", n1, "Al menos " + AuthService.MIN_PASS + " letras o números");
        d.campo("Escríbela otra vez", n2, null);
        d.confirmarCon(Ui.primario("Guardar contraseña", "check"), () -> {
            char[] a = n1.getPassword();
            if (a.length < AuthService.MIN_PASS) { d.error("Usa al menos " + AuthService.MIN_PASS + " letras o números.", n1); return; }
            if (!Arrays.equals(a, n2.getPassword())) { d.error("Las dos no son iguales. Escríbelas de nuevo.", n2); return; }
            if (pedirActual || actualConocida != null) {
                AuthService.Resultado r = AuthService.get().cambiarPass(u, pedirActual ? new String(actual.getPassword()) : actualConocida, new String(a));
                if (!r.ok) { d.error(r.mensaje, actual); return; }
            } else {
                u.cambiarPass(new String(a));
                GestorDatos.getInstancia().guardarTodo();
                Bitacora.registrar("El jefe cambió la contraseña de " + u.getUsername());
            }
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        return ok[0];
    }
}

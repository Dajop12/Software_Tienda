package vista.dialogos;

import datos.GestorDatos;
import dominio.TurnoCaja;
import java.awt.Component;
import javax.swing.JLabel;
import javax.swing.JTextField;
import servicio.Dinero;
import servicio.Sesion;
import vista.componentes.Dialogo;
import vista.componentes.Tema;
import vista.componentes.Ui;

/** Abrir y cerrar la caja contando el dinero. */
public final class CajaDialogo {
    private CajaDialogo() {}

    public static boolean abrirCaja(Component padre, String vendedor) {
        boolean[] ok = {false};
        Dialogo d = new Dialogo(padre, "Abrir la caja", "Cuenta el dinero que hay en el cajón antes de empezar. Así, al cerrar, la app te dice si falta o sobra.", 440);
        JTextField fondo = Ui.campo("", "0");
        d.campo("¿Cuánto dinero hay en el cajón?", fondo, "Si está vacío, deja 0");
        d.confirmarCon(Ui.primario("Abrir la caja", "lock-open"), () -> {
            double f;
            try { f = fondo.getText().isBlank() ? 0 : Dinero.leer(fondo.getText()); }
            catch (NumberFormatException e) { d.error("Escribe solo números, por ejemplo 200.", fondo); return; }
            GestorDatos.getInstancia().abrirTurno(vendedor, f);
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        return ok[0];
    }

    public static boolean cerrarCaja(Component padre, String vendedor) {
        GestorDatos g = GestorDatos.getInstancia();
        TurnoCaja t = g.turnoAbierto(vendedor);
        if (t == null) return false;
        GestorDatos.ResumenTurno r = g.resumenTurno(t);
        boolean[] ok = {false};
        Dialogo d = new Dialogo(padre, "Cerrar la caja", "Cuenta el dinero del cajón y escríbelo abajo.", 440);
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.dato("Dinero inicial", Dinero.fmt(t.getFondoInicial())), 0);
        c.mas(Ui.dato("Ventas en efectivo", Dinero.fmt(r.efectivo())), 8);
        c.mas(Ui.dato("Pagos de fiado", Dinero.fmt(r.abonos())), 8);
        if (r.devoluciones() > 0) c.mas(Ui.dato("Devoluciones", "-" + Dinero.fmt(r.devoluciones())), 8);
        c.mas(Ui.linea(), 12);
        c.mas(Ui.dato("Debe haber en el cajón", Dinero.fmt(r.esperado()), Tema.PRIMARIO_TXT), 12);
        d.campoLibre(c);
        JTextField contado = Ui.campo("", "0");
        d.campo("¿Cuánto contaste?", contado, null);
        JLabel dif = Ui.etiqueta(" ", Tema.negrita(16), Tema.TEXTO);
        d.campoLibre(dif);
        Ui.alCambiar(contado, () -> {
            try {
                double x = Dinero.leer(contado.getText()) - r.esperado();
                dif.setText(Math.abs(x) < 0.005 ? "Cuadra perfecto" : Ticket.diferencia(x) + "n " + Dinero.fmt(Math.abs(x)));
                dif.setForeground(Math.abs(x) < 0.005 ? Tema.PRIMARIO_TXT : x > 0 ? Tema.AMBAR : Tema.ROJO);
            } catch (NumberFormatException e) { dif.setText(" "); }
        });
        d.confirmarCon(Ui.primario("Cerrar la caja", "lock"), () -> {
            double x;
            try { x = Dinero.leer(contado.getText()); }
            catch (NumberFormatException e) { d.error("Escribe cuánto dinero contaste. Si no hay nada, pon 0.", contado); return; }
            g.cerrarTurno(vendedor, x);
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        if (ok[0]) Ticket.mostrar(padre, "Caja cerrada", Ticket.deCierre(t, Sesion.esJefe()));
        return ok[0];
    }
}

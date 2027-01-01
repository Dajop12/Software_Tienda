package vista.dialogos;

import datos.GestorDatos;
import dominio.Cliente;
import java.awt.Component;
import java.util.function.BiFunction;
import javax.swing.JTextField;
import servicio.Bitacora;
import servicio.Dinero;
import servicio.Sesion;
import vista.componentes.Dialogo;
import vista.componentes.Ui;

/** Alta y edición de clientes, y movimientos de su cuenta. */
public final class ClienteDialogo {
    private ClienteDialogo() {}

    public static Cliente nuevo(Component padre) { return editar(padre, null); }

    /** Devuelve el cliente guardado o null si se canceló. */
    public static Cliente editar(Component padre, Cliente c) {
        Cliente[] r = {null};
        Dialogo d = new Dialogo(padre, c == null ? "Cliente nuevo" : "Editar cliente", null, 420);
        JTextField nombre = Ui.campo(c == null ? "" : c.getNombre(), "Ej. Doña Marta");
        JTextField tel = Ui.campo(c == null ? "" : c.getTelefono(), "Opcional");
        d.campo("Nombre", nombre, null).campo("Teléfono", tel, null);
        d.confirmarCon(Ui.primario("Guardar", "check"), () -> {
            String n = nombre.getText().trim();
            if (n.isEmpty()) { d.error("Escribe el nombre del cliente.", nombre); return; }
            GestorDatos g = GestorDatos.getInstancia();
            if (g.getClientes().stream().anyMatch(x -> x != c && x.getNombre().equalsIgnoreCase(n))) {
                d.error("Ya tienes un cliente con ese nombre. Agrégale algo para distinguirlo.", nombre);
                return;
            }
            Cliente x = c;
            if (x == null) { x = new Cliente(GestorDatos.nuevoId("C"), n, tel.getText().trim()); g.getClientes().add(x); }
            else { x.setNombre(n); x.setTelefono(tel.getText().trim()); }
            g.guardarTodo();
            Bitacora.registrar((c == null ? "Cliente creado: " : "Cliente editado: ") + n);
            r[0] = x;
            d.dispose();
        });
        d.abrir();
        return r[0];
    }

    /** El cliente paga. */
    public static boolean pagar(Component padre, Cliente c) {
        return movimiento(padre, "Recibir pago", c.getNombre() + " debe " + Dinero.fmt(c.getDeuda()) + ".", "¿Cuánto te paga?",
                Dinero.campo(c.getDeuda()), "Recibir pago", null, (m, nota) ->
                GestorDatos.getInstancia().abonarDeuda(c.getId(), m, cajero()) ? null
                        : "No puede pagar más de lo que debe (" + Dinero.fmt(c.getDeuda()) + ").");
    }

    /** Deuda que no viene de una venta de la app. */
    public static boolean cargar(Component padre, Cliente c) {
        JTextField nota = Ui.campo("", "Ej. Cuaderno viejo");
        return movimiento(padre, "Anotar deuda", "Úsalo para deudas que no cobraste en esta app. Lo que fías al vender se anota solo.",
                "¿Cuánto debe?", "", "Anotar deuda", nota, (m, n) ->
                GestorDatos.getInstancia().cargarDeuda(c.getId(), m, cajero(), n) ? null : "No se pudo anotar.");
    }

    private static String cajero() { return Sesion.getActual() == null ? "caja" : Sesion.getActual().getUsername(); }

    private static boolean movimiento(Component padre, String titulo, String ayuda, String pregunta, String valor,
                                      String accion, JTextField nota, BiFunction<Double, String, String> guardar) {
        boolean[] ok = {false};
        Dialogo d = new Dialogo(padre, titulo, ayuda, 420);
        JTextField monto = Ui.campo(valor, "0");
        d.campo(pregunta, monto, null);
        if (nota != null) d.campo("¿De qué es?", nota, "Opcional");
        d.confirmarCon(Ui.primario(accion, "check"), () -> {
            double m;
            try { m = Dinero.leer(monto.getText()); } catch (NumberFormatException e) { m = 0; }
            if (m <= 0) { d.error("Escribe un monto mayor que cero, solo con números.", monto); return; }
            String e = guardar.apply(m, nota == null ? "" : nota.getText());
            if (e != null) { d.error(e, monto); return; }
            ok[0] = true;
            d.dispose();
        });
        d.abrir();
        return ok[0];
    }
}

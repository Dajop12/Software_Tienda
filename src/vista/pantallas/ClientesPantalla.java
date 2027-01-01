package vista.pantallas;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.Pago;
import dominio.Venta;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import servicio.Bitacora;
import servicio.Dinero;
import vista.MainFrame;
import vista.componentes.*;
import vista.dialogos.ClienteDialogo;

/** Clientes y fiado: quién debe, cuánto, y su cuenta detallada. */
public class ClientesPantalla extends Pantalla {
    private final JTextField buscar = Ui.buscador("Buscar cliente");
    private final Tabla<Cliente> tabla;
    private final JScrollPane scroll;
    private final JPanel lista = Ui.limpio(new BorderLayout());
    private final Ui.Tarjeta ficha = new Ui.Tarjeta(new BorderLayout(), 20);
    private final JLabel resumen = Ui.nota("");
    private boolean soloDeben;

    public ClientesPantalla(MainFrame app) {
        super(app, "Clientes y fiado", "Quién te debe y cuánto");
        tabla = new Tabla<Cliente>((a, b) -> a.getId().equals(b.getId()), c -> pintarFicha())
                .columna("Cliente", 0, false, c -> Tabla.doble(c.getNombre(), c.getTelefono().isBlank() ? "Sin teléfono" : c.getTelefono(), Ui.inicial(c.getNombre(), 38)))
                .columna("Debe", 150, true, c -> c.getDeuda() > 0.005 ? Ui.etiqueta(Dinero.fmt(c.getDeuda()), Tema.negrita(16), Tema.ROJO)
                        : Ui.etiqueta("Nada", Tema.fuente(15), Tema.TEXTO_SEC)).lista();
        scroll = Ui.scroll(tabla);
        buscar.getAccessibleContext().setAccessibleName("Buscar cliente");
        Ui.alCambiar(buscar, this::pintarLista);
        JPanel barra = Ui.limpio(new BorderLayout(14, 0));
        barra.add(buscar, BorderLayout.CENTER);
        barra.add(centrado(Ui.opciones(List.of("Todos", "Solo los que deben"), 0, i -> { soloDeben = i == 1; pintarLista(); })), BorderLayout.EAST);
        JPanel centro = Ui.limpio(new BorderLayout(0, 14));
        centro.add(barra, BorderLayout.NORTH);
        centro.add(listaYFicha(lista, ficha), BorderLayout.CENTER);
        centro.add(resumen, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);
    }

    @Override protected JComponent acciones() { return Ui.al(Ui.primario("Cliente nuevo", "user-plus"), this::nuevo); }

    private void nuevo() {
        Cliente c = ClienteDialogo.nuevo(this);
        if (c == null) return;
        buscar.setText("");
        refrescar();
        tabla.elegir(c);
        pintarFicha();
        Toast.exito(this, c.getNombre() + " ya está en tu lista.");
    }

    @Override public void refrescar() { pintarLista(); }

    private void pintarLista() {
        GestorDatos g = GestorDatos.getInstancia();
        String q = Iconos.sinAcentos(buscar.getText()).trim();
        List<Cliente> cs = g.getClientes().stream().filter(c -> (!soloDeben || c.getDeuda() > 0.005)
                && Iconos.sinAcentos(c.getNombre() + " " + c.getTelefono()).contains(q))
                .sorted((a, b) -> Double.compare(b.getDeuda(), a.getDeuda()) != 0 ? Double.compare(b.getDeuda(), a.getDeuda()) : a.getNombre().compareToIgnoreCase(b.getNombre())).toList();
        tabla.poner(cs);
        poner(lista, !cs.isEmpty() ? scroll : g.getClientes().isEmpty()
                ? Ui.vacio("users", "Aún no hay clientes", "Agrega a las personas a las que les fías.", Ui.al(Ui.primario("Cliente nuevo", "user-plus"), this::nuevo))
                : !q.isEmpty() ? Ui.vacio("search", "No lo encontramos", "Prueba con menos letras.", null)
                : Ui.vacio("circle-check", "Nadie te debe", "Todas las cuentas están pagadas.", null));
        resumen.setText("En total te deben " + Dinero.fmt(g.deudasTotales()));
        pintarFicha();
    }

    private record Movimiento(String fecha, String texto, double monto) {}

    private void pintarFicha() {
        Cliente c = tabla.elegido();
        if (c == null) {
            poner(ficha, Ui.vacio("users", "Toca un cliente", "Aquí verás su cuenta y podrás recibir su pago.", null));
            return;
        }
        boolean debe = c.getDeuda() > 0.005;
        Ui.Columna f = new Ui.Columna();
        f.mas(Ui.fuerte(c.getNombre(), 20), 0);
        f.mas(Ui.nota(c.getTelefono().isBlank() ? "Sin teléfono" : c.getTelefono()), 2);
        f.mas(Ui.nota(debe ? "Debe" : "No debe nada"), 18);
        f.mas(Ui.etiqueta(Dinero.fmt(c.getDeuda()), Tema.negrita(36), debe ? Tema.ROJO : Tema.PRIMARIO_TXT), 0);
        if (debe) f.mas(Ui.al(Ui.primario("Recibir pago", "hand-coins"), () -> {
            if (ClienteDialogo.pagar(this, c)) {
                refrescar();
                Toast.exito(this, c.getDeuda() > 0.005 ? "Pago anotado. Todavía debe " + Dinero.fmt(c.getDeuda()) + "." : c.getNombre() + " ya no debe nada.");
            }
        }), 16);
        f.mas(Ui.al(Ui.secundario("Anotar deuda", "pencil"), () -> {
            if (ClienteDialogo.cargar(this, c)) { refrescar(); Toast.exito(this, "Ahora debe " + Dinero.fmt(c.getDeuda()) + "."); }
        }), debe ? 8 : 16);
        f.mas(Ui.al(Ui.secundario("Editar datos", "user"), () -> { if (ClienteDialogo.editar(this, c) != null) refrescar(); }), 8);

        List<Movimiento> ms = new ArrayList<>();
        for (Venta v : GestorDatos.getInstancia().getVentas()) {
            if (v.esCredito() && v.getClienteId().equals(c.getId()) && !v.isCancelada()) ms.add(new Movimiento(v.getFecha(), "Compra fiada", v.getTotal()));
        }
        for (Pago p : GestorDatos.getInstancia().getPagos()) {
            if (p.getClienteId().equals(c.getId())) ms.add(new Movimiento(p.getFecha(), p.getTipo() == Pago.Tipo.ABONO ? "Pagó" : p.getNota(), p.getTipo() == Pago.Tipo.ABONO ? -p.getMonto() : p.getMonto()));
        }
        if (!ms.isEmpty()) {
            ms.sort((a, b) -> b.fecha.compareTo(a.fecha));
            f.mas(Ui.linea(), 20).mas(Ui.fuerte("Su cuenta", 16), 16);
            for (Movimiento m : ms.subList(0, Math.min(30, ms.size()))) {
                JPanel r = Ui.limpio(new BorderLayout(8, 0));
                r.add(Tabla.doble(m.texto, Ui.cuando(m.fecha), null), BorderLayout.CENTER);
                r.add(Ui.etiqueta((m.monto > 0 ? "+" : "") + Dinero.fmt(m.monto), Tema.negrita(15), m.monto > 0 ? Tema.ROJO : Tema.PRIMARIO_TXT), BorderLayout.EAST);
                f.mas(r, 0);
            }
        }
        if (yo.esAdmin()) f.mas(Ui.al(Ui.peligro("Eliminar cliente", "trash-2"), () -> eliminar(c)), 20);
        poner(ficha, f);
    }

    private void eliminar(Cliente c) {
        if (c.getDeuda() > 0.005) { Toast.error(this, c.getNombre() + " todavía debe " + Dinero.fmt(c.getDeuda()) + ". Primero recibe su pago."); return; }
        if (!Dialogo.confirmarPeligro(this, "¿Eliminar a " + c.getNombre() + "?", "Saldrá de tu lista de clientes. Sus compras siguen en el historial.", "Eliminar")) return;
        GestorDatos.getInstancia().getClientes().remove(c);
        GestorDatos.getInstancia().guardarTodo();
        Bitacora.registrar("Cliente eliminado: " + c.getNombre());
        refrescar();
        Toast.exito(this, c.getNombre() + " se eliminó.");
    }
}

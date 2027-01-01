package vista.pantallas;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.TurnoCaja;
import dominio.Usuario;
import dominio.Venta;
import java.awt.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.*;
import servicio.Dinero;
import vista.MainFrame;
import vista.componentes.*;
import vista.dialogos.Factura;
import vista.dialogos.Ticket;

/** Historial de ventas y de cierres de caja. */
public class VentasPantalla extends Pantalla {
    private final JTextField buscar = Ui.buscador("Buscar por producto, cliente o folio");
    private final Tabla<Venta> ventas;
    private final Tabla<TurnoCaja> cierres;
    private final JScrollPane scVentas, scCierres;
    private final JPanel lista = Ui.limpio(new BorderLayout());
    private final Ui.Tarjeta ficha = new Ui.Tarjeta(new BorderLayout(), 20);
    private final JLabel resumen = Ui.nota("");
    private int filtro; // 0 hoy, 1 semana, 2 todas, 3 cierres

    public VentasPantalla(MainFrame app) {
        super(app, "Ventas", "Todo lo que has vendido y los cierres de caja");
        ventas = new Tabla<Venta>((a, b) -> a.getId().equals(b.getId()), v -> pintarFicha())
                .columna("Venta", 0, false, v -> Tabla.doble(productos(v), Ui.cuando(v.getFecha()) + " · " + nombre(v.getVendedor()), null))
                .columna("Pago", 130, false, v -> Tabla.suelta(v.isCancelada() ? Ui.pastilla("Cancelada", Tema.ROJO, Tema.ROJO_SUAVE) : v.esCredito()
                        ? Ui.pastilla("Fiado", Tema.AMBAR, Tema.AMBAR_SUAVE) : v.esEfectivo() ? Ui.pastilla("Efectivo", Tema.PRIMARIO_TXT, Tema.PRIMARIO_SUAVE)
                        : Ui.pastilla("Tarjeta", Tema.AZUL, Tema.AZUL_SUAVE), false))
                .columna("Total", 120, true, v -> Ui.etiqueta(Dinero.fmt(v.getTotal()), Tema.negrita(15), v.isCancelada() ? Tema.TEXTO_SEC : Tema.TEXTO)).lista();
        cierres = new Tabla<TurnoCaja>((a, b) -> a.getId().equals(b.getId()), t -> pintarFicha())
                .columna("Cierre", 0, false, t -> Tabla.doble(nombre(t.getVendedor()), Ui.cuando(t.getApertura()) + " a " + (t.abierto() ? "ahora" : t.getCierre().substring(11)), null))
                .columna("Vendió", 120, true, t -> Ui.fuerte(Dinero.fmt(t.abierto() ? GestorDatos.getInstancia().resumenTurno(t).ventas() : t.getTotalVentas()), 15))
                .columna("Caja", 130, true, t -> {
                    double d = t.getDiferencia();
                    return Tabla.suelta(t.abierto() ? Ui.pastilla("Abierta", Tema.AZUL, Tema.AZUL_SUAVE) : Math.abs(d) < 0.005 ? Ui.pastilla("Cuadra", Tema.PRIMARIO_TXT, Tema.PRIMARIO_SUAVE)
                            : Ui.pastilla(Ticket.diferencia(d) + "n " + Dinero.fmt(Math.abs(d)), d > 0 ? Tema.AMBAR : Tema.ROJO, d > 0 ? Tema.AMBAR_SUAVE : Tema.ROJO_SUAVE), true);
                }).lista();
        scVentas = Ui.scroll(ventas);
        scCierres = Ui.scroll(cierres);
        buscar.getAccessibleContext().setAccessibleName("Buscar venta");
        Ui.alCambiar(buscar, this::pintarLista);
        JPanel barra = Ui.limpio(new BorderLayout(14, 0));
        barra.add(buscar, BorderLayout.CENTER);
        List<String> ops = new ArrayList<>(List.of("Hoy", "7 días", "Todas"));
        if (yo.puedeVender()) ops.add("Cierres de caja");
        barra.add(centrado(Ui.opciones(ops, 0, i -> { filtro = i; pintarLista(); })), BorderLayout.EAST);
        JPanel centro = Ui.limpio(new BorderLayout(0, 14));
        centro.add(barra, BorderLayout.NORTH);
        centro.add(listaYFicha(lista, ficha), BorderLayout.CENTER);
        centro.add(resumen, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);
    }

    @Override protected JComponent acciones() {
        return yo.esAdmin() ? Ui.al(Ui.secundario("Reporte de hoy", "printer"), () -> Ticket.mostrar(this, "Reporte de hoy", Ticket.deReporte())) : null;
    }

    private static String productos(Venta v) {
        List<String> n = new ArrayList<>();
        for (Venta.Item it : v.getItems()) n.add((it.cantidad > 1 ? it.cantidad + " " : "") + it.nombre);
        return String.join(", ", n);
    }

    private static String nombre(String username) {
        for (Usuario u : GestorDatos.getInstancia().getUsuarios()) if (u.getUsername().equals(username)) return u.getNombre();
        return username;
    }

    private static String cliente(Venta v) {
        Cliente c = GestorDatos.getInstancia().buscarCliente(v.getClienteId());
        return c == null ? "" : c.getNombre();
    }

    @Override public void refrescar() { pintarLista(); }

    private void pintarLista() {
        buscar.setEnabled(filtro != 3);
        if (filtro == 3) {
            List<TurnoCaja> ts = new ArrayList<>(GestorDatos.getInstancia().getTurnos());
            if (!yo.esAdmin()) ts.removeIf(t -> !t.getVendedor().equals(yo.getUsername()));
            Collections.reverse(ts);
            cierres.poner(ts);
            poner(lista, ts.isEmpty() ? Ui.vacio("lock", "Sin cierres todavía", "Cada vez que cierres la caja quedará anotado aquí.", null) : scCierres);
            resumen.setText(" ");
        } else {
            String desde = filtro == 0 ? LocalDate.now().toString() : filtro == 1 ? LocalDate.now().minusDays(6).toString() : "";
            String q = Iconos.sinAcentos(buscar.getText()).trim();
            List<Venta> vs = new ArrayList<>();
            double total = 0;
            int n = 0;
            for (Venta v : GestorDatos.getInstancia().getVentas()) {
                if (v.getFecha().compareTo(desde) < 0) continue;
                if (!q.isEmpty() && !Iconos.sinAcentos(v.getFolio() + " " + productos(v) + " " + cliente(v)).contains(q)) continue;
                vs.add(v);
                if (!v.isCancelada()) { total += v.getTotal(); n++; }
            }
            Collections.reverse(vs);
            ventas.poner(vs);
            poner(lista, !vs.isEmpty() ? scVentas : !q.isEmpty() ? Ui.vacio("search", "No la encontramos", "Prueba con otra palabra o elige Todas.", null)
                    : Ui.vacio("receipt", filtro == 0 ? "Hoy no hay ventas todavía" : "Sin ventas todavía", "Cuando cobres, cada venta aparecerá aquí.",
                    yo.puedeVender() ? Ui.al(Ui.primario("Ir a vender", "shopping-cart"), () -> app.mostrar("VENDER")) : null));
            resumen.setText((n == 1 ? "1 venta" : n + " ventas") + " por " + Dinero.fmt(total));
        }
        pintarFicha();
    }

    private void pintarFicha() {
        if (filtro == 3) { fichaCierre(cierres.elegido()); return; }
        Venta v = ventas.elegido();
        if (v == null) {
            poner(ficha, Ui.vacio("receipt", "Toca una venta", "Aquí verás qué se vendió y podrás imprimir el ticket o la factura.", null));
            return;
        }
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte(Dinero.fmt(v.getTotal()), 32), 0);
        c.mas(Ui.nota(Ui.cuando(v.getFecha()) + " · " + nombre(v.getVendedor())), 2);
        if (v.isCancelada()) {
            JLabel l = Ui.etiqueta("<html><div style='width:185px'>Cancelada: " + Ui.escapar(v.getMotivoCancel()) + "</div></html>", Tema.fuente(15), Tema.ROJO);
            Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(), 12).color(Tema.ROJO_SUAVE, Tema.ROJO_SUAVE);
            t.add(l);
            c.mas(t, 12);
        }
        c.mas(Ui.linea(), 14);
        for (Venta.Item it : v.getItems()) c.mas(Ui.dato(it.cantidad + " x " + it.nombre, Dinero.fmt(it.subtotal())), 10);
        c.mas(Ui.linea(), 14);
        c.mas(Ui.dato("Pagó", v.esCredito() ? "Fiado a " + cliente(v) : v.esEfectivo() ? "Efectivo" : "Tarjeta"), 12);
        if (v.getCambio() > 0.005) c.mas(Ui.dato("Recibiste / diste", Dinero.fmt(v.getRecibido()) + " / " + Dinero.fmt(v.getCambio())), 8);
        if (yo.esAdmin()) c.mas(Ui.dato("Ganaste", Dinero.fmt(v.getGanancia())), 8);
        c.mas(Ui.dato("Folio", v.getFolio()), 8);
        c.mas(Ui.al(Ui.secundario("Ver e imprimir ticket", "printer"), () -> Ticket.mostrar(this, "Ticket", Ticket.deVenta(v))), 20);
        c.mas(Ui.al(Ui.secundario("Factura", "receipt"), () -> Factura.hacer(this, v, yo.puedeVender())), 8);
        if (!v.isCancelada() && yo.puedeVender()) c.mas(Ui.al(Ui.peligro("Cancelar venta", "undo-2"), () -> cancelar(v)), 8);
        poner(ficha, c);
    }

    private void fichaCierre(TurnoCaja t) {
        if (t == null) {
            poner(ficha, Ui.vacio("lock", "Toca un cierre", "Aquí verás las cuentas de esa caja.", null));
            return;
        }
        GestorDatos.ResumenTurno r = GestorDatos.getInstancia().resumenTurno(t);
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte(nombre(t.getVendedor()), 20), 0);
        c.mas(Ui.nota(t.abierto() ? "Abierta: " + Ui.cuando(t.getApertura()) : "Cerró: " + Ui.cuando(t.getCierre())), 2);
        c.mas(Ui.dato("Ventas", String.valueOf(r.numVentas())), 16);
        c.mas(Ui.dato("En efectivo", Dinero.fmt(r.efectivo())), 8).mas(Ui.dato("Con tarjeta", Dinero.fmt(r.tarjeta())), 8).mas(Ui.dato("Fiado", Dinero.fmt(r.fiado())), 8);
        c.mas(Ui.linea(), 14);
        c.mas(Ui.dato("Dinero inicial", Dinero.fmt(t.getFondoInicial())), 14).mas(Ui.dato("Pagos de fiado", Dinero.fmt(r.abonos())), 8);
        if (r.devoluciones() > 0) c.mas(Ui.dato("Devoluciones", "-" + Dinero.fmt(r.devoluciones())), 8);
        c.mas(Ui.dato(t.abierto() ? "Debe haber" : "Debía haber", Dinero.fmt(t.abierto() ? r.esperado() : t.getEfectivoEsperado())), 8);
        if (!t.abierto()) {
            c.mas(Ui.dato("Se contó", Dinero.fmt(t.getEfectivoContado())), 8);
            c.mas(Ui.al(Ui.secundario("Ver e imprimir", "printer"), () -> Ticket.mostrar(this, "Cierre de caja", Ticket.deCierre(t, yo.esAdmin()))), 20);
        }
        poner(ficha, c);
    }

    private void cancelar(Venta v) {
        Dialogo d = new Dialogo(this, "Cancelar venta", "Los productos vuelven al inventario" + (v.esCredito() ? " y se descuenta de lo que debe el cliente." : v.esEfectivo()
                ? ". Devuelve " + Dinero.fmt(v.getTotal()) + " al cliente." : ". Haz la devolución en tu terminal."), 420);
        JTextField motivo = Ui.campo("", "Ej. Se equivocó de producto");
        d.campo("¿Por qué se cancela?", motivo, null);
        d.botones(Ui.al(Ui.secundario("No, regresar", null), d::dispose), Ui.al(Ui.peligroFuerte("Cancelar venta", null), () -> {
            GestorDatos.ResultadoVenta r = GestorDatos.getInstancia().anularVenta(yo.getUsername(), v.getId(), motivo.getText());
            if (!r.ok) { d.error(r.mensaje, motivo); return; }
            d.dispose();
            refrescar();
            app.actualizarAvisos();
            Toast.exito(this, r.mensaje);
        }));
        d.abrir();
    }
}

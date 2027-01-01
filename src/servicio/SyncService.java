package servicio;

import datos.GestorDatos;
import dominio.Cliente;
import dominio.MovimientoInventario;
import dominio.Pago;
import dominio.Producto;
import dominio.Venta;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * F13: une varias cajas sin internet pasando un archivo (USB). Solo agrega lo nuevo, por id.
 * Viajan ventas, movimientos de inventario, clientes y abonos. Importar dos veces no duplica.
 * Regla: todas las cajas parten de la misma copia de seguridad (mismos productos).
 */
public class SyncService {
    public static String exportar() throws Exception {
        Files.createDirectories(Paths.get("sync"));
        String nombre = "sync/sync-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".json";
        GestorDatos g = GestorDatos.getInstancia();
        StringBuilder sb = new StringBuilder("{\"ventas\":[");
        String coma = "";
        for (Venta v : g.getVentas()) {
            sb.append(coma).append("{").append(par("id", v.getId())).append(",").append(par("folio", v.getFolio()))
                    .append(",").append(par("fecha", v.getFecha())).append(",").append(par("vendedor", v.getVendedor()))
                    .append(",").append(par("tipo", v.getTipoPago())).append(",").append(par("cliente", v.getClienteId()))
                    .append(",").append(par("estado", v.getEstado())).append(",").append(par("turno", v.getTurnoId()))
                    .append(",\"recibido\":").append(v.getRecibido()).append(",\"items\":[");
            String c2 = "";
            for (Venta.Item it : v.getItems()) {
                sb.append(c2).append("{").append(par("pid", it.productoId)).append(",").append(par("nombre", it.nombre))
                        .append(",\"cant\":").append(it.cantidad)
                        .append(",\"precio\":").append(it.precioUnit).append(",\"costo\":").append(it.costoUnit).append("}");
                c2 = ",";
            }
            sb.append("]}");
            coma = ",";
        }
        sb.append("],\"movimientos\":[");
        coma = "";
        for (MovimientoInventario m : g.getMovimientos()) {
            sb.append(coma).append("{").append(par("id", m.getId())).append(",").append(par("fecha", m.getFecha()))
                    .append(",").append(par("pid", m.getProductoId())).append(",").append(par("tipo", m.getTipo().name()))
                    .append(",").append(par("motivo", m.getMotivo()))
                    .append(",\"cant\":").append(m.getCantidad()).append(",\"antes\":").append(m.getStockAntes())
                    .append(",\"despues\":").append(m.getStockDespues()).append("}");
            coma = ",";
        }
        sb.append("],\"clientes\":[");
        coma = "";
        for (Cliente c : g.getClientes()) {
            sb.append(coma).append("{").append(par("id", c.getId())).append(",").append(par("nombre", c.getNombre()))
                    .append(",").append(par("telefono", c.getTelefono())).append("}");
            coma = ",";
        }
        sb.append("],\"pagos\":[");
        coma = "";
        for (Pago p : g.getPagos()) {
            sb.append(coma).append("{").append(par("id", p.getId())).append(",").append(par("fecha", p.getFecha()))
                    .append(",").append(par("cliente", p.getClienteId())).append(",").append(par("tipo", p.getTipo().name()))
                    .append(",").append(par("cajero", p.getCajero())).append(",").append(par("turno", p.getTurnoId()))
                    .append(",").append(par("nota", p.getNota())).append(",\"monto\":").append(p.getMonto()).append("}");
            coma = ",";
        }
        sb.append("]}");
        Files.writeString(Paths.get(nombre), sb.toString());
        Bitacora.registrar("Sync exportado: " + nombre);
        return nombre;
    }

    /** Agrega lo nuevo del archivo y devuelve un resumen legible. */
    public static String importar(String archivo) throws Exception {
        String json = Files.readString(Paths.get(archivo));
        if (!json.startsWith("{\"ventas\":[")) throw new IllegalArgumentException("ese archivo no es de otra caja");
        GestorDatos g = GestorDatos.getInstancia();
        int nv = 0, nm = 0;
        synchronized (g) {
            for (String o : objetos(subarreglo(json, "clientes"))) {
                String id = campo(o, "id");
                if (!id.isEmpty() && g.buscarCliente(id) == null) {
                    g.getClientes().add(new Cliente(id, campo(o, "nombre"), campo(o, "telefono")));
                }
            }
            Map<String, Venta> ventas = new HashMap<>();
            for (Venta v : g.getVentas()) ventas.put(v.getId(), v);
            for (String o : objetos(subarreglo(json, "ventas"))) {
                String id = campo(o, "id");
                if (id.isEmpty()) continue;
                boolean cancelada = "CANCELADA".equals(campo(o, "estado"));
                Venta mia = ventas.get(id);
                if (mia != null) {
                    if (cancelada && !mia.isCancelada()) { // se canceló en la otra caja; su stock vuelve con el movimiento
                        sumarDeuda(g, mia, -1);
                        mia.anular("Cancelada en otra caja");
                    }
                    continue;
                }
                Venta v = new Venta(id, campo(o, "fecha"), campo(o, "vendedor"));
                v.setFolio(campo(o, "folio"));
                v.setTipoPago(campo(o, "tipo"));
                v.setClienteId(campo(o, "cliente"));
                v.setTurnoId(campo(o, "turno"));
                v.setRecibido(numd(o, "recibido"));
                for (String it : objetos(subarreglo(o, "items"))) {
                    Producto p = g.buscarProducto(campo(it, "pid"));
                    v.agregarItem(new Venta.Item(campo(it, "pid"), p != null ? p.getNombre() : campo(it, "nombre"),
                            num(it, "cant"), numd(it, "precio"), numd(it, "costo")));
                }
                if (cancelada) v.anular("Cancelada en otra caja");
                else sumarDeuda(g, v, 1);
                g.getVentas().add(v);
                ventas.put(id, v);
                nv++;
            }
            g.getVentas().sort(Comparator.comparing(Venta::getFecha));
            Set<String> idsP = new HashSet<>();
            for (Pago p : g.getPagos()) idsP.add(p.getId());
            for (String o : objetos(subarreglo(json, "pagos"))) {
                if (campo(o, "id").isEmpty() || !idsP.add(campo(o, "id"))) continue;
                Pago p = new Pago(campo(o, "id"), campo(o, "fecha"), campo(o, "cliente"), Pago.Tipo.valueOf(campo(o, "tipo")),
                        numd(o, "monto"), campo(o, "cajero"), campo(o, "turno"), campo(o, "nota"));
                g.getPagos().add(p);
                Cliente c = g.buscarCliente(p.getClienteId());
                if (c != null && p.getTipo() == Pago.Tipo.ABONO) c.setDeuda(c.getDeuda() - p.getMonto());
                if (c != null && p.getTipo() == Pago.Tipo.CARGO) c.setDeuda(c.getDeuda() + p.getMonto());
            }
            Set<String> idsM = new HashSet<>();
            for (MovimientoInventario m : g.getMovimientos()) idsM.add(m.getId());
            for (String o : objetos(subarreglo(json, "movimientos"))) {
                String id = campo(o, "id");
                if (id.isEmpty() || !idsM.add(id)) continue;
                // Aplica la diferencia, no el valor final: así suman las ventas de ambas cajas.
                int delta = num(o, "despues") - num(o, "antes");
                Producto p = g.buscarProducto(campo(o, "pid"));
                int antes = p == null ? 0 : p.getStock();
                int despues = Math.max(0, antes + delta);
                if (p != null) p.setStock(despues);
                g.getMovimientos().add(new MovimientoInventario(id, campo(o, "fecha"), campo(o, "pid"),
                        MovimientoInventario.Tipo.valueOf(campo(o, "tipo")), num(o, "cant"), antes, despues,
                        campo(o, "motivo") + " (otra caja)"));
                nm++;
            }
            g.guardarTodo();
        }
        Bitacora.registrar("Sync importado " + archivo + ": +" + nv + " ventas, +" + nm + " movs");
        Auditoria.registrar("caja", "SYNC", "IMPORTAR", archivo + " +" + nv + "v +" + nm + "m");
        return nv == 0 && nm == 0 ? "No había nada nuevo." : nv + " ventas nuevas y " + nm + " movimientos de inventario.";
    }

    private static void sumarDeuda(GestorDatos g, Venta v, int signo) {
        Cliente c = v.esCredito() ? g.buscarCliente(v.getClienteId()) : null;
        if (c != null) c.setDeuda(c.getDeuda() + signo * v.getTotal());
    }

    private static String par(String clave, String valor) { return "\"" + clave + "\":\"" + e(valor) + "\""; }

    // ---- mini parser JSON (solo este formato; respeta comillas dentro de los textos) ----
    private static List<String> objetos(String arr) {
        List<String> r = new ArrayList<>();
        int d = 0, ini = -1;
        boolean texto = false;
        for (int i = 0; i < arr.length(); i++) {
            char c = arr.charAt(i);
            if (texto) { if (c == '\\') i++; else if (c == '"') texto = false; }
            else if (c == '"') texto = true;
            else if (c == '{') { if (d++ == 0) ini = i; }
            else if (c == '}' && --d == 0) r.add(arr.substring(ini, i + 1));
        }
        return r;
    }

    private static String subarreglo(String o, String clave) {
        int a = o.indexOf("\"" + clave + "\":[");
        if (a < 0) return "";
        a += clave.length() + 4;
        int d = 1;
        boolean texto = false;
        for (int i = a; i < o.length(); i++) {
            char c = o.charAt(i);
            if (texto) { if (c == '\\') i++; else if (c == '"') texto = false; }
            else if (c == '"') texto = true;
            else if (c == '[') d++;
            else if (c == ']' && --d == 0) return o.substring(a, i);
        }
        return "";
    }

    private static String campo(String o, String clave) {
        int a = o.indexOf("\"" + clave + "\":");
        if (a < 0) return "";
        a += clave.length() + 3;
        StringBuilder sb = new StringBuilder();
        if (a < o.length() && o.charAt(a) == '"') {
            for (int i = a + 1; i < o.length() && o.charAt(i) != '"'; i++) {
                if (o.charAt(i) == '\\') i++;
                sb.append(o.charAt(i));
            }
            return sb.toString();
        }
        while (a < o.length() && "-+.0123456789E".indexOf(o.charAt(a)) >= 0) sb.append(o.charAt(a++));
        return sb.toString();
    }

    private static int num(String o, String clave) {
        try { return (int) Double.parseDouble(campo(o, clave)); } catch (Exception e) { return 0; }
    }

    private static double numd(String o, String clave) {
        try { return Double.parseDouble(campo(o, clave)); } catch (Exception e) { return 0; }
    }

    private static String e(String s) {
        return s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "");
    }
}

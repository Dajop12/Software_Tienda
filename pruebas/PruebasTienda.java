import datos.GestorDatos;
import dominio.*;
import java.nio.file.*;
import java.util.List;
import servicio.*;

/**
 * Pruebas de las reglas del negocio, sin librerías. Usan la carpeta actual como tienda,
 * por eso pruebas/probar.sh las corre en una carpeta temporal.
 */
public class PruebasTienda {
    private static int ok, mal;

    private static void es(String que, Object esperado, Object real) {
        boolean igual = esperado instanceof Double a && real instanceof Double b ? Math.abs(a - b) < 0.005 : esperado.equals(real);
        if (igual) ok++; else { mal++; System.out.println("FALLA " + que + ": esperaba " + esperado + " y fue " + real); }
    }

    private static List<Venta.Item> uno(Producto p, int n) { return List.of(new Venta.Item(p.getId(), p.getNombre(), n, p.getPrecio())); }

    public static void main(String[] args) throws Exception {
        if (Files.exists(Paths.get("data"))) throw new IllegalStateException("Ya hay una carpeta data/: corre las pruebas en una carpeta vacía.");
        java.util.Locale.setDefault(java.util.Locale.forLanguageTag("es-CO")); // coma decimal: antes rompía los reportes
        dinero();
        GestorDatos g = GestorDatos.getInstancia();
        Producto leche = g.buscarProducto("P-001");

        // caja + ventas
        g.abrirTurno("admin", 100);
        int antes = leche.getStock();
        var v1 = g.vender("admin", uno(leche, 2), "CONTADO", "", 100);
        es("venta ok", true, v1.ok);
        es("stock baja", antes - 2, leche.getStock());
        es("cambio", 100 - 2 * leche.getPrecio(), v1.venta.getCambio());
        g.vender("admin", uno(leche, 1), "TARJETA", "", 0);
        double deuda = g.buscarCliente("C-002").getDeuda();
        var v3 = g.vender("admin", uno(leche, 1), "CREDITO", "C-002", 0);
        es("fiado suma deuda", deuda + leche.getPrecio(), g.buscarCliente("C-002").getDeuda());
        es("sin cliente no fía", false, g.vender("admin", uno(leche, 1), "CREDITO", "nadie", 0).ok);
        es("no vende de más", false, g.vender("admin", uno(leche, 9999)).ok);
        es("no vende de más en dos renglones", false, g.vender("admin", List.of(uno(leche, leche.getStock()).get(0), uno(leche, 1).get(0))).ok);
        es("abono", true, g.abonarDeuda("C-002", 10, "admin"));
        es("abono excesivo", false, g.abonarDeuda("C-002", 99999, "admin"));
        var r = g.resumenTurno(g.turnoAbierto("admin"));
        es("efectivo esperado", 100 + 2 * leche.getPrecio() + 10, r.esperado());
        es("tarjeta", leche.getPrecio(), r.tarjeta());
        es("fiado", leche.getPrecio(), r.fiado());

        // cierre y reapertura en el mismo minuto: no se cuentan dos veces
        TurnoCaja t = g.cerrarTurno("admin", r.esperado() - 5);
        es("diferencia", -5.0, t.getDiferencia());
        g.abrirTurno("admin", 0);
        es("turno nuevo en cero", 0, g.resumenTurno(g.turnoAbierto("admin")).numVentas());

        // cancelar
        int s = leche.getStock();
        es("cancela", true, g.anularVenta("admin", v1.venta.getId(), "prueba").ok);
        es("vuelve stock", s + 2, leche.getStock());
        es("no cancela dos veces", false, g.anularVenta("admin", v1.venta.getId(), "prueba").ok);
        es("devolución sale de la caja actual", -2 * leche.getPrecio(), g.resumenTurno(g.turnoAbierto("admin")).esperado());
        es("el turno anterior no cambia", r.esperado(), g.resumenTurno(t).esperado());
        g.anularVenta("admin", v3.venta.getId(), "prueba");
        es("cancelar fiado quita deuda", 0.0, g.buscarCliente("C-002").getDeuda());
        es("reporte con coma decimal", true, g.gananciaPorProducto().size() > 1);

        // sincronizar: otra caja recibe todo y repetir no duplica
        g.buscarCliente("C-001").setNombre("Ana \"La Güera\" [1]");
        String copiaBase = BackupService.crearBackup();
        var v4 = g.vender("admin", uno(leche, 3), "CREDITO", "C-001", 0);
        double deudaFinal = g.buscarCliente("C-001").getDeuda();
        int stockFinal = leche.getStock(), ventas = g.getVentas().size();
        String archivo = SyncService.exportar();
        Thread.sleep(1100);
        BackupService.restaurar(copiaBase);
        es("restaurar recarga", ventas - 1, g.getVentas().size());
        SyncService.importar(archivo);
        es("importa la venta", ventas, g.getVentas().size());
        es("importa el stock", stockFinal, g.buscarProducto("P-001").getStock());
        es("importa la deuda", deudaFinal, g.buscarCliente("C-001").getDeuda());
        es("conserva artículos", 3, g.getVentas().stream().filter(x -> x.getId().equals(v4.venta.getId())).findFirst().orElseThrow().getItems().get(0).cantidad);
        SyncService.importar(archivo);
        es("repetir no duplica", ventas, g.getVentas().size());
        es("repetir no mueve stock", stockFinal, g.buscarProducto("P-001").getStock());

        // factura: el cliente queda guardado, y una venta larga ocupa varias hojas
        g.getVentas().get(g.getVentas().size() - 1).setFactura(" Comercial Ñandú ", "900.123-4", "");
        g.guardarTodo();
        g.recargar();
        Venta fv = g.getVentas().stream().filter(x -> x.getFacturaNombre().equals("Comercial Ñandú")).findFirst().orElse(null);
        es("la factura recuerda al cliente", "900.123-4", fv == null ? "no está" : fv.getFacturaDocumento());
        vista.componentes.Tema.aplicar(false);
        Path pdf = Paths.get("factura.pdf");
        es("factura corta, una hoja", 1, new vista.dialogos.Factura(g.getVentas().get(0)).escribirPdf(pdf));
        Venta larga = new Venta("V-L", "2027-01-01 10:00", "admin");
        for (int i = 1; i <= 60; i++) larga.agregarItem(new Venta.Item("P", "Producto de nombre bastante largo para que ocupe dos renglones número " + i, i, 1234.5));
        es("factura larga, varias hojas", true, new vista.dialogos.Factura(larga).escribirPdf(pdf) > 2);
        es("es un PDF", "%PDF", new String(Files.readAllBytes(pdf), 0, 4));

        // lo borrado no reaparece al abrir
        g.getClientes().clear();
        g.guardarTodo();
        g.recargar();
        es("clientes borrados no vuelven", 0, g.getClientes().size());

        // acceso
        es("clave mala", false, AuthService.get().login("admin", "x").ok);
        es("clave de fábrica obliga a cambiar", true, AuthService.get().login("admin", "1234").debeCambiar);

        System.out.println(ok + " bien, " + mal + " mal");
        System.exit(mal == 0 ? 0 : 1);
    }

    private static void dinero() {
        es("fmt", "$1,234.50", Dinero.fmt(1234.5));
        es("fmt negativo", "-$5.00", Dinero.fmt(-5));
        es("leer miles", 1500.0, Dinero.leer("1,500"));
        es("leer completo", 1234.5, Dinero.leer("$1,234.50"));
        es("leer coma", 12.5, Dinero.leer("12,5"));
        es("leer punto", 1.5, Dinero.leer("1.5"));
        boolean fallo = false;
        try { Dinero.leer("abc"); } catch (NumberFormatException e) { fallo = true; }
        es("leer basura", true, fallo);
        ConfigTienda.set("formato", "sin_centavos");
        es("fmt sin centavos", "$12.500", Dinero.fmt(12500));
        es("leer sin centavos", 12500.0, Dinero.leer("12.500"));
        ConfigTienda.set("formato", "con_centavos");
        es("billetes", List.of(140.0, 150.0, 200.0, 500.0, 1000.0), Dinero.sugerencias(133, 5));
    }
}

package datos;

import dominio.*;
import servicio.Auditoria;
import servicio.Bitacora;
import servicio.ConfigTienda;
import servicio.Dinero;
import servicio.PushService;
import java.io.*;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * GestorDatos: singleton que guarda/carga listas en data/*.dat
 * Si no hay archivos, crea datos demo.
 */
public class GestorDatos {
    private static GestorDatos instancia;

    private List<Usuario> usuarios = new ArrayList<>();
    private List<Producto> productos = new ArrayList<>();
    private List<Venta> ventas = new ArrayList<>();
    private List<Proveedor> proveedores = new ArrayList<>();
    private List<MovimientoInventario> movimientos = new ArrayList<>();
    private List<Cliente> clientes = new ArrayList<>();
    private List<TurnoCaja> turnos = new ArrayList<>();
    private List<CompraProveedor> compras = new ArrayList<>();
    private List<Pago> pagos = new ArrayList<>();

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private GestorDatos() {
        new File("data").mkdirs();
        cargarTodo();
    }

    public static synchronized GestorDatos getInstancia() {
        if (instancia == null) instancia = new GestorDatos();
        return instancia;
    }

    // ===== getters (listas vivas, modificar + guardarTodo) =====
    public List<Usuario> getUsuarios() { return usuarios; }
    public List<Producto> getProductos() { return productos; }
    public List<Venta> getVentas() { return ventas; }
    public List<Proveedor> getProveedores() { return proveedores; }
    public List<MovimientoInventario> getMovimientos() { return movimientos; }
    public List<Cliente> getClientes() { return clientes; }
    public List<TurnoCaja> getTurnos() { return turnos; }
    public List<CompraProveedor> getCompras() { return compras; }
    public List<Pago> getPagos() { return pagos; }

    /** Vuelve a leer data/ (tras restaurar una copia). */
    public synchronized void recargar() { cargarTodo(); }

    // ===== persistencia =====
    private <T> List<T> leer(String ruta, Class<T> tipo) {
        Path archivo = Paths.get(ruta);
        if (!Files.exists(archivo)) return null;
        try (ObjectInputStream ois = new ObjectInputStream(Files.newInputStream(archivo))) {
            Object o = ois.readObject();
            if (!(o instanceof List<?> elementos)) {
                throw new IOException("el contenido no es una lista");
            }
            List<T> resultado = new ArrayList<>(elementos.size());
            for (Object elemento : elementos) {
                if (!tipo.isInstance(elemento)) {
                    throw new IOException("contiene un registro incompatible");
                }
                resultado.add(tipo.cast(elemento));
            }
            return resultado;
        } catch (IOException | ClassNotFoundException e) {
            throw new IllegalStateException("No se pudo leer " + ruta + ": " + e.getMessage()
                    + ". Los datos no se reemplazaron; restaura un backup antes de continuar.", e);
        }
    }

    private void escribir(String ruta, List<?> lista) {
        Path destino = Paths.get(ruta);
        Path temporal = null;
        try {
            Files.createDirectories(destino.getParent());
            temporal = Files.createTempFile(destino.getParent(), destino.getFileName().toString(), ".tmp");
            try (ObjectOutputStream oos = new ObjectOutputStream(Files.newOutputStream(temporal))) {
                oos.writeObject(lista);
                oos.flush();
            }
            try {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporal, destino, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudieron guardar los datos en " + ruta
                    + ": " + e.getMessage(), e);
        } finally {
            if (temporal != null) {
                try {
                    Files.deleteIfExists(temporal);
                } catch (IOException e) {
                    System.err.println("No se pudo limpiar el temporal " + temporal + ": " + e.getMessage());
                }
            }
        }
    }

    private void cargarTodo() {
        String[] archivos = {"usuarios.dat", "productos.dat", "ventas.dat", "proveedores.dat",
                "movimientos.dat", "clientes.dat", "turnos.dat", "compras.dat", "pagos.dat"};
        boolean instalacionNueva = true;
        for (String archivo : archivos) {
            if (Files.exists(Paths.get("data", archivo))) {
                instalacionNueva = false;
                break;
            }
        }
        if (instalacionNueva) {
            usuarios = new ArrayList<>();
            usuarios.add(new Usuario("U-001", "Administrador", "admin", "1234", "ADMIN", true));
            crearDemo();
            guardarTodo();
            ConfigTienda.set("bienvenida", "pendiente"); // muestra el asistente de primer uso
            ConfigTienda.guardar();
        } else {
            usuarios = leerRequerido("data/usuarios.dat", Usuario.class);
            productos = leerRequerido("data/productos.dat", Producto.class);
            ventas = leerRequerido("data/ventas.dat", Venta.class);
            proveedores = leerOpcional("data/proveedores.dat", Proveedor.class);
            movimientos = leerOpcional("data/movimientos.dat", MovimientoInventario.class);
            clientes = leerOpcional("data/clientes.dat", Cliente.class);
            turnos = leerOpcional("data/turnos.dat", TurnoCaja.class);
            compras = leerOpcional("data/compras.dat", CompraProveedor.class);
            pagos = leerOpcional("data/pagos.dat", Pago.class);
            migrarProductos(); // compatibilidad .dat viejos (F1)
        }
        Bitacora.registrar("Datos cargados: " + usuarios.size() + " usuarios, "
                + productos.size() + " productos, " + ventas.size() + " ventas.");
    }

    private <T> List<T> leerRequerido(String ruta, Class<T> tipo) {
        List<T> lista = leer(ruta, tipo);
        if (lista == null) {
            throw new IllegalStateException("Falta el archivo requerido " + ruta
                    + ". No se crearon datos demo para proteger la información existente; "
                    + "restaura un backup antes de iniciar.");
        }
        return lista;
    }

    private <T> List<T> leerOpcional(String ruta, Class<T> tipo) {
        List<T> lista = leer(ruta, tipo);
        return lista == null ? new ArrayList<>() : lista;
    }

    /** Migra datos viejos: defaults de producto + tablas de referencia + barras. */
    private void migrarProductos() {
        boolean cambio = false;
        java.util.Set<String> barras = new java.util.HashSet<>();
        for (Producto p : productos) {
            if (p.getCodigoBarras() != null && !p.getCodigoBarras().isBlank()) {
                barras.add(p.getCodigoBarras().trim());
            }
        }
        for (Producto p : productos) {
            int antes = p.getStockMin();
            p.migrarSiFalta();
            if (p.getStockMin() != antes) cambio = true;
            // Repara códigos autogenerados por migración previa (patrón 75017526994x)
            String demo = codigoDemo(p.getId());
            if (demo != null && !demo.equals(p.getCodigoBarras())
                    && p.getCodigoBarras() != null && p.getCodigoBarras().startsWith("75017526994")) {
                barras.remove(p.getCodigoBarras());
                if (barras.add(demo)) {
                    p.setCodigoBarras(demo);
                    cambio = true;
                    continue;
                }
            }
            // Los demo antiguos recuperan su código documentado; a los demás no se les inventa uno.
            if (p.getCodigoBarras().isBlank()) {
                String cod = codigoDemo(p.getId());
                if (cod == null || !barras.add(cod)) continue;
                p.setCodigoBarras(cod);
                cambio = true;
            }
        }
        // Solo si falta el archivo: lo que el jefe borró no debe reaparecer al abrir.
        if (!Files.exists(Paths.get("data/proveedores.dat"))) {
            agregarProveedoresBase();
            cambio = true;
        }
        if (cambio) guardarTodo();
    }

    private Proveedor buscarProveedor(String id) {
        for (Proveedor pr : proveedores) if (pr.getId().equals(id)) return pr;
        return null;
    }

    /** Códigos documentados de los productos demo (coinciden con README/etiquetas). */
    private static String codigoDemo(String id) {
        return switch (id) {
            case "P-001" -> "750100001001";
            case "P-002" -> "750100002002";
            case "P-003" -> "750100003003";
            case "P-004" -> "750100004004";
            case "P-005" -> "750100005005";
            case "P-006" -> "750100006006";
            case "P-007" -> "750100007007";
            case "P-008" -> "750100008008";
            default -> null;
        };
    }

    public synchronized void guardarTodo() {
        escribir("data/usuarios.dat", usuarios);
        escribir("data/productos.dat", productos);
        escribir("data/ventas.dat", ventas);
        escribir("data/proveedores.dat", proveedores);
        escribir("data/movimientos.dat", movimientos);
        escribir("data/clientes.dat", clientes);
        escribir("data/turnos.dat", turnos);
        escribir("data/compras.dat", compras);
        escribir("data/pagos.dat", pagos);
    }

    /** Carga los datos de ejemplo. Conserva usuarios y contraseñas. */
    public synchronized void restaurarDemo() {
        crearDemo();
        guardarTodo();
        Bitacora.registrar("Datos de ejemplo cargados.");
    }

    /** Deja la tienda en blanco para empezar de verdad. Conserva usuarios y contraseñas. */
    public synchronized void vaciar() {
        productos = new ArrayList<>();
        ventas = new ArrayList<>();
        proveedores = new ArrayList<>();
        movimientos = new ArrayList<>();
        clientes = new ArrayList<>();
        turnos = new ArrayList<>();
        compras = new ArrayList<>();
        pagos = new ArrayList<>();
        guardarTodo();
        Bitacora.registrar("Tienda vaciada.");
    }

    private void agregarProveedoresBase() {
        proveedores.add(new Proveedor("PR-001", "Distribuidora La Central", "555-0101"));
        proveedores.add(new Proveedor("PR-002", "Lácteos del Valle", "555-0102"));
        proveedores.add(new Proveedor("PR-003", "Abarrotes El Centro", "555-0103"));
    }

    private void demo(String nombre, String categoria, double costo, double precio, int stock, int min, int venceEnDias) {
        int n = productos.size() + 1;
        productos.add(new Producto(String.format("P-%03d", n), nombre, categoria, costo, precio, stock, min,
                String.format("7501000%05d", n * 1001), "PR-003",
                venceEnDias == 0 ? "" : java.time.LocalDate.now().plusDays(venceEnDias).toString()));
    }

    // ===== datos de ejemplo (minimarket) =====
    private void crearDemo() {
        productos = new ArrayList<>();
        demo("Leche entera 1 L", "Lácteos", 19, 26, 24, 8, 9);
        demo("Yogur de fresa", "Lácteos", 9, 14, 18, 6, 5);
        demo("Queso fresco 400 g", "Lácteos", 42, 62, 7, 4, 12);
        demo("Huevos (docena)", "Lácteos", 32, 44, 15, 6, 18);
        demo("Pan de caja", "Panadería", 31, 45, 9, 5, 4);
        demo("Croissant", "Panadería", 8, 15, 3, 6, 2);
        demo("Manzana roja (kg)", "Frutas y verduras", 28, 42, 20, 6, 0);
        demo("Zanahoria (kg)", "Frutas y verduras", 11, 18, 14, 5, 0);
        demo("Refresco cola 600 ml", "Bebidas", 12, 19, 48, 12, 160);
        demo("Agua natural 1 L", "Bebidas", 7, 13, 60, 12, 300);
        demo("Jugo de naranja 1 L", "Bebidas", 20, 31, 11, 6, 40);
        demo("Cerveza clara 355 ml", "Bebidas", 15, 23, 36, 12, 200);
        demo("Papas fritas", "Botanas y dulces", 11, 18, 26, 10, 75);
        demo("Galletas de chocolate", "Botanas y dulces", 13, 21, 19, 8, 120);
        demo("Paleta de caramelo", "Botanas y dulces", 2, 5, 80, 20, 300);
        demo("Arroz 1 kg", "Despensa", 21, 32, 22, 8, 0);
        demo("Frijol negro 1 kg", "Despensa", 29, 43, 0, 6, 0);
        demo("Café molido 250 g", "Despensa", 48, 72, 8, 4, 240);
        demo("Atún en lata", "Despensa", 14, 22, 31, 10, 500);
        demo("Jabón de baño", "Limpieza", 10, 17, 25, 8, 0);
        demo("Detergente 1 kg", "Limpieza", 33, 49, 12, 5, 0);
        demo("Papel higiénico x4", "Limpieza", 27, 39, 4, 6, 0);

        proveedores = new ArrayList<>();
        agregarProveedoresBase();
        movimientos = new ArrayList<>();
        clientes = new ArrayList<>();
        clientes.add(new Cliente("C-001", "Doña Marta", "555-0201"));
        clientes.add(new Cliente("C-002", "Don Luis", "555-0202"));
        turnos = new ArrayList<>();
        compras = new ArrayList<>();
        pagos = new ArrayList<>();
        ventas = new ArrayList<>();
        String cajero = usuarios.isEmpty() ? "admin" : usuarios.get(0).getUsername();
        // Ventas de los 6 días anteriores para que la gráfica tenga forma
        String[][] cestas = {
            {"P-001:2", "P-005:1", "P-009:3"}, {"P-013:4", "P-009:4"}, {"P-016:2", "P-018:1", "P-020:2"},
            {"P-012:6", "P-013:2"}, {"P-004:2", "P-001:3", "P-007:1"}, {"P-021:1", "P-010:4", "P-015:10"}
        };
        for (int i = 0; i < cestas.length; i++) {
            Venta v = new Venta("V-10" + i, LocalDateTime.now().minusDays(6 - i).format(FMT), cajero);
            for (String linea : cestas[i]) {
                String[] x = linea.split(":");
                Producto pr = buscarProducto(x[0]);
                v.agregarItem(new Venta.Item(pr.getId(), pr.getNombre(), Integer.parseInt(x[1]), pr.getPrecioVenta(), pr.getCostoProveedor()));
            }
            if (i == 4) { // una venta fiada, para que se vea cómo funciona
                v.setTipoPago("CREDITO");
                v.setClienteId("C-001");
                clientes.get(0).setDeuda(v.getTotal());
            }
            ventas.add(v);
        }
    }

    public Producto buscarProducto(String id) {
        for (Producto p : productos) if (p.getId().equals(id)) return p;
        return null;
    }

    /** Búsqueda por código de barras (lector pistola / APK). */
    public Producto buscarPorCodigo(String codigo) {
        if (codigo == null || codigo.isBlank()) return null;
        String c = codigo.trim();
        for (Producto p : productos) {
            if (c.equalsIgnoreCase(p.getCodigoBarras()) || c.equalsIgnoreCase(p.getId())) return p;
        }
        return null;
    }

    /** Productos en alerta (para push al jefe + badge en PC). */
    public List<Producto> productosStockBajo() {
        List<Producto> r = new ArrayList<>();
        for (Producto p : productos) if (p.stockBajo()) r.add(p);
        return r;
    }

    /** F11: kardex de un producto (más reciente primero). */
    public List<MovimientoInventario> movimientosDe(String productoId) {
        List<MovimientoInventario> r = new ArrayList<>();
        for (int i = movimientos.size() - 1; i >= 0; i--) {
            if (movimientos.get(i).getProductoId().equals(productoId)) r.add(movimientos.get(i));
        }
        return r;
    }

    /** F11: productos que vencen en <= dias (solo con stock). Fecha yyyy-MM-dd. */
    public List<Producto> proximosAVencer(int dias) {
        List<Producto> r = new ArrayList<>();
        java.time.LocalDate hoy = java.time.LocalDate.now();
        for (Producto p : productos) {
            String f = p.getFechaVence();
            if (f == null || f.isBlank() || p.getStock() <= 0) continue;
            try {
                long d = java.time.temporal.ChronoUnit.DAYS.between(hoy, java.time.LocalDate.parse(f.trim()));
                if (d <= dias) r.add(p);
            } catch (Exception ignored) {}
        }
        r.sort((a, b) -> a.getFechaVence().compareTo(b.getFechaVence()));
        return r;
    }

    /** Kardex: registra movimiento y persiste (llamar dentro de la venta). */
    public void registrarMovimiento(String productoId, MovimientoInventario.Tipo tipo,
                                    int cantidad, int antes, int despues, String motivo) {
        movimientos.add(new MovimientoInventario(nuevoId("M"), ahora(), productoId,
                tipo, cantidad, antes, despues, motivo));
    }

    /** Resultado de venta atómica F2. */
    public static class ResultadoVenta {
        public final boolean ok;
        public final String mensaje;
        public final Venta venta;
        public final List<Producto> alertas;
        public ResultadoVenta(boolean ok, String mensaje, Venta v, List<Producto> alertas) {
            this.ok = ok; this.mensaje = mensaje; this.venta = v; this.alertas = alertas;
        }
    }

    /**
     * F2: venta atómica y sincronizada (2 cajas no descuadran).
     * Relee precio/costo de Producto (no confía en el cliente) y registra kardex.
     */
    public ResultadoVenta vender(String vendedor, List<Venta.Item> solicitud) {
        return vender(vendedor, solicitud, "CONTADO", "", 0);
    }

    public ResultadoVenta vender(String vendedor, List<Venta.Item> solicitud, String tipoPago, String clienteId) {
        return vender(vendedor, solicitud, tipoPago, clienteId, 0);
    }

    /** recibido: efectivo que entregó el cliente (0 si no aplica). */
    public synchronized ResultadoVenta vender(String vendedor, List<Venta.Item> solicitud, String tipoPago,
                                              String clienteId, double recibido) {
        Cliente fiado = "CREDITO".equals(tipoPago) ? buscarCliente(clienteId) : null;
        if ("CREDITO".equals(tipoPago) && fiado == null)
            return new ResultadoVenta(false, "Elige un cliente para fiado.", null, productosStockBajo());
        if (solicitud == null || solicitud.isEmpty())
            return new ResultadoVenta(false, "Carrito vacío.", null, productosStockBajo());
        // 1) validar todo antes de tocar stock
        for (Venta.Item s : solicitud) {
            Producto p = buscarProducto(s.productoId);
            if (p == null) return new ResultadoVenta(false, "Un producto del carrito ya no existe.", null, productosStockBajo());
            if (s.cantidad <= 0) return new ResultadoVenta(false, "Cantidad inválida en " + p.getNombre(), null, productosStockBajo());
            int pedido = solicitud.stream().filter(x -> x.productoId.equals(s.productoId)).mapToInt(x -> x.cantidad).sum();
            if (pedido > p.getStock())
                return new ResultadoVenta(false, "Solo quedan " + p.getStock() + " de " + p.getNombre() + ".", null, productosStockBajo());
        }
        // 2) aplicar
        Venta v = new Venta(nuevoId("V"), ahora(), vendedor);
        v.setFolio(siguienteFolio());
        v.setTipoPago(tipoPago);
        v.setRecibido(v.esEfectivo() ? recibido : 0);
        TurnoCaja turno = turnoAbierto(vendedor);
        if (turno != null) v.setTurnoId(turno.getId());
        List<Producto> alertas = new ArrayList<>(); // solo lo que esta venta dejó bajo
        for (Venta.Item s : solicitud) {
            Producto p = buscarProducto(s.productoId);
            int antes = p.getStock();
            p.setStock(antes - s.cantidad);
            v.agregarItem(new Venta.Item(p.getId(), p.getNombre(), s.cantidad, p.getPrecioVenta(), p.getCostoProveedor()));
            if (p.stockBajo() && !alertas.contains(p)) alertas.add(p);
            registrarMovimiento(p.getId(), MovimientoInventario.Tipo.VENTA, s.cantidad, antes, p.getStock(), "Venta " + v.getId());
        }
        if (fiado != null) {
            v.setClienteId(fiado.getId());
            fiado.setDeuda(fiado.getDeuda() + v.getTotal());
        }
        ventas.add(v);
        guardarTodo();
        if (fiado != null) Bitacora.registrar("Fiado " + v.getFolio() + " a " + fiado.getNombre() + " " + Dinero.fmt(v.getTotal()));
        Bitacora.registrar("Venta " + v.getId() + " por " + vendedor + " total $" + String.format("%.2f", v.getTotal())
                + " ganancia $" + String.format("%.2f", v.getGanancia()));
        Auditoria.registrar(vendedor, "VENTAS", "VENDER", v.getFolio() + " total $" + String.format("%.2f", v.getTotal()));
        for (Producto p : alertas) PushService.encolarAlertaStock(p.getNombre(), p.getStock(), p.getStockMin());
        return new ResultadoVenta(true, "Venta " + v.getId() + " cobrada.", v, alertas);
    }

    /**
     * F9: anula venta: restaura stock + kardex ENTRADA + revierte fiado. No borra (auditable).
     */
    public synchronized ResultadoVenta anularVenta(String vendedor, String folioOId, String motivo) {
        Venta v = null;
        for (Venta x : ventas) {
            if (x.getFolio().equalsIgnoreCase(folioOId) || x.getId().equalsIgnoreCase(folioOId)) { v = x; break; }
        }
        if (v == null) return new ResultadoVenta(false, "Folio no existe.", null, productosStockBajo());
        if (v.isCancelada()) return new ResultadoVenta(false, "Ya estaba cancelada.", v, productosStockBajo());
        if (motivo == null || motivo.trim().length() < 3)
            return new ResultadoVenta(false, "Escribe el motivo (al menos 3 letras).", null, productosStockBajo());
        for (Venta.Item it : v.getItems()) {
            Producto p = buscarProducto(it.productoId);
            if (p == null) continue;
            int antes = p.getStock();
            p.setStock(antes + it.cantidad);
            registrarMovimiento(p.getId(), MovimientoInventario.Tipo.ENTRADA, it.cantidad, antes, p.getStock(),
                    "Anulación " + v.getFolio());
        }
        if (v.esCredito() && !v.getClienteId().isEmpty()) {
            Cliente c = buscarCliente(v.getClienteId());
            if (c != null) {
                // Revierte hasta lo adeudado; si ya abonó de más, el excedente queda en caja
                double revierte = Math.min(v.getTotal(), c.getDeuda());
                c.setDeuda(c.getDeuda() - revierte);
                double sobrante = v.getTotal() - revierte;
                if (sobrante > 0.005) {
                    Bitacora.registrar("Anulación " + v.getFolio() + ": abono previo $"
                            + String.format("%.2f", sobrante) + " queda en caja");
                }
            }
        }
        // Si el efectivo se cobró en otro turno, el dinero sale de la caja de quien cancela.
        TurnoCaja turno = turnoAbierto(vendedor);
        if (v.esEfectivo() && turno != null && !perteneceA(v, turno)) {
            pagos.add(new Pago(nuevoId("PG"), ahora(), "", Pago.Tipo.DEVOLUCION, v.getTotal(), vendedor,
                    turno.getId(), "Devolución " + v.getFolio()));
        }
        v.anular(motivo.trim());
        guardarTodo();
        Bitacora.registrar("Anulada " + v.getFolio() + " por " + vendedor + " (" + motivo.trim() + ")");
        Auditoria.registrar(vendedor, "VENTAS", "ANULAR", v.getFolio() + " (" + motivo.trim() + ")");
        return new ResultadoVenta(true, "Venta cancelada. Los productos volvieron al inventario.", v, productosStockBajo());
    }

    /** F8: folio consecutivo por día T-YYYYMMDD-#### (SAT-friendly). */
    public synchronized String siguienteFolio() {
        try {
            String hoy = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
            java.nio.file.Path p = java.nio.file.Paths.get("data/folio-dia.txt");
            int seq = 1;
            if (java.nio.file.Files.exists(p)) {
                String[] v = String.join("", java.nio.file.Files.readAllLines(p)).split(";");
                if (v.length == 2 && v[0].equals(hoy)) seq = Integer.parseInt(v[1]) + 1;
            }
            java.nio.file.Files.createDirectories(p.getParent());
            java.nio.file.Files.writeString(p, hoy + ";" + seq);
            return "T-" + hoy + "-" + String.format("%04d", seq);
        } catch (Exception e) {
            return nuevoId("T");
        }
    }

    /** F2: entrada de proveedor (sube stock + kardex). */
    public synchronized boolean registrarEntrada(String productoId, int cantidad, String motivo) {
        Producto p = buscarProducto(productoId);
        if (p == null || cantidad <= 0) return false;
        int antes = p.getStock();
        p.setStock(antes + cantidad);
        registrarMovimiento(productoId, MovimientoInventario.Tipo.ENTRADA, cantidad, antes, p.getStock(),
                motivo == null ? "Entrada proveedor" : motivo);
        guardarTodo();
        Bitacora.registrar("Entrada " + cantidad + " x " + p.getNombre() + " (" + motivo + ")");
        Auditoria.registrar("caja", "INVENTARIO", "ENTRADA", cantidad + " x " + p.getNombre());
        return true;
    }

    // ===== F3: fiado + turnos + compras =====
    public Cliente buscarCliente(String id) {
        for (Cliente c : clientes) if (c.getId().equals(id)) return c;
        return null;
    }

    public boolean abonarDeuda(String clienteId, double monto) {
        dominio.Usuario u = servicio.Sesion.getActual();
        return abonarDeuda(clienteId, monto, u == null ? "caja" : u.getUsername());
    }

    /** El cliente paga parte o todo lo que debe; el efectivo entra al turno abierto del cajero. */
    public synchronized boolean abonarDeuda(String clienteId, double monto, String cajero) {
        Cliente c = buscarCliente(clienteId);
        if (c == null || !(monto > 0) || monto > c.getDeuda() + 0.005) return false;
        c.setDeuda(c.getDeuda() - monto);
        anotarPago(c, Pago.Tipo.ABONO, monto, cajero, "Abono");
        return true;
    }

    /** Anota una deuda que no viene de una venta (por ejemplo, del cuaderno viejo). */
    public synchronized boolean cargarDeuda(String clienteId, double monto, String cajero, String nota) {
        Cliente c = buscarCliente(clienteId);
        if (c == null || !(monto > 0)) return false;
        c.setDeuda(c.getDeuda() + monto);
        anotarPago(c, Pago.Tipo.CARGO, monto, cajero, nota == null || nota.isBlank() ? "Deuda anotada" : nota.trim());
        return true;
    }

    private void anotarPago(Cliente c, Pago.Tipo tipo, double monto, String cajero, String nota) {
        TurnoCaja t = turnoAbierto(cajero);
        pagos.add(new Pago(nuevoId("PG"), ahora(), c.getId(), tipo, monto, cajero, t == null ? "" : t.getId(), nota));
        guardarTodo();
        String verbo = tipo == Pago.Tipo.ABONO ? "Abono" : "Deuda anotada";
        Bitacora.registrar(verbo + " de " + c.getNombre() + ": " + Dinero.fmt(monto));
        Auditoria.registrar(cajero, "FIADO", tipo.name(), c.getNombre() + " " + Dinero.fmt(monto));
    }

    public double deudasTotales() {
        double s = 0;
        for (Cliente c : clientes) s += c.getDeuda();
        return s;
    }

    public TurnoCaja abrirTurno(String vendedor) { return abrirTurno(vendedor, 0); }

    public synchronized TurnoCaja abrirTurno(String vendedor, double fondoInicial) {
        TurnoCaja abierto = turnoAbierto(vendedor);
        if (abierto != null) return abierto;
        TurnoCaja t = new TurnoCaja(nuevoId("T"), vendedor, ahora());
        t.setFondoInicial(Math.max(0, fondoInicial));
        turnos.add(t);
        guardarTodo();
        Bitacora.registrar("Turno abierto " + t.getId() + " por " + vendedor);
        Auditoria.registrar(vendedor, "CAJA", "ABRIR_TURNO", t.getId());
        return t;
    }

    public TurnoCaja turnoAbierto(String vendedor) {
        for (int i = turnos.size() - 1; i >= 0; i--) {
            TurnoCaja t = turnos.get(i);
            if (t.getVendedor().equals(vendedor) && t.abierto()) return t;
        }
        return null;
    }

    /** Las ventas anteriores a la versión con turnos ligados se reconocen por fecha. */
    private boolean perteneceA(Venta v, TurnoCaja t) {
        if (!v.getTurnoId().isEmpty()) return v.getTurnoId().equals(t.getId());
        return v.getVendedor().equals(t.getVendedor()) && v.getFecha().compareTo(t.getApertura()) >= 0
                && (t.abierto() || v.getFecha().compareTo(t.getCierre()) <= 0);
    }

    /** Arqueo de un turno: qué se vendió, cómo se pagó y cuánto efectivo debería haber. */
    public record ResumenTurno(int numVentas, double ventas, double ganancia, double efectivo, double tarjeta,
                               double fiado, double abonos, double devoluciones, double esperado) {}

    public synchronized ResumenTurno resumenTurno(TurnoCaja t) {
        int n = 0;
        double total = 0, ganancia = 0, efectivo = 0, tarjeta = 0, fiado = 0, abonos = 0, devoluciones = 0;
        for (Venta v : ventas) {
            if (!perteneceA(v, t)) continue;
            if (v.isCancelada()) {
                // Se cobró aquí y se devolvió en otro turno: ese efectivo sí entró a esta caja.
                boolean devueltaDespues = v.esEfectivo() && pagos.stream().anyMatch(p -> p.getTipo() == Pago.Tipo.DEVOLUCION
                        && p.getNota().endsWith(v.getFolio()) && !p.getTurnoId().equals(t.getId()));
                if (devueltaDespues) efectivo += v.getTotal();
                continue;
            }
            n++;
            total += v.getTotal();
            ganancia += v.getGanancia();
            if (v.esCredito()) fiado += v.getTotal();
            else if (v.esEfectivo()) efectivo += v.getTotal();
            else tarjeta += v.getTotal();
        }
        for (Pago p : pagos) {
            if (!p.getTurnoId().equals(t.getId())) continue;
            if (p.getTipo() == Pago.Tipo.ABONO) abonos += p.getMonto();
            if (p.getTipo() == Pago.Tipo.DEVOLUCION) devoluciones += p.getMonto();
        }
        return new ResumenTurno(n, total, ganancia, efectivo, tarjeta, fiado, abonos, devoluciones,
                t.getFondoInicial() + efectivo + abonos - devoluciones);
    }

    public TurnoCaja cerrarTurno(String vendedor) {
        TurnoCaja t = turnoAbierto(vendedor);
        return t == null ? null : cerrarTurno(vendedor, resumenTurno(t).esperado());
    }

    public synchronized TurnoCaja cerrarTurno(String vendedor, double efectivoContado) {
        TurnoCaja t = turnoAbierto(vendedor);
        if (t == null) return null;
        ResumenTurno r = resumenTurno(t);
        t.setTotalVentas(r.ventas());
        t.setTotalGanancia(r.ganancia());
        t.setEfectivoEsperado(r.esperado());
        t.setEfectivoContado(efectivoContado);
        t.setCierre(ahora());
        guardarTodo();
        Bitacora.registrar("Turno cerrado " + t.getId() + " ventas " + Dinero.fmt(r.ventas()));
        Auditoria.registrar(vendedor, "CAJA", "CERRAR_TURNO", t.getId() + " ventas " + Dinero.fmt(r.ventas())
                + " diferencia " + Dinero.fmt(t.getDiferencia()));
        return t;
    }

    /** Cambia el stock a mano (conteo físico) y lo deja en el historial del producto. */
    public synchronized void ajustarStock(Producto p, int nuevo, String motivo) {
        int antes = p.getStock();
        if (antes == nuevo) return;
        p.setStock(nuevo);
        registrarMovimiento(p.getId(), MovimientoInventario.Tipo.AJUSTE, Math.abs(nuevo - antes), antes, nuevo, motivo);
    }

    /** F3: factura proveedor con vencimiento; al recibir sube stock + kardex. */
    public synchronized CompraProveedor registrarCompra(String proveedorId, List<CompraProveedor.ItemC> items, String vencimiento) {
        CompraProveedor c = new CompraProveedor(nuevoId("C"), proveedorId, ahora(), vencimiento);
        for (CompraProveedor.ItemC it : items) {
            Producto p = buscarProducto(it.productoId);
            if (p == null || it.cantidad <= 0) continue;
            int antes = p.getStock();
            p.setStock(antes + it.cantidad);
            if (it.costoUnit > 0) p.setCostoProveedor(it.costoUnit); // actualiza costo real
            c.agregar(new CompraProveedor.ItemC(it.productoId, it.cantidad, it.costoUnit));
            registrarMovimiento(p.getId(), MovimientoInventario.Tipo.ENTRADA, it.cantidad, antes, p.getStock(), "Compra " + c.getId());
        }
        compras.add(c);
        guardarTodo();
        Bitacora.registrar("Compra " + c.getId() + " a " + proveedorId + " $" + String.format("%.2f", c.getTotal()) + " vence " + vencimiento);
        Auditoria.registrar("caja", "COMPRAS", "FACTURA", c.getId() + " $" + String.format("%.2f", c.getTotal()));
        return c;
    }

    // ===== consultas para dashboard (F9 excluye CANCELADA) =====
    public double ventasHoy() {
        String hoy = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        double s = 0;
        for (Venta v : ventas) if (!v.isCancelada() && v.getFecha().startsWith(hoy)) s += v.getTotal();
        return s;
    }

    public double[] ventasUltimos7Dias() {
        double[] arr = new double[7];
        for (int i = 0; i < 7; i++) {
            LocalDateTime d = LocalDateTime.now().minusDays(6 - i);
            String dia = d.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            double s = 0;
            for (Venta v : ventas) if (!v.isCancelada() && v.getFecha().startsWith(dia)) s += v.getTotal();
            arr[i] = s;
        }
        return arr;
    }

    public String[] etiquetasUltimos7Dias() {
        String[] e = new String[7];
        for (int i = 0; i < 7; i++) {
            e[i] = LocalDateTime.now().minusDays(6 - i).format(DateTimeFormatter.ofPattern("dd/MM"));
        }
        return e;
    }

    public long stockBajoCount() {
        return productos.stream().filter(Producto::stockBajo).count();
    }

    public double valorInventario() {
        double s = 0;
        for (Producto p : productos) s += p.getValorTotal();
        return s;
    }

    /** Valor a costo (lo invertido) vs a venta (lo potencial). */
    public double valorInventarioCosto() {
        double s = 0;
        for (Producto p : productos) s += p.getValorCosto();
        return s;
    }

    /** Ganancia real del día (venta - costo, sin canceladas). */
    public double gananciaHoy() {
        String hoy = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        double g = 0;
        for (Venta v : ventas) if (!v.isCancelada() && v.getFecha().startsWith(hoy)) g += v.getGanancia();
        return g;
    }

    /** F6: reporte ganancia por producto (unidades, venta, ganancia). Ordenado por ganancia. */
    public List<String[]> gananciaPorProducto() {
        Map<String, double[]> m = new LinkedHashMap<>(); // id -> [uds, venta, ganancia]
        Map<String, String> nombres = new LinkedHashMap<>();
        for (Venta v : ventas) {
            if (v.isCancelada()) continue;
            for (Venta.Item it : v.getItems()) {
                double[] a = m.computeIfAbsent(it.productoId, k -> new double[3]);
                a[0] += it.cantidad; a[1] += it.subtotal(); a[2] += it.ganancia();
                nombres.putIfAbsent(it.productoId, it.nombre);
            }
        }
        List<String[]> r = new ArrayList<>();
        for (Map.Entry<String, double[]> e : m.entrySet()) {
            double[] a = e.getValue();
            r.add(new String[]{e.getKey(), nombres.get(e.getKey()),
                    String.valueOf((int) a[0]), Dinero.plano(a[1]), Dinero.plano(a[2])});
        }
        r.sort((x, y) -> Double.compare(Double.parseDouble(y[4]), Double.parseDouble(x[4])));
        return r;
    }

    /** F14: reporte del día consolidado (multi-caja tras sync). */
    public String reporteDiaTicket() {
        String hoy = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        double tv = 0, tg = 0;
        int n = 0, anul = 0;
        Map<String, double[]> porCaja = new LinkedHashMap<>(); // vendedor -> [ventas, ganancia, n]
        Map<String, int[]> top = new LinkedHashMap<>(); // producto -> [uds]
        Map<String, String> nombres = new LinkedHashMap<>();
        for (Venta v : ventas) {
            if (!v.getFecha().startsWith(hoy)) continue;
            if (v.isCancelada()) { anul++; continue; }
            n++; tv += v.getTotal(); tg += v.getGanancia();
            double[] a = porCaja.computeIfAbsent(v.getVendedor(), k -> new double[3]);
            a[0] += v.getTotal(); a[1] += v.getGanancia(); a[2]++;
            for (Venta.Item it : v.getItems()) {
                int[] u = top.computeIfAbsent(it.productoId, k -> new int[1]);
                u[0] += it.cantidad;
                nombres.putIfAbsent(it.productoId, it.nombre);
            }
        }
        StringBuilder sb = new StringBuilder("REPORTE DEL DÍA " + hoy + "\n--------------------------------\n");
        sb.append("Ventas: ").append(n).append("   Canceladas: ").append(anul).append("\n");
        sb.append("TOTAL: ").append(Dinero.fmt(tv)).append("\n");
        sb.append("GANANCIA: ").append(Dinero.fmt(tg)).append("\n");
        sb.append("--------------------------------\nPOR CAJERO\n");
        if (porCaja.isEmpty()) sb.append("(sin ventas)\n");
        for (Map.Entry<String, double[]> e : porCaja.entrySet()) {
            sb.append(e.getKey()).append(": ").append((int) e.getValue()[2]).append(" ventas, ")
                    .append(Dinero.fmt(e.getValue()[0])).append("\n");
        }
        sb.append("--------------------------------\nLO MÁS VENDIDO\n");
        top.entrySet().stream().sorted((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0])).limit(5)
                .forEach(e -> sb.append(e.getValue()[0]).append(" x ").append(nombres.get(e.getKey())).append("\n"));
        sb.append("--------------------------------\nTe deben en total: ").append(Dinero.fmt(deudasTotales()));
        return sb.toString();
    }

    /** F15: mismo reporte en JSON para la APK (deudas solo si jefe). */
    public String reporteDiaJSON(boolean jefe) {
        String hoy = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        double tv = 0, tg = 0;
        int n = 0, anul = 0;
        Map<String, double[]> porCaja = new LinkedHashMap<>();
        Map<String, int[]> top = new LinkedHashMap<>();
        Map<String, String> nombres = new LinkedHashMap<>();
        for (Venta v : ventas) {
            if (!v.getFecha().startsWith(hoy)) continue;
            if (v.isCancelada()) { anul++; continue; }
            n++; tv += v.getTotal(); tg += v.getGanancia();
            double[] a = porCaja.computeIfAbsent(v.getVendedor(), k -> new double[3]);
            a[0] += v.getTotal(); a[1] += v.getGanancia(); a[2]++;
            for (Venta.Item it : v.getItems()) {
                int[] u = top.computeIfAbsent(it.productoId, k -> new int[1]);
                u[0] += it.cantidad;
                nombres.putIfAbsent(it.productoId, it.nombre);
            }
        }
        StringBuilder sb = new StringBuilder("{\"fecha\":\"" + hoy + "\",\"ventas\":" + n
                + ",\"anuladas\":" + anul + ",\"total\":" + String.format(Locale.ROOT, "%.2f", tv)
                + ",\"ganancia\":" + String.format(Locale.ROOT, "%.2f", jefe ? tg : 0)
                + ",\"deudas\":" + String.format(Locale.ROOT, "%.2f", jefe ? deudasTotales() : 0)
                + ",\"porCaja\":[");
        boolean p = true;
        for (Map.Entry<String, double[]> e : porCaja.entrySet()) {
            if (!p) sb.append(",");
            p = false;
            sb.append("{\"vendedor\":\"").append(e.getKey()).append("\",\"n\":").append((int) e.getValue()[2])
                    .append(",\"total\":").append(String.format(Locale.ROOT, "%.2f", e.getValue()[0]))
                    .append(",\"ganancia\":").append(String.format(Locale.ROOT, "%.2f", jefe ? e.getValue()[1] : 0)).append("}");
        }
        sb.append("],\"top\":[");
        boolean q = true;
        List<Map.Entry<String, int[]>> tops = new ArrayList<>(top.entrySet());
        tops.sort((a, b) -> Integer.compare(b.getValue()[0], a.getValue()[0]));
        for (int i = 0; i < Math.min(5, tops.size()); i++) {
            if (!q) sb.append(",");
            q = false;
            sb.append("{\"id\":\"").append(tops.get(i).getKey()).append("\",\"nombre\":\"")
                    .append(nombres.get(tops.get(i).getKey()).replace("\"", "'"))
                    .append("\",\"uds\":").append(tops.get(i).getValue()[0]).append("}");
        }
        return sb.append("]}").toString();
    }

    public static String nuevoId(String prefijo) {
        return prefijo + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }

    public static String ahora() {
        return LocalDateTime.now().format(FMT);
    }
}

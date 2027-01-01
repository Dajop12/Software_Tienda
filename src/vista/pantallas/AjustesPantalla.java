package vista.pantallas;

import datos.GestorDatos;
import dominio.Producto;
import dominio.Venta;
import infraestructura.MiniApiServer;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.io.File;
import java.io.PrintWriter;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.List;
import javax.swing.*;
import servicio.*;
import vista.MainFrame;
import vista.componentes.*;

/** Ajustes de la tienda, en bloques con una frase que explica cada uno. Solo el jefe. */
public class AjustesPantalla extends Pantalla {
    private final Ui.Columna cuerpo = new Ui.Columna();

    public AjustesPantalla(MainFrame app) {
        super(app, "Ajustes", "Tu tienda, tus copias de seguridad y tu celular");
        add(Ui.scroll(Dialogo.ajustado(cuerpo)), BorderLayout.CENTER);
    }

    @Override public void refrescar() {
        cuerpo.vaciar();
        cuerpo.mas(tienda(), 0);
        cuerpo.mas(dos(apariencia(), copias()), 14);
        cuerpo.mas(dos(celular(), excel()), 14);
        cuerpo.mas(dos(otrasCajas(), cuidado()), 14);
        cuerpo.revalidate();
        cuerpo.repaint();
    }

    private static JPanel dos(JComponent a, JComponent b) {
        JPanel p = Ui.limpio(new GridLayout(1, 2, 14, 0));
        p.add(a);
        p.add(b);
        return p;
    }

    private static JPanel bloque(String titulo, String ayuda, JComponent... partes) {
        Ui.Columna c = new Ui.Columna();
        c.mas(Ui.fuerte(titulo, 18), 0).mas(Ui.parrafo(ayuda, 360), 4);
        int i = 0;
        for (JComponent p : partes) c.mas(p, i++ == 0 ? 16 : 8);
        Ui.Tarjeta t = new Ui.Tarjeta(new BorderLayout(), 22);
        t.add(c, BorderLayout.NORTH);
        return t;
    }

    private JPanel tienda() {
        JTextField nombre = Ui.campo(ConfigTienda.get("nombre", ""), "Ej. Abarrotes Lupita"), dir = Ui.campo(ConfigTienda.direccion(), "Opcional"),
                tel = Ui.campo(ConfigTienda.telefono(), "Opcional"), doc = Ui.campo(ConfigTienda.documento(), "Opcional"), msg = Ui.campo(ConfigTienda.mensajeTicket(), "Opcional"),
                iva = Ui.campo(Dinero.campo(ConfigTienda.iva()), "0"), sim = Ui.campo(ConfigTienda.simbolo(), "$");
        JComboBox<String> formato = Ui.lista(List.of("Con centavos: 1,500.00", "Sin centavos: 1.500"));
        formato.setSelectedIndex(ConfigTienda.sinCentavos() ? 1 : 0);
        JPanel g = Ui.limpio(new GridLayout(0, 2, 16, 14));
        g.add(Dialogo.campoCon("Nombre de la tienda", nombre, null));
        g.add(Dialogo.campoCon("Dirección", dir, null));
        JPanel ident = Ui.limpio(new GridLayout(1, 2, 12, 0));
        ident.add(Dialogo.campoCon("Teléfono", tel, null));
        ident.add(Dialogo.campoCon("NIT", doc, null));
        g.add(ident);
        g.add(Dialogo.campoCon("Mensaje al final del ticket y la factura", msg, null));
        JPanel din = Ui.limpio(new GridLayout(1, 2, 12, 0));
        din.add(Dialogo.campoCon("Símbolo de moneda", sim, null));
        din.add(Dialogo.campoCon("IVA %", iva, "0 para no mostrarlo"));
        g.add(din);
        g.add(Dialogo.campoCon("Cómo se escribe el dinero", formato, null));
        JPanel pie = Ui.fila(0);
        pie.add(Ui.al(Ui.primario("Guardar", "check"), () -> {
            double i;
            try { i = iva.getText().isBlank() ? 0 : Double.parseDouble(iva.getText().trim().replace(',', '.')); } catch (NumberFormatException e) { i = -1; }
            if (!(i >= 0 && i < 100)) { Toast.error(this, "El IVA debe ser un número entre 0 y 99."); iva.requestFocusInWindow(); return; }
            ConfigTienda.set("nombre", nombre.getText().trim());
            ConfigTienda.set("direccion", dir.getText().trim());
            ConfigTienda.set("telefono", tel.getText().trim());
            ConfigTienda.set("documento", doc.getText().trim());
            ConfigTienda.set("mensaje", msg.getText().trim());
            ConfigTienda.set("iva", Dinero.campo(i));
            ConfigTienda.set("simbolo", sim.getText().isBlank() ? "$" : sim.getText().trim());
            ConfigTienda.set("formato", formato.getSelectedIndex() == 1 ? "sin_centavos" : "con_centavos");
            ConfigTienda.guardar();
            app.reconstruir("AJUSTES", "Cambios guardados.");
        }));
        return bloque("Mi tienda", "Estos datos salen en tus tickets y facturas.", g, pie);
    }

    private JPanel apariencia() {
        return bloque("Apariencia", "El modo oscuro cansa menos la vista de noche.",
                Ui.opciones(List.of("Claro", "Oscuro"), Tema.esOscuro() ? 1 : 0, i -> app.cambiarTema(i == 1)));
    }

    private JPanel copias() {
        List<String> l = BackupService.listar();
        String ultima = l.stream().map(x -> x.replaceAll(".*-(\\d{8})-(\\d{4}).*", "$1$2")).max(String::compareTo)
                .filter(x -> x.matches("\\d{12}"))
                .map(x -> "Última copia: " + x.substring(6, 8) + "/" + x.substring(4, 6) + "/" + x.substring(0, 4) + " a las " + x.substring(8, 10) + ":" + x.substring(10))
                .orElse("Todavía no hay copias");
        return bloque("Copias de seguridad", "Se hace una sola cada día. Si algo sale mal, puedes volver atrás.", Ui.fuerte(ultima, 15),
                Ui.al(Ui.primario("Hacer una copia ahora", "shield-check"), () -> intentar(() -> {
                    BackupService.crearBackup();
                    refrescar();
                    Toast.exito(this, "Copia guardada.");
                })),
                Ui.al(Ui.secundario("Recuperar una copia", "rotate-ccw"), this::recuperar));
    }

    private void recuperar() {
        List<String> l = BackupService.listar();
        if (l.isEmpty()) { Toast.info(this, "Todavía no hay copias."); return; }
        l.sort((a, b) -> b.replaceAll("\\D", "").compareTo(a.replaceAll("\\D", "")));
        JComboBox<String> cual = Ui.lista(l);
        cual.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> j, Object v, int i, boolean s, boolean f) {
                String t = String.valueOf(v).replaceAll(".*/(auto|backup)-(\\d{4})(\\d\\d)(\\d\\d)-(\\d\\d)(\\d\\d).*", "$4/$3/$2 a las $5:$6");
                return super.getListCellRendererComponent(j, t + (String.valueOf(v).contains("auto-") ? "  (automática)" : ""), i, s, f);
            }
        });
        Dialogo d = new Dialogo(this, "Recuperar una copia", "La tienda volverá a como estaba en esa fecha. Antes guardaremos una copia de cómo está ahora.", 460);
        d.campo("¿Cuál quieres recuperar?", cual, null);
        d.confirmarCon(Ui.peligroFuerte("Recuperar", "rotate-ccw"), () -> {
            try {
                BackupService.crearBackup();
                BackupService.restaurar((String) cual.getSelectedItem());
                d.dispose();
                app.cerrarSesion("Copia recuperada. Entra de nuevo.");
            } catch (Exception e) { d.error("No se pudo recuperar esa copia. " + e.getMessage(), null); }
        });
        d.abrir();
    }

    private JPanel celular() {
        boolean on = MiniApiServer.corriendo();
        JButton b = Ui.al(on ? Ui.secundario("Apagar conexión", "ban") : Ui.primario("Encender conexión", "smartphone"), () -> intentar(() -> {
            if (MiniApiServer.corriendo()) MiniApiServer.detener();
            else MiniApiServer.iniciar(8080);
            refrescar();
            Toast.exito(this, MiniApiServer.corriendo() ? "Conexión encendida." : "Conexión apagada.");
        }));
        Ui.Columna info = new Ui.Columna();
        if (on) {
            info.mas(Ui.dato("Dirección para la app", "http://" + miIp() + ":" + MiniApiServer.getPuerto()), 0);
            info.mas(Ui.nota("Escríbela en la app del celular. Los dos en el mismo wifi."), 4);
            info.mas(Ui.al(Ui.secundario("Copiar clave de acceso", "copy"), () -> {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(MiniApiServer.apiKey()), null);
                Toast.info(this, "Clave copiada. Da acceso total: no la compartas.");
            }), 10);
        } else info.mas(Ui.fuerte("Apagada", 15), 0);
        return bloque("Ver la tienda desde el celular", "Consulta ventas, faltantes y fiado desde la app del jefe.", info, b,
                Ui.al(Ui.secundario("Avisos enviados", "info"), () -> texto("Avisos enviados al celular", PushService.pendientes(50))));
    }

    private static String miIp() {
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback() || n.isVirtual()) continue;
                for (var a : Collections.list(n.getInetAddresses())) if (a instanceof Inet4Address && a.isSiteLocalAddress()) return a.getHostAddress();
            }
        } catch (Exception ignored) {}
        return "localhost";
    }

    private JPanel excel() {
        return bloque("Llevar a Excel", "Guarda una lista que puedes abrir en Excel.",
                Ui.al(Ui.secundario("Productos", "file-spreadsheet"), () -> exportar("productos", pw -> {
                    pw.println("id,nombre,categoria,codigo,costo,precio,quedan,vence");
                    for (Producto p : GestorDatos.getInstancia().getProductos()) pw.println(String.join(",", p.getId(), csv(p.getNombre()), csv(p.getCategoria()), csv(p.getCodigoBarras()),
                            Dinero.plano(p.getCostoProveedor()), Dinero.plano(p.getPrecio()), String.valueOf(p.getStock()), p.getFechaVence()));
                })),
                Ui.al(Ui.secundario("Ventas", "file-spreadsheet"), () -> exportar("ventas", pw -> {
                    pw.println("folio,fecha,vendedor,pago,cliente,estado,total,ganancia,productos");
                    for (Venta v : GestorDatos.getInstancia().getVentas()) {
                        var c = GestorDatos.getInstancia().buscarCliente(v.getClienteId());
                        StringBuilder it = new StringBuilder();
                        for (Venta.Item i : v.getItems()) it.append(it.isEmpty() ? "" : "; ").append(i.cantidad).append(" x ").append(i.nombre);
                        pw.println(String.join(",", v.getFolio(), v.getFecha(), csv(v.getVendedor()), v.getTipoPago(), csv(c == null ? "" : c.getNombre()), v.getEstado(),
                                Dinero.plano(v.getTotal()), Dinero.plano(v.getGanancia()), csv(it.toString())));
                    }
                })),
                Ui.al(Ui.secundario("Ganancia por producto", "trending-up"), () -> exportar("ganancias", pw -> {
                    pw.println("id,nombre,unidades,venta,ganancia");
                    for (String[] r : GestorDatos.getInstancia().gananciaPorProducto()) pw.println(String.join(",", r[0], csv(r[1]), r[2], r[3], r[4]));
                })));
    }

    private static String csv(String s) { return "\"" + (s == null ? "" : s.replace("\"", "\"\"")) + "\""; }

    private interface Escritor { void escribir(PrintWriter pw); }

    private void exportar(String nombre, Escritor e) {
        JFileChooser fc = new JFileChooser();
        fc.setSelectedFile(new File(nombre + "-" + java.time.LocalDate.now() + ".csv"));
        if (fc.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File f = fc.getSelectedFile().getName().contains(".") ? fc.getSelectedFile() : new File(fc.getSelectedFile().getPath() + ".csv");
        if (f.exists() && !Dialogo.confirmar(this, "¿Reemplazar el archivo?", "Ya existe " + f.getName() + " en esa carpeta.", "Reemplazar")) return;
        try (PrintWriter pw = new PrintWriter(f, StandardCharsets.UTF_8)) {
            pw.print('\uFEFF'); // para que Excel lea bien los acentos
            e.escribir(pw);
            Bitacora.registrar("Exportó " + nombre);
            Toast.exito(this, "Guardado: " + f.getName());
        } catch (Exception ex) { Toast.error(this, "No se pudo guardar. ¿Está abierto en Excel?"); }
    }

    private JPanel otrasCajas() {
        return bloque("Más de una caja", "Junta las ventas de dos computadoras con una memoria USB. Las dos deben empezar de la misma copia de seguridad.",
                Ui.al(Ui.secundario("Guardar archivo para la otra caja", "upload"), () -> intentar(() -> Toast.exito(this, "Listo. Copia a la USB el archivo " + SyncService.exportar()))),
                Ui.al(Ui.secundario("Abrir archivo de la otra caja", "download"), () -> {
                    JFileChooser fc = new JFileChooser("sync");
                    if (fc.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
                    intentar(() -> Toast.exito(this, SyncService.importar(fc.getSelectedFile().getPath())));
                    app.actualizarAvisos();
                }),
                Ui.al(Ui.secundario("Ver actividad", "history"), () -> texto("Actividad", Bitacora.historial(300))),
                Ui.al(Ui.secundario("Guardar registro de auditoría", "file-spreadsheet"), () -> exportar("auditoria", pw -> {
                    pw.println("fecha,usuario,modulo,accion,detalle");
                    Path p = Paths.get("data/auditoria.log");
                    try { if (Files.exists(p)) for (String l : Files.readAllLines(p)) pw.println(l); } catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
                })));
    }

    private void texto(String titulo, List<String> lineas) {
        Dialogo d = new Dialogo(this, titulo, null, 600);
        if (lineas.isEmpty()) d.campoLibre(Ui.vacio("info", "Nada por aquí", "Cuando haya algo, lo verás en esta lista.", null));
        else {
            Collections.reverse(lineas);
            JTextArea a = new JTextArea(String.join("\n", lineas));
            a.setEditable(false);
            a.setLineWrap(true);
            a.setWrapStyleWord(true);
            a.setFont(Tema.fuente(14));
            a.setBackground(Tema.HUNDIDO);
            a.setBorder(Ui.margen(12));
            a.setCaretPosition(0);
            JScrollPane s = Ui.scroll(a);
            s.setPreferredSize(new Dimension(600, 360));
            d.campoLibre(s);
        }
        d.botones(Ui.al(Ui.primario("Cerrar", null), d::dispose));
        d.abrir();
    }

    private JPanel cuidado() {
        return bloque("Empezar de nuevo", "Antes de borrar se guarda una copia, por si te arrepientes. Las personas del equipo no se borran.",
                Ui.al(Ui.peligro("Dejar la tienda vacía", "trash-2"), () -> borrar("Dejar la tienda vacía",
                        "Se borrarán productos, ventas, clientes y cierres.", () -> GestorDatos.getInstancia().vaciar())),
                Ui.al(Ui.peligro("Cargar datos de ejemplo", "rotate-ccw"), () -> borrar("Cargar datos de ejemplo",
                        "Tus productos, ventas y clientes se cambiarán por unos de ejemplo.", () -> GestorDatos.getInstancia().restaurarDemo())));
    }

    private void borrar(String titulo, String que, Runnable accion) {
        Dialogo d = new Dialogo(this, titulo, que, 440);
        JTextField f = Ui.campo("", "BORRAR");
        d.campo("Para confirmar, escribe BORRAR", f, null);
        d.confirmarCon(Ui.peligroFuerte(titulo, null), () -> {
            if (!f.getText().trim().equalsIgnoreCase("BORRAR")) { d.error("Escribe la palabra BORRAR para continuar.", f); return; }
            try { BackupService.crearBackup(); } catch (Exception e) { d.error("No se borró nada: no se pudo hacer la copia. " + e.getMessage(), null); return; }
            accion.run();
            d.dispose();
            app.reconstruir("INICIO", "Listo. Guardamos una copia de lo anterior.");
        });
        d.abrir();
    }

    private interface Tarea { void hacer() throws Exception; }
    private void intentar(Tarea t) {
        try { t.hacer(); } catch (java.net.BindException e) { Toast.error(this, "El puerto 8080 está ocupado por otro programa."); }
        catch (Exception e) { Toast.error(this, "No se pudo: " + e.getMessage()); }
    }
}

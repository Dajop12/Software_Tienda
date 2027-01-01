import datos.GestorDatos;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import servicio.ConfigTienda;
import vista.BienvenidaFrame;
import vista.LoginFrame;
import vista.componentes.Tema;

/**
 * Punto de entrada.
 *  dominio/         entidades (Producto, Venta, Cliente, Pago, TurnoCaja...)
 *  datos/           GestorDatos: reglas del negocio y archivos data/*.dat
 *  servicio/        ajustes, dinero, acceso, copias, sincronización
 *  infraestructura/ API local para la app del jefe
 *  vista/           ventanas; componentes/ (piezas), pantallas/ (secciones), dialogos/
 */
public class App {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Tema.aplicar(ConfigTienda.oscuro());
            try {
                GestorDatos.getInstancia();
            } catch (IllegalStateException e) {
                System.err.println("No se pudo iniciar: " + e.getMessage());
                JOptionPane.showMessageDialog(null, e.getMessage(), "No se pudieron cargar los datos", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
            Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
                e.printStackTrace();
                servicio.Bitacora.registrar("Error inesperado: " + e);
                SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                        "Algo salió mal: " + e.getMessage() + "\nRevisa si se guardó lo último que hiciste.", "Error", JOptionPane.ERROR_MESSAGE));
            });
            (ConfigTienda.bienvenidaPendiente() ? new BienvenidaFrame() : new LoginFrame()).setVisible(true);
        });
    }
}

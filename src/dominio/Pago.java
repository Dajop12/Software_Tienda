package dominio;

import java.io.Serializable;

/**
 * Movimiento de dinero que no es una venta: abonos y cargos de fiado, y devoluciones
 * de efectivo por ventas canceladas. Permite el estado de cuenta y el arqueo de caja.
 */
public class Pago implements Serializable {
    private static final long serialVersionUID = 1L;

    public enum Tipo { ABONO, CARGO, DEVOLUCION }

    private final String id;
    private final String fecha; // yyyy-MM-dd HH:mm
    private final String clienteId;
    private final Tipo tipo;
    private final double monto;
    private final String cajero;
    private final String turnoId;
    private final String nota;

    public Pago(String id, String fecha, String clienteId, Tipo tipo, double monto,
                String cajero, String turnoId, String nota) {
        this.id = id;
        this.fecha = fecha;
        this.clienteId = clienteId == null ? "" : clienteId;
        this.tipo = tipo;
        this.monto = monto;
        this.cajero = cajero == null ? "" : cajero;
        this.turnoId = turnoId == null ? "" : turnoId;
        this.nota = nota == null ? "" : nota;
    }

    public String getId() { return id; }
    public String getFecha() { return fecha; }
    public String getClienteId() { return clienteId; }
    public Tipo getTipo() { return tipo; }
    public double getMonto() { return monto; }
    public String getCajero() { return cajero; }
    public String getTurnoId() { return turnoId; }
    public String getNota() { return nota; }
}

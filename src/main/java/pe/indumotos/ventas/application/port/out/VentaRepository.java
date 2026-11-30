package pe.indumotos.ventas.application.port.out;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import pe.indumotos.ventas.domain.MotoEnTienda;
import pe.indumotos.ventas.domain.TiendaResumen;
import pe.indumotos.ventas.domain.VentaRegistrada;

/** Puerto de salida: persistencia de ventas, stock por tienda y tienda asignada a cada cuenta. */
public interface VentaRepository {
    /** Rol de la cuenta activa y la tienda asignada (null si no tiene). */
    record CuentaTienda(String rol, Long tiendaAsignada) {}

    List<TiendaResumen> compania();
    Optional<CuentaTienda> cuentaTienda(String usuario);
    boolean tieneSede(String usuario, long tiendaId);
    boolean tiendaActiva(long tiendaId);
    /** Rol de la cuenta activa, bloqueándola para el cambio (null si no está activa). */
    String rolBloqueado(long usuarioId);
    /** Asigna la tienda de venta y la deja como su única sede. Falso si el actor no está activo. */
    boolean asignarTienda(long usuarioId, long tiendaId, String actor);

    long contarStock(long tiendaId);
    List<MotoEnTienda> stock(long tiendaId, int limite, long desde);
    long contarVentas(long tiendaId);
    List<VentaRegistrada> ventas(long tiendaId, int limite, long desde);

    boolean bloquearMoto(long motoId);
    boolean diferenciaPendiente(long motoId);
    /** La moto está en la tienda y puede venderse: no vendida, no en tránsito, no bloqueada ni en revisión. */
    boolean disponibleEn(long motoId, long tiendaId);
    /** Registra la venta; lanza conflicto si la moto o el comprobante ya están registrados. */
    void insertarVenta(long motoId, long tiendaId, String referenciaPago, String referencia, BigDecimal importe, String usuario);
    /** Cierra las solicitudes activas de la moto: VENDIDA la que originó la venta, RECHAZADA las demás. */
    void cerrarSolicitudes(long motoId, Long solicitudVendida, String usuario);
}

package pe.indumotos.ventas.application.port.in;

import java.math.BigDecimal;
import java.util.List;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.SolicitudVenta;

/**
 * Puerto de entrada: lo que se puede hacer en Ventas → Buscar motos y Solicitudes de venta.
 * {@code actor} es el usuario de la sesión; el caso de uso aplica sus permisos y su alcance por sede.
 */
public interface SolicitudesVentaUseCase {
    List<OpcionMoto> opciones();
    Pagina<MotoVenta> buscar(String marca, String modelo, String color, String chasis, int pagina, String actor);
    MotoVenta moto(long id, String actor);
    SolicitudVenta crear(long motoId, boolean requiereArmado, String observacion, String actor);
    /** {@code vista}: "mis" (las propias) o "equipo" (la bandeja de quien atiende o prepara). */
    Pagina<SolicitudVenta> listar(String vista, String estado, int pagina, String actor);
    SolicitudVenta detalle(long id, String actor);
    List<EventoSolicitud> historial(long id, String actor);
    SolicitudVenta cancelar(long id, String motivo, String actor);
    SolicitudVenta atender(long id, String accion, String motivo, String actor);
    SolicitudVenta preparar(long id, String etapa, String motivo, String actor);
    SolicitudVenta vender(long id, Long tiendaId, String referenciaPago, String comprobante, BigDecimal importe, String actor);
}

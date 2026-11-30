package pe.indumotos.ventas.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.FotoMoto;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.SedeBusqueda;
import pe.indumotos.ventas.domain.SolicitudVenta;

/**
 * Puerto de entrada: Ventas → Buscar motos y Solicitudes de venta.
 * El vendedor pide una unidad concreta; Facturación la abre, la atiende o la rechaza. La venta se registra en
 * {@link RegistroVentasUseCase} y el armado con {@link EnsamblajeUseCase}.
 * {@code actor} es el usuario de la sesión; el caso de uso aplica sus permisos y su alcance por sede.
 */
public interface SolicitudesVentaUseCase {
    List<OpcionMoto> opciones();

    List<SedeBusqueda> ubicaciones();

    /** Foto de referencia del modelo y color; null si no hay. */
    FotoMoto foto(long motoId);

    Pagina<MotoVenta> buscar(String marca, String modelo, String color, String chasis, Long ubicacionId, int pagina,
        String actor);

    MotoVenta moto(long id, String actor);

    SolicitudVenta crear(long motoId, boolean requiereArmado, String observacion, String actor);

    /** {@code vista}: "mis" (las propias) o "equipo" (la bandeja de Facturación). */
    Pagina<SolicitudVenta> listar(String vista, String estado, int pagina, String actor);

    SolicitudVenta detalle(long id, String actor);

    /** Facturación abre la solicitud: la primera lectura la pasa a EN_ATENCION (no confirma venta ni armado). */
    SolicitudVenta marcarVista(long id, String actor);

    List<EventoSolicitud> historial(long id, String actor);

    /** El vendedor corrige su solicitud pendiente; {@code version} evita pisar un cambio ajeno. */
    SolicitudVenta editar(long id, boolean requiereArmado, String observacion, String motivo, OffsetDateTime version,
        String actor);

    SolicitudVenta cancelar(long id, String motivo, String actor);

    SolicitudVenta atender(long id, String accion, String motivo, String actor);
}

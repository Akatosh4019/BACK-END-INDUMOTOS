package pe.indumotos.ventas.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import pe.indumotos.ventas.domain.Alcance;
import pe.indumotos.ventas.domain.CabeceraSolicitud;
import pe.indumotos.ventas.domain.CuentaVentas;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.FiltroMotos;
import pe.indumotos.ventas.domain.FotoMoto;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.SedeBusqueda;

/** Puerto de salida: persistencia de las solicitudes de venta y datos de Ventas de cada moto. */
public interface SolicitudVentaRepository {
    /** Datos de la solicitud sin la moto (se completa aparte con su disponibilidad). */
    record Fila(long id, long motoId, String solicitante, String responsable, String tienda, String estado,
        boolean requiereArmado, String observacion, OffsetDateTime creadaEn, OffsetDateTime actualizadaEn,
        String vistaPor, OffsetDateTime vistaEn) {}

    /**
     * Datos de Ventas de una moto: ficha (motor, DUA, ítem), preparación, solicitudes abiertas, si el actor ya la
     * pidió y si tiene un pedido de ensamblaje sin terminar.
     */
    record ExtraMoto(String numeroMotor, String dua, String itemDua, String preparacion, int activas, boolean propia,
        boolean armadoPendiente) {}

    Optional<CuentaVentas> cuenta(String usuario);

    List<OpcionMoto> opciones();

    List<SedeBusqueda> ubicaciones();

    /** Foto del catálogo del modelo y color; vacío si no hay. Vacío también si la moto no existe. */
    Optional<FotoMoto> foto(long motoId);

    long contarMotos(FiltroMotos filtro);

    List<Long> buscarMotos(FiltroMotos filtro, int limite, long desde);

    /** Una sola consulta para todas las motos pedidas. */
    Map<Long, ExtraMoto> extras(List<Long> motoIds, long cuentaId);

    /** Bloquea la moto (FOR UPDATE). Falso si no existe. */
    boolean bloquearMoto(long motoId);

    /** Bloquea la moto y luego la solicitud. Vacío si la solicitud no existe. */
    Optional<CabeceraSolicitud> bloquear(long id);

    Optional<Long> solicitante(long id);

    Long tiendaDe(long usuarioId);

    long crear(long motoId, long solicitanteId, Long tiendaId, boolean requiereArmado, String observacion);

    void editar(long id, boolean requiereArmado, String observacion);

    void cambiarEstado(long id, String estado);

    void asignarResponsable(long id, long responsableId);

    /** Asigna responsable solo si aún no tiene. */
    void asignarResponsableSiFalta(long id, long responsableId);

    /** Registra la primera lectura de Facturación. Falso si ya estaba leída. */
    boolean marcarVista(long id, long lectorId);

    void registrarEvento(long id, String estado, String motivo, long actorId);

    long contar(Alcance alcance, String estado);

    List<Long> listar(Alcance alcance, String estado, int limite, long desde);

    boolean enAlcance(long id, Alcance alcance);

    /** Una sola consulta para todas las solicitudes pedidas. */
    Map<Long, Fila> filas(List<Long> ids);

    List<EventoSolicitud> historial(long id);
}

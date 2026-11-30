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
import pe.indumotos.ventas.domain.OpcionMoto;

/** Puerto de salida: persistencia de las solicitudes de venta. Lo implementa un adaptador (JDBC). */
public interface SolicitudVentaRepository {
    /** Datos de la solicitud sin la moto (se completa aparte con su disponibilidad). */
    record Fila(long id, long motoId, String solicitante, String responsable, String tienda, String estado,
        boolean requiereArmado, String observacion, java.time.OffsetDateTime creadaEn, java.time.OffsetDateTime actualizadaEn) {}
    /** Datos de Ventas de una moto: su preparación, sus pedidos abiertos y si el actor ya la pidió. */
    record ExtraMoto(String preparacion, int activas, boolean propia) {}

    Optional<CuentaVentas> cuenta(String usuario);
    List<OpcionMoto> opciones();
    long contarMotos(FiltroMotos filtro);
    List<Long> buscarMotos(FiltroMotos filtro, int limite, long desde);
    Map<Long, ExtraMoto> extras(List<Long> motoIds, long cuentaId);

    /** Bloquea la moto (FOR UPDATE). Falso si no existe. */
    boolean bloquearMoto(long motoId);
    /** Bloquea la moto y luego la solicitud. Vacío si la solicitud no existe. */
    Optional<CabeceraSolicitud> bloquear(long id);
    Optional<Long> solicitante(long id);
    Long tiendaDe(long usuarioId);

    long crear(long motoId, long solicitanteId, Long tiendaId, boolean requiereArmado, String observacion);
    void cambiarEstado(long id, String estado);
    void asignarResponsable(long id, long responsableId);
    void marcarActualizada(long id);
    void registrarEvento(long id, String estado, String motivo, long actorId);

    long contar(Alcance alcance, String estado);
    List<Long> listar(Alcance alcance, String estado, int limite, long desde);
    boolean enAlcance(long id, Alcance alcance);
    Map<Long, Fila> filas(List<Long> ids);
    List<EventoSolicitud> historial(long id);
}

package pe.indumotos.seguridad.application.port.out;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import pe.indumotos.seguridad.application.port.in.RecuperacionAccesoUseCase.Pendiente;

/** Puerto de salida: solicitudes de recuperación de acceso y cambio de la contraseña de la cuenta. */
public interface RecuperacionAccesoRepository {
    record CuentaActiva(long id, String documento) {}
    record SolicitudBloqueada(long idUsuario, OffsetDateTime solicitadaEn) {}

    Optional<CuentaActiva> cuentaActiva(String nombreUsuario);

    /** Quita las solicitudes pendientes anteriores a {@code limite} (vencidas). */
    void descartarVencidas(long idUsuario, Instant limite);

    void crearSolicitud(long idUsuario);

    List<Pendiente> pendientes(Instant desde);

    Optional<SolicitudBloqueada> bloquearPendiente(long idSolicitud);

    String rolDe(long idUsuario);

    /** Guarda la clave nueva y cierra las sesiones abiertas de la cuenta. */
    void cambiarClave(long idUsuario, String claveHash, boolean debeCambiar, OffsetDateTime vence);

    void registrarCambioDeClave(long idUsuario, String actor);

    void aprobar(long idSolicitud, Long idActor);

    void rechazar(long idSolicitud, String motivo, Long idActor);

    Long idUsuario(String nombreUsuario);
}

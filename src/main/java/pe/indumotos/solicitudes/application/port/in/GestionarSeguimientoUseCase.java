package pe.indumotos.solicitudes.application.port.in;

import java.time.OffsetDateTime;

import java.util.List;

/** Puerto de entrada: casos de uso que ofrece GestionarSeguimiento. */
public interface GestionarSeguimientoUseCase {
    record Evento(long id, String estado, String registrador, OffsetDateTime fecha, String motivo) {}

    List<GestionarSeguimientoUseCase.Evento> historial(long id);

    GestionarSeguimientoUseCase.Evento avanzar(long id, String estado, String motivo, String usuario);
}

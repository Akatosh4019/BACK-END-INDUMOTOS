package pe.indumotos.solicitudes.application.port.in;

/** Puerto de entrada: casos de uso que ofrece AnularSolicitud. */
public interface AnularSolicitudUseCase {
    GestionarSeguimientoUseCase.Evento anular(long id,String motivo,String usuario);
}

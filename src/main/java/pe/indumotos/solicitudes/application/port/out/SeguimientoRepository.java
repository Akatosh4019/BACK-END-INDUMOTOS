package pe.indumotos.solicitudes.application.port.out;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase.Evento;

import java.util.List;

public interface SeguimientoRepository {
    boolean bloquearSolicitud(long id);
    boolean existeSolicitud(long id);
    Evento estado(long id);
    boolean unidadesCompletas(long id);
    Evento agregar(long id, String nuevoEstado, String motivo, String usuario);
    void liberarUnidades(long id, String motivo, String usuario);
    /** Motos asignadas (no retiradas) a la solicitud. */
    List<Long> unidadesAsignadas(long id);
    List<Evento> historial(long id);
}

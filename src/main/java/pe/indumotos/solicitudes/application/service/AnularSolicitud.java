package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase;
import pe.indumotos.solicitudes.application.port.in.AnularSolicitudUseCase;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class AnularSolicitud implements AnularSolicitudUseCase {
    private final SeguimientoRepository repository;
    public AnularSolicitud(SeguimientoRepository repository) { this.repository=repository; }

    @Transactional
    @Override
    public GestionarSeguimientoUseCase.Evento anular(long id,String motivo,String usuario) {
        if (id < 1 || !repository.bloquearSolicitud(id))
            throw ReglaNegocioException.noEncontrado("Solicitud no encontrada");
        var estado=repository.estado(id);
        // Criterio conservador hasta que Product Owner confirme el punto de corte.
        if (estado == null || !"PENDIENTE".equals(estado.estado()))
            throw ReglaNegocioException.conflicto("Solo se pueden anular solicitudes pendientes");
        if (motivo == null || motivo.isBlank() || motivo.length() > 1000)
            throw ReglaNegocioException.invalido("Indique un motivo de hasta 1000 caracteres");
        return repository.agregar(id,"ANULADA",motivo.trim(),usuario);
    }
}

package pe.indumotos.solicitudes.application.service;

import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.inventario.application.service.PreparacionMotos;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;

@Service
public class GestionarSeguimiento {
    private final SeguimientoRepository repository;
    private final PreparacionMotos preparacion;

    public GestionarSeguimiento(SeguimientoRepository repository, PreparacionMotos preparacion) {
        this.repository = repository;
        this.preparacion = preparacion;
    }

    public List<SeguimientoRepository.Evento> historial(long id) {
        if (id < 1 || !repository.existeSolicitud(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada");
        return repository.historial(id);
    }

    @Transactional
    public SeguimientoRepository.Evento avanzar(long id, String estado, String motivo, String usuario) {
        if (id < 1 || !repository.bloquearSolicitud(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Solicitud no encontrada");
        var anterior = repository.estado(id);
        if (anterior == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "La solicitud no tiene estado inicial");
        var permitidos = switch (anterior.estado()) {
            case "PENDIENTE" -> Set.of("EN_PREPARACION", "RECHAZADA");
            case "EN_PREPARACION" -> Set.of("ATENDIDA", "RECHAZADA");
            default -> Set.<String>of();
        };
        if (estado == null || !permitidos.contains(estado))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transición de solicitud no permitida");
        if ("RECHAZADA".equals(estado) && (motivo == null || motivo.isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo de rechazo es obligatorio");
        if (motivo != null && motivo.length() > 1000)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Motivo demasiado largo");
        if ("ATENDIDA".equals(estado) && !repository.unidadesCompletas(id))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Asigna todas las motocicletas solicitadas antes de confirmar");
        if ("RECHAZADA".equals(estado))
            repository.liberarUnidades(id, motivo.trim(), usuario);
        // Atender una solicitud de ensamblaje confirma que sus motos quedaron armadas (dato único de la moto).
        if ("ATENDIDA".equals(estado))
            preparacion.registrarVarias(repository.unidadesAsignadas(id), PreparacionMotos.ARMADA,
                "Solicitud de ensamblaje #" + id + " atendida", usuario);
        return repository.agregar(id, estado, motivo == null || motivo.isBlank() ? null : motivo.trim(), usuario);
    }
}

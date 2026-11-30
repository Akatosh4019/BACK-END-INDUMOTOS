package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.in.PreparacionMotosUseCase;
import pe.indumotos.solicitudes.application.port.out.SeguimientoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class GestionarSeguimiento implements GestionarSeguimientoUseCase {
    private final SeguimientoRepository repository;
    private final PreparacionMotosUseCase preparacion;

    public GestionarSeguimiento(SeguimientoRepository repository, PreparacionMotosUseCase preparacion) {
        this.repository = repository;
        this.preparacion = preparacion;
    }

    @Override
    public List<GestionarSeguimientoUseCase.Evento> historial(long id) {
        if (id < 1 || !repository.existeSolicitud(id))
            throw ReglaNegocioException.noEncontrado("Solicitud no encontrada");
        return repository.historial(id);
    }

    @Transactional
    @Override
    public GestionarSeguimientoUseCase.Evento avanzar(long id, String estado, String motivo, String usuario) {
        if (id < 1 || !repository.bloquearSolicitud(id))
            throw ReglaNegocioException.noEncontrado("Solicitud no encontrada");
        var anterior = repository.estado(id);
        if (anterior == null) throw ReglaNegocioException.conflicto("La solicitud no tiene estado inicial");
        var permitidos = switch (anterior.estado()) {
            case "PENDIENTE" -> Set.of("EN_PREPARACION", "RECHAZADA");
            case "EN_PREPARACION" -> Set.of("ATENDIDA", "RECHAZADA");
            default -> Set.<String>of();
        };
        if (estado == null || !permitidos.contains(estado))
            throw ReglaNegocioException.conflicto("Transición de solicitud no permitida");
        // Flujo de la empresa: Facturación revisa la reposición y la envía; recién entonces Almacén prepara.
        if (("EN_PREPARACION".equals(estado) || "ATENDIDA".equals(estado)) && !repository.enviadaAlmacen(id))
            throw ReglaNegocioException.conflicto("Facturación debe enviar primero la reposición a Almacén");
        if ("RECHAZADA".equals(estado) && (motivo == null || motivo.isBlank()))
            throw ReglaNegocioException.invalido("El motivo de rechazo es obligatorio");
        if (motivo != null && motivo.length() > 1000)
            throw ReglaNegocioException.invalido("Motivo demasiado largo");
        if ("ATENDIDA".equals(estado) && !repository.unidadesCompletas(id))
            throw ReglaNegocioException.conflicto("Asigna todas las motocicletas solicitadas antes de confirmar");
        if ("RECHAZADA".equals(estado))
            repository.liberarUnidades(id, motivo.trim(), usuario);
        // Atender una solicitud de ensamblaje confirma que sus motos quedaron armadas (dato único de la moto).
        if ("ATENDIDA".equals(estado))
            preparacion.registrarVarias(repository.unidadesAsignadas(id), PreparacionMotosUseCase.ARMADA,
                "Solicitud de ensamblaje #" + id + " atendida", usuario);
        return repository.agregar(id, estado, motivo == null || motivo.isBlank() ? null : motivo.trim(), usuario);
    }
}

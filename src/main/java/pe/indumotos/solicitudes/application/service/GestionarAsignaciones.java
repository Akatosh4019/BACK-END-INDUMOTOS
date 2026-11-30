package pe.indumotos.solicitudes.application.service;

import pe.indumotos.solicitudes.application.port.in.GestionarAsignacionesUseCase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.solicitudes.application.port.out.AsignacionRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class GestionarAsignaciones implements GestionarAsignacionesUseCase {
    private final AsignacionRepository repo;
    public GestionarAsignaciones(AsignacionRepository repo) { this.repo=repo; }

    @Override
    public List<GestionarAsignacionesUseCase.Candidata> elegibles(String chasis) {
        if (chasis == null || chasis.isBlank() || chasis.length() > 120)
            throw ReglaNegocioException.invalido("Indica un chasis para buscar");
        return repo.buscarElegibles(chasis.trim(),20);
    }

    @Transactional
    @Override
    public GestionarAsignacionesUseCase.Unidad asociar(long solicitudId,long detalleId,long motocicletaId,String usuario) {
        var linea=repo.bloquearLinea(solicitudId,detalleId);
        if (linea == null) throw ReglaNegocioException.noEncontrado("Línea de solicitud no encontrada");
        if (!"EN_PREPARACION".equals(linea.estado()))
            throw ReglaNegocioException.conflicto("La solicitud no está en preparación");
        if (linea.asignadas() >= linea.cantidad())
            throw ReglaNegocioException.conflicto("Cupo de la línea completo");
        if (!repo.bloquearMotocicleta(motocicletaId))
            throw ReglaNegocioException.noEncontrado("Motocicleta no encontrada");
        var moto=repo.candidata(motocicletaId);
        if (moto == null || !moto.marca().equalsIgnoreCase(linea.marca()) ||
            !moto.modelo().equalsIgnoreCase(linea.modelo()) || !moto.color().equalsIgnoreCase(linea.color()))
            throw ReglaNegocioException.conflicto("La unidad no está disponible o no coincide con la línea");
        return repo.asociar(detalleId,motocicletaId,usuario);
    }

    @Override
    public List<GestionarAsignacionesUseCase.Unidad> listar(long solicitudId,long detalleId) {
        if (repo.bloquearLinea(solicitudId,detalleId)==null)
            throw ReglaNegocioException.noEncontrado("Línea de solicitud no encontrada");
        return repo.asignadas(detalleId);
    }

    @Transactional
    @Override
    public void retirar(long solicitudId,long detalleId,long asociacionId,String motivo,String usuario) {
        var linea=repo.bloquearLinea(solicitudId,detalleId);
        if (linea == null) throw ReglaNegocioException.noEncontrado("Línea de solicitud no encontrada");
        if (!"EN_PREPARACION".equals(linea.estado()))
            throw ReglaNegocioException.conflicto("La solicitud no admite cambios de asignación");
        if (motivo == null || motivo.isBlank() || motivo.length()>1000)
            throw ReglaNegocioException.invalido("Se requiere un motivo de retiro");
        if (!repo.retirar(asociacionId,detalleId,usuario,motivo.trim()))
            throw ReglaNegocioException.noEncontrado("Asignación activa no encontrada");
    }
}

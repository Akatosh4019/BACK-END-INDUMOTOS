package pe.indumotos.solicitudes.application.port.in;

import java.time.OffsetDateTime;

import java.util.List;

/** Puerto de entrada: casos de uso que ofrece GestionarAsignaciones. */
public interface GestionarAsignacionesUseCase {
    record Candidata(long motocicletaId, String chasis, String marca, String modelo, String color) {}

    record Unidad(long asociacionId, long motocicletaId, String chasis, String asignador,
        OffsetDateTime fecha) {}

    List<GestionarAsignacionesUseCase.Candidata> elegibles(String chasis);

    GestionarAsignacionesUseCase.Unidad asociar(long solicitudId,long detalleId,long motocicletaId,String usuario);

    List<GestionarAsignacionesUseCase.Unidad> listar(long solicitudId,long detalleId);

    void retirar(long solicitudId,long detalleId,long asociacionId,String motivo,String usuario);
}

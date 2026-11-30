package pe.indumotos.ubicaciones.application.port.in;

import java.time.OffsetDateTime;

import java.util.List;

/** Puerto de entrada: casos de uso que ofrece GestionarUbicaciones. */
public interface GestionarUbicacionesUseCase {
    record SedeDetalle(long id, String codigo, String nombre, String tipo, String referencia, boolean activo) {}

    record Movimiento(long id, long motocicletaId, Long origenId, long destinoId,
        String destinoNombre, String tipo, String registrador, OffsetDateTime fecha) {}

    record Sede(long id, String codigo, String nombre, String tipo) {}

    List<GestionarUbicacionesUseCase.Sede> sedes();

    List<GestionarUbicacionesUseCase.SedeDetalle> todasLasSedes();

    GestionarUbicacionesUseCase.Sede crearSede(String codigo, String nombre, String tipo);

    GestionarUbicacionesUseCase.Sede crearSede(String codigo, String nombre, String tipo, String referencia);

    GestionarUbicacionesUseCase.SedeDetalle editarSede(long id, String nombre, String tipo, String referencia);

    GestionarUbicacionesUseCase.SedeDetalle cambiarEstadoSede(long id, boolean activo);

    GestionarUbicacionesUseCase.Movimiento actual(long motocicletaId);

    List<GestionarUbicacionesUseCase.Movimiento> historial(long motocicletaId);

    GestionarUbicacionesUseCase.Movimiento registrar(long motocicletaId, long destinoId, String usuario);

    GestionarUbicacionesUseCase.Movimiento trasladar(long motocicletaId, long destinoId, String usuario);
}

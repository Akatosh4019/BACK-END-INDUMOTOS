package pe.indumotos.trabajadores.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.seguridad.application.port.in.PermisosUseCase;

/** Puerto de entrada: casos de uso que ofrece GestionarCuentas. */
public interface GestionarCuentasUseCase {
    record EventoEstado(String estadoAnterior, String estadoNuevo, String motivo, String actor,
        OffsetDateTime fecha) {}

    record Detalle(long id, String nombreCompleto, String nombreUsuario, String rolCodigo,
        String rolNombre, String estado, String tiendaNombre, OffsetDateTime creadoEn,
        OffsetDateTime actualizadoEn, List<String> permisosEfectivos,
        List<PermisosUseCase.PermisoEfectivo> excepciones, GestionarCuentasUseCase.EventoEstado ultimoCambioEstado) {}

    Detalle consultar(long id);

    List<GestionarCuentasUseCase.EventoEstado> historial(long id);

    Detalle cambiarEstado(long id, String estadoSolicitado, String motivo, String actor);
}

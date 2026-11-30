package pe.indumotos.solicitudes.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.solicitudes.application.port.in.GestionarEnviosUseCase.Envio;

/** Puerto de salida: envíos de las motos de una solicitud de almacén a tienda. */
public interface EnvioRepository {
    record Unidad(long id, String chasis, long origenId, String origenTipo) {}
    record Pendiente(long motocicletaId, long origenId, long destinoId) {}

    List<Envio> listar(long solicitudId);

    Optional<Envio> activoDeMotocicleta(long motocicletaId);

    boolean existeSolicitud(long solicitudId);

    /** Bloquea la solicitud y devuelve su tienda de destino. */
    Optional<Long> bloquearSolicitud(long solicitudId);

    String estadoSolicitud(long solicitudId);

    List<Unidad> unidadesAsignadas(long solicitudId);

    int unidadesSolicitadas(long solicitudId);

    void despachar(long solicitudId, long motocicletaId, long origenId, long destinoId, String usuario);

    /** Quien solicitó las motos o Administración. */
    boolean puedeRecibir(String usuario, long solicitudId);

    List<Pendiente> bloquearPendientes(long solicitudId, long motocicletaId);

    void marcarRecibido(long solicitudId, long motocicletaId, String usuario);
}

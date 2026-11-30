package pe.indumotos.solicitudes.application.port.out;

import java.util.Optional;

/** Puerto de salida: borradores de solicitud guardados por cuenta. */
public interface BorradorSolicitudRepository {
    Optional<String> buscar(String usuario);

    void guardar(String usuario, String contenidoJson);

    void eliminar(String usuario);
}

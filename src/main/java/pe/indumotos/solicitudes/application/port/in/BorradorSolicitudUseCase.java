package pe.indumotos.solicitudes.application.port.in;

import java.util.Optional;

/** Caso de uso: borrador de la solicitud que la persona está armando (uno por cuenta, en JSON). */
public interface BorradorSolicitudUseCase {
    Optional<String> consultar(String usuario);

    void guardar(String usuario, String contenidoJson);

    void eliminar(String usuario);
}

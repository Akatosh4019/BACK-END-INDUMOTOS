package pe.indumotos.seguridad.application.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Puerto de salida: datos de la cuenta que se revisan al abrir sesión y en cada petición. */
public interface CuentaAccesoRepository {
    record EstadoClave(boolean debeCambiar, OffsetDateTime vence, String rolCodigo) {}
    /** Datos para autenticar: {@code activa} si la cuenta y su rol están activos. */
    record Credenciales(String nombreUsuario, String claveHash, boolean activa, String rolCodigo) {}

    Optional<Credenciales> credenciales(String nombreUsuario);

    boolean debeCambiarClave(String nombreUsuario);

    Optional<EstadoClave> estadoClave(String nombreUsuario);

    Long versionSesion(String nombreUsuario);
}

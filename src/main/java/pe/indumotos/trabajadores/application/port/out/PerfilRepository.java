package pe.indumotos.trabajadores.application.port.out;

import java.time.OffsetDateTime;
import java.util.Optional;
import pe.indumotos.trabajadores.application.port.in.PerfilUseCase.Perfil;

/** Puerto de salida: la propia cuenta de quien usa "Mi perfil". */
public interface PerfilRepository {
    record CuentaClave(long id, String nombreUsuario, String nombreCompleto, String claveHash,
        boolean debeCambiarClave, OffsetDateTime claveTemporalVence) {}

    Optional<Perfil> perfil(String nombreUsuario);

    /** Rol de la cuenta activa, o null si ya no está disponible. */
    String rolActivo(String nombreUsuario);

    /** Bloquea la cuenta activa para cambiar su contraseña. */
    Optional<CuentaClave> bloquearParaClave(String nombreUsuario);

    /** Guarda la clave nueva, quita la temporal y cierra las sesiones abiertas. */
    void guardarClave(long id, String claveHash);

    void registrarCambioDeClave(long id, String actor);

    /** Bloquea la cuenta activa y devuelve su id. */
    Optional<Long> bloquear(String nombreUsuario);

    void guardarTelefono(long id, String telefono);
}

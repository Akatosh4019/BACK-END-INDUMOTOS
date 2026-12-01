package pe.indumotos.seguridad.application.port.out;

import pe.indumotos.seguridad.application.port.in.SesionesUseCase.Renovacion;

import java.time.Instant;
import java.util.UUID;

/** Puerto de salida: sesiones renovables (refresh token) guardadas fuera del dominio. */
public interface SesionesRenovablesPort {
    String crear(String usuario, long version, Instant ahora);

    Renovacion renovar(String anterior, Instant ahora);

    void revocar(UUID familia, Instant ahora);

    void revocarToken(String token, Instant ahora);

    int revocarOtras(String usuario, UUID familiaActual, Instant ahora);

    UUID familia(String token);

    boolean activa(UUID familia);
}

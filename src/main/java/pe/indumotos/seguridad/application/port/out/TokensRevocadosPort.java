package pe.indumotos.seguridad.application.port.out;

import java.time.Instant;

/** Puerto de salida: lista de tokens de acceso revocados antes de expirar (cierre de sesión). */
public interface TokensRevocadosPort {
    void revocar(String token, Instant expiraEn);

    boolean revocado(String token);
}

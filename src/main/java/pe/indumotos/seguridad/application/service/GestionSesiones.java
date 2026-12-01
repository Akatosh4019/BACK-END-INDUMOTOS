package pe.indumotos.seguridad.application.service;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import pe.indumotos.seguridad.application.port.in.SesionesUseCase;
import pe.indumotos.seguridad.application.port.out.SesionesRenovablesPort;
import pe.indumotos.seguridad.application.port.out.TokensRevocadosPort;

@Service
public class GestionSesiones implements SesionesUseCase {
    private final SesionesRenovablesPort sesiones;
    private final TokensRevocadosPort revocados;

    public GestionSesiones(SesionesRenovablesPort sesiones, TokensRevocadosPort revocados) {
        this.sesiones = sesiones;
        this.revocados = revocados;
    }

    @Override
    public String abrir(String nombreUsuario, long version, Instant ahora) {
        return sesiones.crear(nombreUsuario, version, ahora);
    }

    @Override
    public Renovacion renovar(String token, Instant ahora) {
        return sesiones.renovar(token, ahora);
    }

    @Override
    public UUID familia(String token) {
        return sesiones.familia(token);
    }

    @Override
    public void cerrar(String tokenAcceso, Instant expiraEn, String sesion) {
        revocados.revocar(tokenAcceso, expiraEn);
        if (sesion != null) sesiones.revocar(UUID.fromString(sesion), Instant.now());
    }

    @Override
    public void cerrarRenovacion(String tokenRenovacion) {
        if (tokenRenovacion != null && !tokenRenovacion.isBlank())
            sesiones.revocarToken(tokenRenovacion, Instant.now());
    }

    @Override
    public int cerrarOtras(String nombreUsuario, String sesionActual) {
        return sesiones.revocarOtras(nombreUsuario, sesionActual == null ? null : UUID.fromString(sesionActual), Instant.now());
    }
}

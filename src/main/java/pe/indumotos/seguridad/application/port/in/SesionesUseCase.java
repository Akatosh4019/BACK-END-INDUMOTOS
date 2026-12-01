package pe.indumotos.seguridad.application.port.in;

import java.time.Instant;
import java.util.UUID;

/**
 * Caso de uso: sesiones de la cuenta. Cada inicio de sesión abre una familia de renovaciones (refresh token);
 * cerrar la sesión revoca el token de acceso y toda su familia.
 */
public interface SesionesUseCase {
    record Renovacion(String token, String usuario, long version, Instant limite) {}

    /** Abre una sesión y devuelve su token de renovación. */
    String abrir(String nombreUsuario, long version, Instant ahora);

    /** Cambia el token de renovación por uno nuevo, o null si la sesión venció o fue cerrada. */
    Renovacion renovar(String token, Instant ahora);

    /** Familia (identificador de sesión) a la que pertenece el token de renovación. */
    UUID familia(String token);

    /** Cierra la sesión actual: el token de acceso deja de valer y la familia ya no se renueva. */
    void cerrar(String tokenAcceso, Instant expiraEn, String sesion);

    /** Cierra la familia de la cookie actual, sin emitir ni renovar pases de acceso. */
    void cerrarRenovacion(String tokenRenovacion);

    /**
     * Cierra las demás sesiones de la cuenta y deja abierta la actual.
     * @param sesionActual identificador de la sesión (claim {@code sid}), o null.
     * @return cuántas sesiones se cerraron.
     */
    int cerrarOtras(String nombreUsuario, String sesionActual);
}

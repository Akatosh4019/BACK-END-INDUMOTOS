package pe.indumotos.application.seguridad;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Política única de contraseñas de Indumotos. Se aplica cada vez que se fija una contraseña:
 * la inicial al crear la cuenta, la temporal que asigna Administración, la que la persona crea en Mi perfil
 * (o al reemplazar una temporal) y la que se crea con un código de recuperación.
 * Regla: de 12 a 100 caracteres, con al menos una mayúscula, una minúscula, un número y un símbolo, sin espacios.
 * Las contraseñas ya guardadas no se invalidan: la regla rige para las nuevas.
 */
public final class PoliticaClave {
    public static final int MINIMO = 12;
    public static final int MAXIMO = 100;
    public static final String MENSAJE =
        "La contraseña debe tener de 12 a 100 caracteres, con mayúscula, minúscula, número y símbolo, sin espacios";

    private PoliticaClave() {}

    public static boolean cumple(String clave) {
        return clave != null
            && clave.length() >= MINIMO && clave.length() <= MAXIMO
            && clave.codePoints().anyMatch(Character::isUpperCase)
            && clave.codePoints().anyMatch(Character::isLowerCase)
            && clave.codePoints().anyMatch(Character::isDigit)
            && clave.codePoints().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))
            && clave.codePoints().noneMatch(Character::isWhitespace);
    }

    /** Lanza 400 con un mensaje claro si la contraseña no cumple la política. */
    public static void validar(String clave) {
        if (!cumple(clave)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, MENSAJE);
    }

    /**
     * Las cuentas compartidas de pantalla (Vitrina) no tienen dueño: su contraseña la gestiona Administración
     * y no se les obliga a cambiarla al ingresar (nadie en particular podría hacerlo).
     */
    public static boolean esCuentaCompartida(String rolCodigo) {
        return "PANTALLA".equals(PoliticaPermisos.modoSesion(rolCodigo));
    }
}

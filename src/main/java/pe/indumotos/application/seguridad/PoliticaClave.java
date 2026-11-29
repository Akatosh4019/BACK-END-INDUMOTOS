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

    public static final String MENSAJE_PERSONAL = "La contraseña no debe contener el nombre ni el usuario de la cuenta";

    /** Valida la política y, además, que no contenga datos de la persona (usuario o partes de su nombre). */
    public static void validar(String clave, String... datosPersonales) {
        validar(clave);
        if (contieneDatoPersonal(clave, datosPersonales))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, MENSAJE_PERSONAL);
    }

    /**
     * True si la contraseña contiene el usuario o alguna palabra del nombre de 4 letras o más,
     * sin distinguir mayúsculas ni tildes (por ejemplo "Mendoza-2026!" para Carlos Mendoza).
     */
    public static boolean contieneDatoPersonal(String clave, String... datosPersonales) {
        if (clave == null || datosPersonales == null) return false;
        String texto = normalizar(clave);
        for (String dato : datosPersonales) {
            if (dato == null) continue;
            for (String parte : normalizar(dato).split("[^a-z0-9]+"))
                if (parte.length() >= 4 && texto.contains(parte)) return true;
        }
        return false;
    }

    private static String normalizar(String valor) {
        return java.text.Normalizer.normalize(valor, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT);
    }

    /** Horas que tiene la persona para reemplazar la contraseña inicial o temporal que le entregó Administración. */
    public static final int HORAS_TEMPORAL = 72;
    public static final String MENSAJE_VENCIDA =
        "Tu contraseña temporal venció. Pide a Administración que te asigne una nueva.";

    /** Momento en que vence una contraseña temporal asignada ahora. */
    public static java.time.OffsetDateTime venceTemporal() {
        return java.time.OffsetDateTime.now().plusHours(HORAS_TEMPORAL);
    }

    /** Una contraseña temporal sin fecha (por ejemplo, la recuperación de emergencia del servidor) no vence. */
    public static boolean vencida(java.time.OffsetDateTime vence) {
        return vence != null && vence.isBefore(java.time.OffsetDateTime.now());
    }

    /**
     * Las cuentas compartidas de pantalla (Vitrina) no tienen dueño: su contraseña la gestiona Administración
     * y no se les obliga a cambiarla al ingresar (nadie en particular podría hacerlo).
     */
    public static boolean esCuentaCompartida(String rolCodigo) {
        return "PANTALLA".equals(PoliticaPermisos.modoSesion(rolCodigo));
    }

    /**
     * Si la cuenta tiene pendiente reemplazar su contraseña. Una cuenta compartida nunca lo tiene, aunque un dato
     * anterior lo marque (o haya cambiado de rol): se le exigiría algo que no puede hacer.
     */
    public static boolean cambioPendiente(boolean debeCambiarClave, String rolCodigo) {
        return debeCambiarClave && !esCuentaCompartida(rolCodigo);
    }
}

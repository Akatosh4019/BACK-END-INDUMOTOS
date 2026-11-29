package pe.indumotos.application.trabajadores;

/**
 * Reglas de composición de la contraseña temporal que asigna Administración (las mismas que muestra la web):
 * al menos una mayúscula, una minúscula, un número y un símbolo, sin espacios. El largo (12 a 100) se valida aparte.
 */
public final class ComposicionClave {
    public static final String MENSAJE = "La contraseña temporal debe tener mayúscula, minúscula, número y símbolo, sin espacios";

    private ComposicionClave() {}

    public static boolean cumple(String clave) {
        return clave != null
            && clave.codePoints().anyMatch(Character::isUpperCase)
            && clave.codePoints().anyMatch(Character::isLowerCase)
            && clave.codePoints().anyMatch(Character::isDigit)
            && clave.codePoints().anyMatch(c -> !Character.isLetterOrDigit(c) && !Character.isWhitespace(c))
            && clave.codePoints().noneMatch(Character::isWhitespace);
    }
}

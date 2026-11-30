package pe.indumotos.application.trabajadores;

import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/**
 * Reglas comunes de los datos personales del trabajador, usadas al crear y al editar.
 * Solo se piden los datos que el sistema necesita (Ley 29733): documento, contacto y acceso.
 */
public final class DatosTrabajador {
    private DatosTrabajador() {}

    public static final Set<String> TIPOS_DOCUMENTO = Set.of("DNI", "CE", "PASAPORTE", "OTRO");

    /** Documento ya validado: ambos nulos si no se registró documento. */
    public record Documento(String tipo, String numero) {}

    public static Documento documento(String tipo, String numero) {
        String valor = numero == null ? "" : numero.trim().toUpperCase(Locale.ROOT);
        if (valor.isEmpty()) return new Documento(null, null);
        String t = tipo == null || tipo.isBlank()
            ? (valor.matches("[0-9]{8}") ? "DNI" : "OTRO")
            : tipo.trim().toUpperCase(Locale.ROOT);
        if (!TIPOS_DOCUMENTO.contains(t))
            throw invalido("Tipo de documento no válido: usa DNI, CE, PASAPORTE u OTRO");
        if (t.equals("DNI") && !valor.matches("[0-9]{8}"))
            throw invalido("El DNI debe tener 8 dígitos");
        if (!valor.matches("[A-Z0-9-]{5,20}"))
            throw invalido("El documento debe tener entre 5 y 20 letras, números o guiones");
        return new Documento(t, valor);
    }

    public static String correo(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String correo = valor.trim().toLowerCase(Locale.ROOT);
        if (correo.length() > 160 || !correo.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"))
            throw invalido("El correo no es válido");
        return correo;
    }

    /**
     * Regla única de teléfono (Trabajadores y Mi perfil): celular peruano de 9 dígitos que empieza con 9,
     * con o sin +51. Se guarda como "987 654 321". Vacío quita el teléfono.
     */
    public static String telefono(String valor) {
        String digitos = valor == null ? "" : valor.replaceAll("[\\s-]", "");
        if (digitos.isEmpty()) return null;
        if (digitos.startsWith("+51")) digitos = digitos.substring(3);
        else if (digitos.startsWith("51") && digitos.length() == 11) digitos = digitos.substring(2);
        if (!digitos.matches("9\\d{8}")) throw invalido("Escribe un celular de 9 dígitos que empiece con 9");
        return digitos.substring(0, 3) + " " + digitos.substring(3, 6) + " " + digitos.substring(6);
    }

    /** Al registrar o editar un trabajador el celular es obligatorio (mismo formato que {@link #telefono}). */
    public static String telefonoObligatorio(String valor) {
        String telefono = telefono(valor);
        if (telefono == null) throw invalido("Escribe el celular: 9 dígitos que empiecen con 9");
        return telefono;
    }

    /**
     * Correo obligatorio de Gmail (nombre@gmail.com): letras, números y puntos, sin empezar,
     * terminar ni repetir el punto. Se guarda en minúsculas.
     */
    public static String correoGmail(String valor) {
        String correo = correo(valor);
        if (correo == null) throw invalido("Escribe el correo electrónico");
        if (!esGmail(correo)) throw invalido("El correo debe ser de Gmail, por ejemplo nombre@gmail.com");
        return correo;
    }

    static boolean esGmail(String correo) {
        return correo.matches("[a-z0-9](?:[a-z0-9.]*[a-z0-9])?@gmail\\.com") && !correo.contains("..");
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}

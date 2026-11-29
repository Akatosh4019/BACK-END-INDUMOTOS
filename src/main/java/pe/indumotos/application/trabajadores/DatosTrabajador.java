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

    public static String telefono(String valor) {
        if (valor == null || valor.isBlank()) return null;
        String telefono = valor.trim();
        if (!telefono.matches("[+0-9 -]{6,30}")) throw invalido("El teléfono no es válido");
        return telefono;
    }

    /** Roles que trabajan en una tienda concreta y deben tener sede. */
    public static boolean rolConTienda(String rol) {
        return "COMERCIAL".equals(rol) || "FACTURACION".equals(rol) || "VITRINA".equals(rol);
    }

    private static ResponseStatusException invalido(String mensaje) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
    }
}

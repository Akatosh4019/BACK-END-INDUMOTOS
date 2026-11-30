package pe.indumotos.trabajadores.application.port.out;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Consulta los nombres de una persona por su DNI en un proveedor externo con datos de RENIEC.
 * Solo se piden nombres y apellidos: es lo que necesita el registro de trabajadores.
 */
public interface ConsultaDni {

    /** Datos que devuelve la consulta, ya con mayúsculas y minúsculas normales. */
    record PersonaDni(String dni, String nombres, String apellidoPaterno, String apellidoMaterno) {
        public String nombreCompleto() {
            return String.join(" ", Arrays.stream(new String[] {nombres, apellidoPaterno, apellidoMaterno})
                .filter(p -> p != null && !p.isBlank()).toList());
        }
    }

    /** El proveedor no está configurado (falta el token en el .env). */
    class NoConfigurada extends RuntimeException {
        public NoConfigurada() { super("La consulta de DNI no está configurada"); }
    }

    /** El proveedor no respondió o rechazó la consulta (token inválido, sin créditos, caído). */
    class ProveedorNoDisponible extends RuntimeException {
        public ProveedorNoDisponible(String detalle) { super(detalle); }
    }

    boolean configurada();

    /** Vacío si el DNI no existe en RENIEC. */
    Optional<PersonaDni> buscar(String dni);

    static boolean dniValido(String dni) {
        return dni != null && dni.matches("[0-9]{8}");
    }

    Set<String> PARTICULAS = Set.of("de", "del", "la", "las", "los", "y");

    /** "JOSE PEDRO" → "Jose Pedro"; "DE LA CRUZ" → "de la Cruz" (partículas en minúscula salvo al inicio). */
    static String capitalizar(String texto) {
        if (texto == null) return "";
        Locale es = Locale.forLanguageTag("es-PE");
        String[] palabras = texto.trim().toLowerCase(es).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String p : palabras) {
            if (p.isEmpty()) continue;
            if (!sb.isEmpty()) sb.append(' ');
            if (!sb.isEmpty() && PARTICULAS.contains(p)) sb.append(p);
            else sb.append(p.substring(0, 1).toUpperCase(es)).append(p.substring(1));
        }
        return sb.toString();
    }
}

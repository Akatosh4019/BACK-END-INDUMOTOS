package pe.indumotos.llegadas.domain;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Número de guía de remisión con el formato de SUNAT: serie de 4 letras o números, guion y correlativo
 * de hasta 8 dígitos (T001-00012345, EG07-123). Se guarda siempre como SERIE-00000000, la misma regla
 * que aplica el aplicativo móvil, para que una misma guía no se registre dos veces escrita distinto.
 */
public final class NumeroGuiaSunat {
    public static final String MENSAJE = "Ingresa la guía como serie-número de SUNAT, por ejemplo T001-00012345.";
    private static final Pattern FORMATO = Pattern.compile("([A-Z0-9]{4})-(\\d{1,8})");

    private NumeroGuiaSunat() {}

    /** Devuelve la guía normalizada o null si no tiene el formato de SUNAT. */
    public static String normalizar(String valor) {
        if (valor == null) return null;
        var partes = FORMATO.matcher(valor.trim().toUpperCase(Locale.ROOT));
        if (!partes.matches()) return null;
        String numero = partes.group(2);
        if (numero.chars().allMatch(c -> c == '0')) return null;
        return partes.group(1) + "-" + "0".repeat(8 - numero.length()) + numero;
    }
}

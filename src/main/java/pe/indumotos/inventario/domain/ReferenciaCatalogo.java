package pe.indumotos.inventario.domain;

import java.util.Locale;

/**
 * Lo que la ficha técnica del modelo (Catálogo) ya define para todas sus unidades.
 *
 * <p>{@code transmision} es el texto del catálogo (p. ej. "Mecánica de 5 velocidades") y
 * {@code transmisionTipo} su equivalente en las opciones de la ficha ampliada (Manual, Automática
 * o Semiautomática). Los valores null significan que el catálogo no lo define.</p>
 */
public record ReferenciaCatalogo(String motorizacion, Integer cilindrada, String transmision, String transmisionTipo) {

    public static final String COMBUSTION = "COMBUSTION";
    public static final String ELECTRICA = "ELECTRICA";

    public static ReferenciaCatalogo vacia() { return new ReferenciaCatalogo(null, null, null, null); }

    /** Construye la referencia a partir de la ficha técnica del modelo, deduciendo el tipo de transmisión. */
    public static ReferenciaCatalogo de(String motorizacion, Integer cilindrada, String transmision) {
        String texto = transmision == null || transmision.isBlank() ? null : transmision.trim();
        return new ReferenciaCatalogo(motorizacion, cilindrada, texto, tipoDeTransmision(texto));
    }

    public boolean electrica() { return ELECTRICA.equals(motorizacion); }

    public boolean combustion() { return COMBUSTION.equals(motorizacion); }

    /** "Semiautomática de 4 velocidades" → Semiautomática; "Mecánica…" o "Manual…" → Manual; "Automática" → Automática. */
    static String tipoDeTransmision(String texto) {
        if (texto == null) return null;
        String t = texto.toLowerCase(Locale.ROOT);
        if (t.startsWith("semiautom")) return "Semiautomática";
        if (t.startsWith("autom")) return "Automática";
        if (t.startsWith("mecánica") || t.startsWith("mecanica") || t.startsWith("manual")) return "Manual";
        return null;
    }
}

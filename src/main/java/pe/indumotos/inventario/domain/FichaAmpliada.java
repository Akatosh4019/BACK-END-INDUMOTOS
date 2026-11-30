package pe.indumotos.inventario.domain;

import java.util.List;
import java.util.Locale;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Características de una motocicleta que completan su ficha (las mismas en la web y en el móvil).
 *
 * <p>Todos los datos son opcionales: se registran solo los conocidos. {@code version} es la versión
 * que la persona tenía a la vista al editar; si otra persona guardó antes, el cambio se rechaza.</p>
 */
public record FichaAmpliada(Integer anio, Integer cilindrada, String transmision, String combustible,
                            String descripcion, long version) {

    public static final List<String> TRANSMISIONES = List.of("Manual", "Automática", "Semiautomática");
    public static final List<String> COMBUSTIBLES = List.of("Gasolina", "Eléctrica", "Híbrida");

    /** Ficha de una motocicleta que todavía no tiene características registradas. */
    public static FichaAmpliada vacia() { return new FichaAmpliada(null, null, null, null, null, 0); }

    /** Valida las reglas y devuelve una copia limpia: textos sin espacios sobrantes y vacíos como null. */
    public FichaAmpliada normalizada() {
        if (version < 0) throw invalido("La versión de la ficha no es válida");
        if (anio != null && (anio < 1900 || anio > 2100)) throw invalido("El año debe estar entre 1900 y 2100");
        if (cilindrada != null && (cilindrada < 1 || cilindrada > 5000))
            throw invalido("La cilindrada debe estar entre 1 y 5000 cc");
        String texto = limpio(descripcion);
        if (texto != null && texto.length() > 2000) throw invalido("La descripción admite hasta 2000 caracteres");
        return new FichaAmpliada(anio, cilindrada,
            opcion(transmision, TRANSMISIONES, "La transmisión debe ser Manual, Automática o Semiautomática"),
            opcion(combustible, COMBUSTIBLES, "El combustible debe ser Gasolina, Eléctrica o Híbrida"),
            texto, version);
    }

    /** Acepta la opción sin importar mayúsculas y la guarda con su escritura oficial. */
    private static String opcion(String valor, List<String> opciones, String mensaje) {
        String limpio = limpio(valor);
        if (limpio == null) return null;
        String buscado = limpio.toLowerCase(Locale.ROOT);
        return opciones.stream().filter(o -> o.toLowerCase(Locale.ROOT).equals(buscado)).findFirst()
            .orElseThrow(() -> invalido(mensaje));
    }

    private static String limpio(String valor) {
        if (valor == null) return null;
        String texto = valor.trim();
        return texto.isEmpty() ? null : texto;
    }

    private static ReglaNegocioException invalido(String mensaje) { return ReglaNegocioException.invalido(mensaje); }
}

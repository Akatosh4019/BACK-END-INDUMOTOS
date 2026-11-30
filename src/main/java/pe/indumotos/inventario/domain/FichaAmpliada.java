package pe.indumotos.inventario.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Características de una motocicleta que completan su ficha (las mismas en la web y en el móvil).
 *
 * <p>Todos los datos son opcionales: se registran solo los conocidos. {@code version} es la versión
 * que la persona tenía a la vista al editar; si otra persona guardó antes, el cambio se rechaza.
 * Lo que el catálogo ya define para el modelo (motorización, cilindrada y transmisión) manda:
 * la unidad no puede contradecirlo.</p>
 */
public record FichaAmpliada(Integer anio, Integer cilindrada, String transmision, String combustible,
                            String descripcion, long version) {

    public static final List<String> TRANSMISIONES = List.of("Manual", "Automática", "Semiautomática");
    public static final List<String> COMBUSTIBLES = List.of("Gasolina", "Eléctrica", "Híbrida");
    public static final String ELECTRICA = "Eléctrica";
    public static final int ANIO_MINIMO = 1900;

    /** Ficha de una motocicleta que todavía no tiene características registradas. */
    public static FichaAmpliada vacia() { return new FichaAmpliada(null, null, null, null, null, 0); }

    /**
     * Valida las reglas propias y devuelve una copia limpia: textos sin espacios sobrantes y vacíos como null.
     * {@code anioMaximo} es el año siguiente al actual (un modelo puede salir con el año que viene).
     */
    public FichaAmpliada normalizada(int anioMaximo) {
        if (version < 0) throw invalido("La versión de la ficha no es válida");
        if (anio != null && (anio < ANIO_MINIMO || anio > anioMaximo))
            throw invalido("El año debe estar entre " + ANIO_MINIMO + " y " + anioMaximo);
        if (cilindrada != null && (cilindrada < 1 || cilindrada > 5000))
            throw invalido("La cilindrada debe estar entre 1 y 5000 cc");
        String texto = limpio(descripcion);
        if (texto != null && texto.length() > 2000) throw invalido("La descripción admite hasta 2000 caracteres");
        String comb = opcion(combustible, COMBUSTIBLES, "El combustible debe ser Gasolina, Eléctrica o Híbrida");
        if (ELECTRICA.equals(comb) && cilindrada != null)
            throw invalido("Una moto eléctrica no tiene cilindrada: deja ese dato vacío");
        return new FichaAmpliada(anio, cilindrada,
            opcion(transmision, TRANSMISIONES, "La transmisión debe ser Manual, Automática o Semiautomática"),
            comb, texto, version);
    }

    /** Primera contradicción con la ficha técnica del modelo, si la hay (para avisar o rechazar). */
    public Optional<String> contradiccionCon(ReferenciaCatalogo modelo) {
        if (modelo.electrica() && combustible != null && !ELECTRICA.equals(combustible))
            return Optional.of("Según el catálogo este modelo es eléctrico: el combustible debe ser Eléctrica");
        if (modelo.electrica() && cilindrada != null)
            return Optional.of("Según el catálogo este modelo es eléctrico y no tiene cilindrada");
        if (modelo.combustion() && ELECTRICA.equals(combustible))
            return Optional.of("Según el catálogo este modelo es a combustión: elige Gasolina o Híbrida");
        if (modelo.cilindrada() != null && cilindrada != null && !Objects.equals(modelo.cilindrada(), cilindrada))
            return Optional.of("Según el catálogo la cilindrada del modelo es " + modelo.cilindrada() + " cc");
        if (modelo.transmisionTipo() != null && transmision != null && !modelo.transmisionTipo().equals(transmision))
            return Optional.of("Según el catálogo la transmisión del modelo es " + modelo.transmision());
        return Optional.empty();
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

package pe.indumotos.ventas.domain;

import java.util.Locale;
import java.util.Set;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Reglas del pedido de ensamblaje (armado de una moto en caja). Fuente única de estados y transiciones.
 *
 * <pre>
 * PENDIENTE ──▶ EN_PROCESO ──▶ TERMINADO        (TERMINADO exige confirmar que la moto quedó armada)
 *     ▲              │                │
 *     └── en espera ─┘     corrección con motivo
 * </pre>
 * Facturación lo crea para un mecánico con cuenta; solo ese mecánico (o Administración) guarda el avance.
 * Cada estado se refleja en la preparación de la moto: EN_PROCESO → EN_ENSAMBLAJE, TERMINADO → ARMADA,
 * PENDIENTE → EN_ESPERA.
 */
public final class FlujoPedidoArmado {
    public static final String PENDIENTE = "PENDIENTE";
    public static final String EN_ESPERA = "EN_ESPERA";
    public static final String EN_PROCESO = "EN_PROCESO";
    public static final String TERMINADO = "TERMINADO";
    /** Estados de un pedido que aún no terminó. */
    public static final Set<String> ACTIVOS = Set.of(PENDIENTE, EN_ESPERA, EN_PROCESO);
    private static final Set<String> ACTUALES = Set.of(PENDIENTE, EN_ESPERA, EN_PROCESO, TERMINADO);
    private static final Set<String> ELEGIBLES = Set.of(PENDIENTE, EN_PROCESO, TERMINADO);

    private FlujoPedidoArmado() {}

    /** Solo se pide armar una moto en caja, vendible o vendida, y sin otro pedido abierto. */
    public static void exigirPedible(String preparacion, String disponibilidad, boolean armadoPendiente) {
        if (!"EN_CAJA".equals(preparacion)) throw conflicto("Solo se puede pedir ensamblaje de una moto en caja.");
        if (!Set.of("DISPONIBLE", "VENDIDA").contains(disponibilidad))
            throw conflicto("Revisa la disponibilidad, el tránsito o los bloqueos de la moto.");
        if (armadoPendiente) throw conflicto("La moto ya tiene un pedido de ensamblaje activo.");
    }

    /** Nombre del mecánico tal como figura en la lista (mayúsculas, sin espacios extremos). */
    public static String mecanico(String nombre) {
        return nombre == null ? "" : nombre.trim().toUpperCase(Locale.ROOT);
    }

    /** Observación de Facturación o motivo del mecánico: hasta 1000 caracteres. */
    public static String texto(String valor, String campo) {
        String v = valor == null ? "" : valor.trim();
        if (v.length() > 1000) throw ReglaNegocioException.invalido(campo + " admite hasta 1000 caracteres.");
        return v;
    }

    /**
     * Valida el cambio pedido por el mecánico. Devuelve falso si no cambia nada (mismo estado).
     *
     * @param motivo ya recortado
     */
    public static boolean validarCambio(String actual, String nuevo, String motivo, boolean confirmarTerminada) {
        if (!ACTUALES.contains(actual) || nuevo == null || !ELEGIBLES.contains(nuevo))
            throw conflicto("Ese estado no se puede cambiar.");
        if (actual.equals(nuevo)) return false;
        if (TERMINADO.equals(nuevo) && !confirmarTerminada)
            throw ReglaNegocioException.invalido("Confirma que esta moto está completamente armada.");
        if ((PENDIENTE.equals(nuevo) || TERMINADO.equals(actual)) && motivo.isBlank())
            throw ReglaNegocioException.invalido("Indica por qué queda en espera o por qué corriges el estado.");
        return true;
    }

    /** Etapa de preparación de la moto que corresponde al estado del pedido. */
    public static String etapaPreparacion(String estado) {
        return switch (estado) {
            case TERMINADO -> "ARMADA";
            case EN_PROCESO -> "EN_ENSAMBLAJE";
            default -> "EN_ESPERA";
        };
    }

    private static ReglaNegocioException conflicto(String mensaje) { return ReglaNegocioException.conflicto(mensaje); }
}

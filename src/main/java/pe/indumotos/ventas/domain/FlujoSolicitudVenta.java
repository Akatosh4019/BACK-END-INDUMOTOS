package pe.indumotos.ventas.domain;

import java.util.Set;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Reglas del flujo de una solicitud de venta. Fuente única de estados y transiciones; no toca la base de datos.
 *
 * <pre>
 * PENDIENTE ──ATENDER──▶ EN_ATENCION ──venta──▶ VENDIDA
 *   │ cancela (vendedor) ▶ CANCELADA     │ pide cancelar (vendedor) ▶ CANCELACION_SOLICITADA
 *   │ RECHAZAR ▶ RECHAZADA               │ RECHAZAR ▶ RECHAZADA      ├ ACEPTAR_CANCELACION ▶ CANCELADA
 *                                                                    └ CONTINUAR ▶ EN_ATENCION
 * </pre>
 * Una solicitud no reserva la moto: al venderla (Registro de ventas), las demás solicitudes activas de esa unidad se
 * rechazan. La preparación de la moto se coordina con un pedido de ensamblaje ({@link FlujoPedidoArmado}).
 */
public final class FlujoSolicitudVenta {
    public static final String PENDIENTE = "PENDIENTE";
    public static final String EN_ATENCION = "EN_ATENCION";
    public static final String CANCELACION_SOLICITADA = "CANCELACION_SOLICITADA";
    public static final String CANCELADA = "CANCELADA";
    public static final String RECHAZADA = "RECHAZADA";
    public static final String VENDIDA = "VENDIDA";

    public static final Set<String> ESTADOS = Set.of(PENDIENTE, EN_ATENCION, CANCELACION_SOLICITADA, CANCELADA, RECHAZADA, VENDIDA);
    /** Estados en los que la solicitud sigue abierta. */
    public static final Set<String> ACTIVOS = Set.of(PENDIENTE, EN_ATENCION, CANCELACION_SOLICITADA);
    /** Acciones del equipo que atiende (Facturación o Administración). */
    public static final Set<String> ACCIONES = Set.of("ATENDER", "RECHAZAR", "ACEPTAR_CANCELACION", "CONTINUAR");

    private FlujoSolicitudVenta() {}

    public static boolean activo(String estado) { return ACTIVOS.contains(estado); }

    /** Estado que resulta cuando el vendedor cancela su propia solicitud. */
    public static String alCancelar(String estado) {
        return switch (estado) {
            case PENDIENTE -> CANCELADA;
            case EN_ATENCION -> CANCELACION_SOLICITADA;
            default -> throw conflicto("La solicitud ya no admite cancelación.");
        };
    }

    /** Estado que resulta de una acción del equipo que atiende. */
    public static String alAtender(String accion, String estado) {
        if (accion == null || !ACCIONES.contains(accion)) throw ReglaNegocioException.invalido("Acción no válida.");
        return switch (accion) {
            case "ATENDER" -> exigir(estado, Set.of(PENDIENTE), "La solicitud ya fue atendida.", EN_ATENCION);
            case "RECHAZAR" -> exigir(estado, Set.of(PENDIENTE, EN_ATENCION), "Esta solicitud ya no se puede rechazar.", RECHAZADA);
            case "ACEPTAR_CANCELACION" -> exigir(estado, Set.of(CANCELACION_SOLICITADA), "No hay una cancelación pendiente.", CANCELADA);
            default -> exigir(estado, Set.of(CANCELACION_SOLICITADA), "No hay una cancelación pendiente.", EN_ATENCION);
        };
    }

    /** Evento del historial cuando el vendedor corrige su solicitud. */
    public static final String EDITADA = "EDITADA";
    /** Evento del historial cuando Facturación abre una solicitud que ya estaba en atención. */
    public static final String VISTA = "VISTA";

    /** El vendedor solo corrige su solicitud mientras Facturación no la abrió. */
    public static void exigirEditable(String estado) {
        if (!PENDIENTE.equals(estado))
            throw conflicto("Solo puedes editar una solicitud pendiente; Facturación ya pudo comenzar su atención.");
    }

    /** La venta solo se registra con la solicitud en atención (sin cancelación pendiente). */
    public static void exigirEnAtencion(String estado) {
        if (!EN_ATENCION.equals(estado)) throw conflicto("La solicitud debe estar en atención, sin cancelación pendiente.");
    }

    private static String exigir(String estado, Set<String> permitidos, String mensaje, String siguiente) {
        if (!permitidos.contains(estado)) throw conflicto(mensaje);
        return siguiente;
    }

    private static ReglaNegocioException conflicto(String mensaje) {
        return ReglaNegocioException.conflicto(mensaje);
    }
}

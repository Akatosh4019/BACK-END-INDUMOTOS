package pe.indumotos.shared.domain;

/**
 * Una regla del negocio no se cumple. Es una excepción del dominio: no conoce HTTP ni Spring.
 * El adaptador web ({@code ManejadorReglasNegocio}) traduce el motivo al código de respuesta.
 */
public class ReglaNegocioException extends RuntimeException {
    public enum Motivo { INVALIDO, PROHIBIDO, NO_ENCONTRADO, CONFLICTO, NO_PROCESABLE, NO_DISPONIBLE }

    private final Motivo motivo;

    public ReglaNegocioException(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    public static ReglaNegocioException invalido(String mensaje) { return new ReglaNegocioException(Motivo.INVALIDO, mensaje); }
    public static ReglaNegocioException prohibido(String mensaje) { return new ReglaNegocioException(Motivo.PROHIBIDO, mensaje); }
    public static ReglaNegocioException noEncontrado(String mensaje) { return new ReglaNegocioException(Motivo.NO_ENCONTRADO, mensaje); }
    public static ReglaNegocioException conflicto(String mensaje) { return new ReglaNegocioException(Motivo.CONFLICTO, mensaje); }

    /** El dato llegó bien formado pero no se puede procesar (p. ej. una foto ilegible). */
    public static ReglaNegocioException noProcesable(String mensaje) { return new ReglaNegocioException(Motivo.NO_PROCESABLE, mensaje); }
    /** Un servicio externo del que depende la operación no responde. */
    public static ReglaNegocioException noDisponible(String mensaje) { return new ReglaNegocioException(Motivo.NO_DISPONIBLE, mensaje); }
    public static ReglaNegocioException noDisponible(String mensaje, Throwable causa) {
        var error = noDisponible(mensaje);
        error.initCause(causa);
        return error;
    }

    public Motivo motivo() { return motivo; }
}

package pe.indumotos.shared.domain;

/**
 * Una regla del negocio no se cumple. Es una excepción del dominio: no conoce HTTP ni Spring.
 * El adaptador web ({@code ManejadorReglasNegocio}) traduce el motivo al código de respuesta.
 */
public class ReglaNegocioException extends RuntimeException {
    public enum Motivo { INVALIDO, PROHIBIDO, NO_ENCONTRADO, CONFLICTO }

    private final Motivo motivo;

    public ReglaNegocioException(Motivo motivo, String mensaje) {
        super(mensaje);
        this.motivo = motivo;
    }

    public static ReglaNegocioException invalido(String mensaje) { return new ReglaNegocioException(Motivo.INVALIDO, mensaje); }
    public static ReglaNegocioException prohibido(String mensaje) { return new ReglaNegocioException(Motivo.PROHIBIDO, mensaje); }
    public static ReglaNegocioException noEncontrado(String mensaje) { return new ReglaNegocioException(Motivo.NO_ENCONTRADO, mensaje); }
    public static ReglaNegocioException conflicto(String mensaje) { return new ReglaNegocioException(Motivo.CONFLICTO, mensaje); }

    public Motivo motivo() { return motivo; }
}

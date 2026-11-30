package pe.indumotos.ventas.domain;

/**
 * Qué solicitudes ve una cuenta.
 * <ul>
 *   <li>{@code soloPropias}: las que creó (vista "Mis solicitudes").</li>
 *   <li>{@code global}: todas (Administración e Inventarios, según PoliticaSedes).</li>
 *   <li>{@code atiende}: las de la tienda de su sede (quien tiene VENTA_ATENDER).</li>
 *   <li>{@code prepara}: las de motos ubicadas en su sede (quien tiene PREPARACION_ACTUALIZAR).</li>
 * </ul>
 */
public record Alcance(long cuentaId, boolean soloPropias, boolean global, boolean atiende, boolean prepara) {
    public static Alcance propias(long cuentaId) { return new Alcance(cuentaId, true, false, false, false); }
    public static Alcance equipo(long cuentaId, boolean global, boolean atiende, boolean prepara) {
        return new Alcance(cuentaId, false, global, atiende, prepara);
    }
}

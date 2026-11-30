package pe.indumotos.ventas.application.port.out;

/** Puerto de salida: permisos efectivos de una cuenta (módulo de seguridad). */
public interface PermisosPort {
    boolean permitido(String usuario, String permiso);
}

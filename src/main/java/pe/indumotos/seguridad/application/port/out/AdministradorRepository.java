package pe.indumotos.seguridad.application.port.out;

/** Puerto de salida: cuenta del administrador inicial y su recuperación de emergencia. */
public interface AdministradorRepository {
    int contarAdministradores();

    void crearAdministradorInicial(String nombreUsuario, String claveHash);

    /** Id del administrador con ese usuario, o null. */
    Long idAdministrador(String nombreUsuario);

    /** Asigna la clave, obliga a cambiarla, cierra sus sesiones y lo deja en la bitácora. */
    void restablecerDeEmergencia(long id, String claveHash);
}

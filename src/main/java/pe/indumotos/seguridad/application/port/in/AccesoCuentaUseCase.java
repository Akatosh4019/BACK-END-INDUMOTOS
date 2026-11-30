package pe.indumotos.seguridad.application.port.in;

/** Caso de uso: decidir si una cuenta que ya probó su contraseña puede abrir sesión. */
public interface AccesoCuentaUseCase {
    /**
     * Comprueba que la contraseña inicial o temporal no haya vencido y devuelve la versión de sesión de la cuenta,
     * o {@code null} si la cuenta ya no está disponible.
     */
    Long confirmarIngreso(String nombreUsuario);
}

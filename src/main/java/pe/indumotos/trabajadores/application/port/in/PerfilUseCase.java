package pe.indumotos.trabajadores.application.port.in;

import java.time.OffsetDateTime;

/** Caso de uso "Mi perfil": la persona consulta su cuenta y cambia su teléfono y su contraseña. */
public interface PerfilUseCase {
    /**
     * @param claveActualizadaEn último cambio o restablecimiento de la contraseña (bitácora); null si nunca cambió.
     * @param claveTemporalVence vencimiento de la contraseña entregada por Administración, si está pendiente de cambio.
     */
    record Perfil(String nombreCompleto, String nombreUsuario, String rolCodigo,
        String rolNombre, String estado, String tiendaNombre, String documento, String telefono, OffsetDateTime creadoEn,
        OffsetDateTime actualizadoEn, String correo, boolean debeCambiarClave,
        OffsetDateTime claveActualizadaEn, OffsetDateTime claveTemporalVence) {}

    Perfil consultar(String actor);

    /** Las acciones de seguridad personales (contraseña, sesiones) no aplican a la cuenta compartida de Vitrina. */
    boolean esCuentaCompartida(String actor);

    void cambiarClave(String actor, String claveActual, String claveNueva);

    Perfil cambiarTelefono(String actor, String telefono);

    /** Cierra la cuenta en los demás dispositivos y deja abierta la sesión actual; devuelve cuántas cerró. */
    int cerrarOtrasSesiones(String actor, String sesionActual);
}

package pe.indumotos.trabajadores.application.port.in;

/**
 * Caso de uso: autocompletar el registro de un trabajador a partir de su DNI (RENIEC vía proveedor externo).
 * No guarda nada: Administración revisa los datos y los envía con el formulario de siempre.
 */
public interface ConsultarDniUseCase {
    record Respuesta(String dni, String nombres, String apellidoPaterno, String apellidoMaterno,
                     String nombreCompleto, String usuarioSugerido, boolean yaRegistrado) {}

    Respuesta consultar(String dni);
}

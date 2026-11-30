package pe.indumotos.trabajadores.application.port.out;

/** Puerto de salida: qué documentos y usuarios ya están registrados. */
public interface RegistroUsuariosPort {
    boolean existeDocumento(String documento);

    boolean existeUsuario(String nombreUsuario);
}

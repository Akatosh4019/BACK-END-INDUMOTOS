package pe.indumotos.catalogo.application.port.in;

import java.util.List;

/** Caso de uso: combinaciones marca–modelo–color que se pueden registrar y solicitar. */
public interface CatalogoMotocicletasUseCase {
    /** Una combinación inactiva sigue ligada a sus motos, pero ya no se ofrece en nuevas solicitudes. */
    record Opcion(long id, String marca, String modelo, String color, boolean activo) {}

    List<Opcion> listar();

    Opcion agregar(String marca, String modelo, String color, String usuario);

    Opcion cambiarEstado(long id, boolean activo, String usuario);
}

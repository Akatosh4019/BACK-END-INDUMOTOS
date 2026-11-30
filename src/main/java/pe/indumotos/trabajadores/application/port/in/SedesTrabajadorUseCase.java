package pe.indumotos.trabajadores.application.port.in;

import java.util.List;

/** Caso de uso: la sede donde trabaja cada trabajador (una sola, según su rol). */
public interface SedesTrabajadorUseCase {
    record Sede(long id, String codigo, String nombre, String tipo, boolean principal) {}

    List<Sede> listar(long usuarioId);

    /** Sede de un trabajador que existe (404 si no). */
    List<Sede> consultar(long usuarioId);

    /** Cambia la sede de un trabajador activo según la regla de su rol. */
    List<Sede> cambiar(long usuarioId, List<Long> sedes, Long principalId, String actor);

    /** Reemplaza la sede de una cuenta cuyo rol ya se conoce (alta o edición del trabajador). */
    List<Sede> guardar(long usuarioId, List<Long> sedes, Long principalId, String rol, String actor);
}

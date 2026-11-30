package pe.indumotos.inventario.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase.Evento;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase.Hechos;

/** Puerto de salida: hechos que deciden el estado de una moto y los bloqueos manuales. */
public interface DisponibilidadRepository {
    /** @param patron patrón LIKE ya escapado y en mayúsculas. */
    long contarPorChasis(String patron);

    List<Long> idsPorChasis(String patron, int limite, long desde);

    Optional<Hechos> hechos(long id);

    /** Hechos de varias motos en una sola consulta (sin orden garantizado). */
    List<Hechos> hechosVarios(List<Long> ids);

    List<Evento> historial(long id);

    boolean bloquearMoto(long id);

    void registrar(long id, String estado, String motivo, String actor);
}

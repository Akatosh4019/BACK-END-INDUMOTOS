package pe.indumotos.inventario.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.application.port.in.DiferenciasUseCase.Caso;

/** Puerto de salida: casos de diferencia de datos (diferencia_datos). */
public interface DiferenciasRepository {
    record CasoPendiente(long motocicletaId, String campo) {}

    long contar(String estado, boolean todos, String actor);

    List<Caso> listar(String estado, boolean todos, String actor, int limite, long desde);

    boolean existeMoto(long motoId);

    void reportar(long motoId, String campo, String observado, String descripcion, String actor);

    Optional<CasoPendiente> bloquearPendiente(long casoId);

    void bloquearMoto(long motoId);

    void resolver(long casoId, String anterior, String corregido, String fuente, String resolucion,
            String actor);

    String rolDe(String usuario);
}

package pe.indumotos.inventario.application.port.out;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase.Cambio;
import pe.indumotos.inventario.domain.FichaAmpliada;
import pe.indumotos.inventario.domain.ReferenciaCatalogo;

/** Puerto de salida: dónde se guarda la ficha ampliada y su historial. */
public interface FichaAmpliadaRepository {

    /** Ficha guardada con su autor y fecha. */
    record Guardada(FichaAmpliada datos, String actualizadoPor, OffsetDateTime actualizadoEn) {}

    /** Si la motocicleta existe; con {@code bloquear} la reserva hasta terminar la transacción. */
    boolean existeMotocicleta(long motocicletaId, boolean bloquear);

    Optional<Guardada> buscar(long motocicletaId);

    /** Ficha técnica del modelo de la motocicleta en el catálogo (vacía si el modelo no la tiene). */
    ReferenciaCatalogo referencia(long motocicletaId);

    /** Guarda la ficha (ya con su nueva versión) y deja una copia en el historial a nombre de {@code actor}. */
    void guardar(long motocicletaId, FichaAmpliada datos, String actor);

    /** Hasta {@code limite} guardados, del más reciente al más antiguo. */
    List<Cambio> historial(long motocicletaId, int limite);
}

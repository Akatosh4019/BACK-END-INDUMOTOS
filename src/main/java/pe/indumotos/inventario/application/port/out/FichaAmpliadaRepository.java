package pe.indumotos.inventario.application.port.out;

import java.util.Optional;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase.Ficha;
import pe.indumotos.inventario.domain.FichaAmpliada;

/** Puerto de salida: dónde se guarda la ficha ampliada y su historial. */
public interface FichaAmpliadaRepository {

    /** Si la motocicleta existe; con {@code bloquear} la reserva hasta terminar la transacción. */
    boolean existeMotocicleta(long motocicletaId, boolean bloquear);

    Optional<Ficha> buscar(long motocicletaId);

    /** Guarda la ficha (ya con su nueva versión) y deja una copia en el historial a nombre de {@code actor}. */
    void guardar(long motocicletaId, FichaAmpliada datos, String actor);
}

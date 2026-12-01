package pe.indumotos.inventario.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase.Contenido;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase.Foto;

/** Puerto de salida: dónde se guardan las fotografías de cada motocicleta. */
public interface FotosMotocicletaRepository {

    /** Si la motocicleta existe; con {@code bloquear} la reserva hasta terminar la transacción. */
    boolean existeMotocicleta(long motocicletaId, boolean bloquear);

    /** Fotos vigentes, de la más antigua a la más reciente. */
    List<Foto> listar(long motocicletaId);

    Optional<Contenido> contenido(long motocicletaId, long fotoId);

    boolean existeHuella(long motocicletaId, String sha256);

    void guardar(long motocicletaId, String mime, byte[] bytes, String sha256, String actor);

    /** Marca la foto como quitada; false si no existe o ya estaba quitada. */
    boolean quitar(long motocicletaId, long fotoId, String actor);
}

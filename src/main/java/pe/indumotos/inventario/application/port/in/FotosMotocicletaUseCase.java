package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: fotografías propias de cada motocicleta (web y móvil). */
public interface FotosMotocicletaUseCase {

    /** Foto vigente de la moto, sin su contenido. */
    record Foto(long id, String mime, long tamano, OffsetDateTime fecha, String autor) {}

    record Contenido(String mime, byte[] bytes) {}

    List<Foto> listar(long motocicletaId);

    Contenido contenido(long motocicletaId, long fotoId);

    /** Adjunta una foto (hasta 3 por moto, sin repetir la misma imagen). */
    void agregar(long motocicletaId, String mime, byte[] bytes, String actor);

    /** Quita la foto de la ficha; queda registrado quién y cuándo. */
    void quitar(long motocicletaId, long fotoId, String actor);
}

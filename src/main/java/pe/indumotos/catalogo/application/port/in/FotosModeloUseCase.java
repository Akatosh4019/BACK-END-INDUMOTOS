package pe.indumotos.catalogo.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso: galería de fotos de un modelo, opcionalmente asociadas a un color. */
public interface FotosModeloUseCase {
    record Foto(long id, String color, int orden, String mime, long tamano, OffsetDateTime subidoEn) {}
    record Contenido(String mime, byte[] bytes) {}

    List<Foto> listar(long idModelo);

    Contenido contenido(long idModelo, long idFoto);

    Foto agregar(long idModelo, String color, String mime, byte[] contenido, String actor);

    void eliminar(long idModelo, long idFoto);

    /** Recibe los ids en el orden deseado; deben ser exactamente las fotos del modelo. */
    List<Foto> reordenar(long idModelo, List<Long> ids);
}

package pe.indumotos.catalogo.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase.Contenido;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase.Foto;

/** Puerto de salida: fotos de la galería de un modelo. */
public interface FotosModeloRepository {
    record MarcaModelo(String marca, String modelo) {}

    List<Foto> listar(long idModelo);

    Optional<Contenido> contenido(long idModelo, long idFoto);

    Optional<MarcaModelo> bloquearModelo(long idModelo);

    boolean colorDelModelo(String marca, String modelo, String color);

    int contar(long idModelo);

    Long agregar(long idModelo, String color, String mime, byte[] contenido, String actor);

    int eliminar(long idModelo, long idFoto);

    void ordenar(long idModelo, long idFoto, int orden);
}

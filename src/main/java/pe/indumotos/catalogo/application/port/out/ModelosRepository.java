package pe.indumotos.catalogo.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Color;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Imagen;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Modelo;
import pe.indumotos.catalogo.domain.FichaTecnica;

/** Puerto de salida: modelos del catálogo (catalogo_modelo) y sus colores. */
public interface ModelosRepository {
    record Cabecera(long id, String marca, String modelo, String descripcion, boolean activo,
        boolean tienePortada, String tipoNombre, FichaTecnica ficha) {}

    List<Modelo> listar();

    Optional<Cabecera> cabecera(long id);

    List<Color> colores(String marca, String modelo);

    Optional<Imagen> portada(long id);

    /** @return filas actualizadas (0 si el modelo no existe). */
    int actualizar(long id, String descripcion, boolean activo, boolean quitarImagen, String mime, byte[] contenido);

    boolean tipoActivo(long idTipo);

    int actualizarFicha(long id, FichaTecnica ficha);

    int actualizarColor(long id, String color, String colorHex);
}

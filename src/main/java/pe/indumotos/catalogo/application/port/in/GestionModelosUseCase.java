package pe.indumotos.catalogo.application.port.in;

import java.util.List;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase.Foto;
import pe.indumotos.catalogo.domain.FichaTecnica;

/** Caso de uso: modelos del catálogo con su ficha técnica, colores, portada y fotos. */
public interface GestionModelosUseCase {
    record Color(long id, String nombre, String colorHex, boolean activo) {}
    record Detalle(long id, String marca, String modelo, String descripcion, boolean activo,
        boolean tienePortada, String tipoNombre, FichaTecnica ficha, List<Color> colores, List<Foto> fotos) {}
    record Modelo(long id, String marca, String modelo, String descripcion,
        boolean activo, boolean tieneImagen, String[] colores, String motorizacion, Long idTipo,
        String tipoNombre, boolean destacado, int fotos) {}
    record Imagen(String mime, byte[] contenido) {}
    /** Portada nueva subida con el formulario: tipo, tamaño declarado y bytes. */
    record ImagenNueva(String mime, long tamano, byte[] contenido) {}

    List<Modelo> listar();

    Detalle detalle(long id);

    Imagen portada(long id);

    /** Descripción, estado y portada (reemplazarla, quitarla o dejarla). */
    Modelo actualizar(long id, String descripcion, boolean activo, boolean quitarImagen, ImagenNueva imagen, String actor);

    Detalle actualizarFicha(long id, FichaTecnica ficha, String actor);

    /** Guarda la muestra de color (#RRGGBB) de un color existente del modelo; vacío la quita. */
    Detalle actualizarColor(long id, String color, String colorHex);
}

package pe.indumotos.llegadas.application.port.in;

import java.util.List;
import pe.indumotos.llegadas.domain.Llegada;

/** Caso de uso: registrar una llegada con las fotos de su guía y consultar esas fotos. */
public interface RegistrarGuiaLlegadaUseCase {
    int MAX_IMAGENES = 3;
    int MAX_BYTES = 5 * 1024 * 1024;

    record ImagenNueva(String nombreArchivo, String tipoMime, byte[] contenido) {}
    record Imagen(long id, long llegadaId, int orden, String nombreArchivo, String tipoMime,
            byte[] contenido) {}
    record Resumen(long id, int orden, String nombreArchivo, String tipoMime, int tamano) {}

    Llegada registrar(String numeroGuia, String receptor, int declarada, int recibida,
            String observacion,
                      List<ImagenNueva> archivos);

    List<Resumen> listar(long llegadaId);

    Imagen consultar(long llegadaId, long imagenId);
}

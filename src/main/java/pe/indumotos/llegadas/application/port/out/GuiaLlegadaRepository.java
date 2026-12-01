package pe.indumotos.llegadas.application.port.out;

import java.util.List;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase.Imagen;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase.Resumen;

/** Puerto de salida: fotos de la guía de una llegada. */
public interface GuiaLlegadaRepository {
    void guardar(long llegadaId, int orden, String nombreArchivo, String tipoMime,
            byte[] contenido);

    List<Resumen> listar(long llegadaId);

    /** Foto de la guía; no encontrada si no pertenece a la llegada. */
    Imagen buscar(long llegadaId, long imagenId);
}

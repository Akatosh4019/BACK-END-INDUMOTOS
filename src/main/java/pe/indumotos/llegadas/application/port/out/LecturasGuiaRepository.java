package pe.indumotos.llegadas.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.llegadas.application.port.in.ExtraerBorradoresGuiaUseCase.Sugerencia;

/** Puerto de salida: lecturas OCR ya hechas de una guía (se leen una sola vez). */
public interface LecturasGuiaRepository {
    Optional<Integer> fotosAnalizadas(long llegadaId);

    List<Sugerencia> sugerencias(long llegadaId);

    void guardar(long llegadaId, int fotosAnalizadas, List<Sugerencia> sugerencias);
}

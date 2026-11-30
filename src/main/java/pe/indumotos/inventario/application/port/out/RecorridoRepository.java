package pe.indumotos.inventario.application.port.out;

import java.util.List;
import java.util.Optional;
import pe.indumotos.inventario.application.port.in.RecorridoMotocicletaUseCase.EnCamino;
import pe.indumotos.inventario.application.port.in.RecorridoMotocicletaUseCase.Evento;
import pe.indumotos.inventario.application.port.in.RecorridoMotocicletaUseCase.Moto;

/** Puerto de salida: hechos registrados de una moto en todos los módulos (solo lectura). */
public interface RecorridoRepository {
    Optional<Moto> moto(long id);

    /** Todos los eventos de la moto, sin ordenar. */
    List<Evento> eventos(long id);

    String ubicacionActual(long id);

    Optional<EnCamino> enCamino(long id);
}

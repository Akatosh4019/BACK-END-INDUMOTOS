package pe.indumotos.inventario.application.port.out;

import pe.indumotos.inventario.application.port.in.ConsultarHistorialMotocicletaUseCase.Unidad;
import pe.indumotos.inventario.application.port.in.ConsultarHistorialMotocicletaUseCase.Pagina;

import java.time.OffsetDateTime;

/** Consulta de hechos registrados; no altera el inventario ni reconstruye hechos sin auditoría. */
public interface HistorialMotocicletaRepository {
    Unidad buscarUnidad(long id);
    Pagina consultar(Unidad unidad, OffsetDateTime desde, OffsetDateTime hastaExclusiva,
        int pagina, int tamano);
}

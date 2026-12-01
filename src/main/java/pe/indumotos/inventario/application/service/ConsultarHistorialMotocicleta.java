package pe.indumotos.inventario.application.service;

import pe.indumotos.inventario.application.port.in.ConsultarHistorialMotocicletaUseCase;
import java.time.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import pe.indumotos.inventario.application.port.out.HistorialMotocicletaRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

@Service
public class ConsultarHistorialMotocicleta implements ConsultarHistorialMotocicletaUseCase {
    private static final ZoneId PERU = ZoneId.of("America/Lima");
    private final HistorialMotocicletaRepository repository;

    public ConsultarHistorialMotocicleta(HistorialMotocicletaRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    @Override
    public ConsultarHistorialMotocicletaUseCase.Pagina consultar(long id, LocalDate desde,
            LocalDate hasta, int pagina, int tamano) {
        if (id <= 0 || pagina < 0 || tamano < 1 || tamano > 100
                || (long) pagina * tamano > Integer.MAX_VALUE)
            throw ReglaNegocioException.invalido("Identificador o paginación no válidos.");
        if ((desde != null && (desde.getYear() < 1 || desde.getYear() > 9998))
                || (hasta != null && (hasta.getYear() < 1 || hasta.getYear() > 9998))
                || (desde != null && hasta != null && desde.isAfter(hasta)))
            throw ReglaNegocioException.invalido("Revisa el intervalo de fechas.");
        var unidad = repository.buscarUnidad(id);
        if (unidad == null) throw ReglaNegocioException.noEncontrado("Motocicleta no encontrada.");
        return repository.consultar(
                unidad,
                desde == null ? null : desde.atStartOfDay(PERU).toOffsetDateTime(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay(PERU).toOffsetDateTime(),
                pagina,
                tamano);
    }
}

package pe.indumotos.llegadas.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.llegadas.domain.Llegada;

/** Caso de uso: detalle de una llegada con sus fichas registradas y quién confirmó el registro. */
public interface ConsultarDetalleLlegadaUseCase {
    record Detalle(Llegada llegada, List<Motocicleta> fichas, int cantidadFichas,
            int diferenciaInformativa,
        String confirmadoPor, OffsetDateTime confirmadoEn) {}

    Detalle consultar(long llegadaId);
}

package pe.indumotos.inventario.application.service;

import java.util.ArrayList;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import pe.indumotos.inventario.application.port.in.RecorridoMotocicletaUseCase;
import pe.indumotos.inventario.application.port.out.RecorridoRepository;
import pe.indumotos.shared.domain.ReglaNegocioException;

/**
 * Reúne en una sola línea de tiempo todo lo que le pasó a una moto: llegada, registro,
 * ubicaciones, asignaciones, salidas, recepciones, cambios de disponibilidad y venta.
 * Solo lee; no cambia ninguna regla del sistema.
 */
@Service
public class RecorridoMotocicleta implements RecorridoMotocicletaUseCase {
    private final RecorridoRepository recorridos;

    public RecorridoMotocicleta(RecorridoRepository recorridos) { this.recorridos = recorridos; }

    @Override
    public Recorrido consultar(long id) {
        var moto = recorridos.moto(id)
                .orElseThrow(() -> ReglaNegocioException.noEncontrado("Motocicleta no encontrada"));
        var eventos = new ArrayList<>(recorridos.eventos(id));
        eventos.sort(Comparator.comparing(
                Evento::fecha, Comparator.nullsFirst(Comparator.naturalOrder())));
        boolean vendida = eventos.stream().anyMatch(e -> "VENTA".equals(e.tipo()));
        return new Recorrido(
                moto,
                recorridos.ubicacionActual(id),
                recorridos.enCamino(id).orElse(null),
                vendida,
                eventos);
    }
}

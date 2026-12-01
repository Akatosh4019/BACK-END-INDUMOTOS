package pe.indumotos.llegadas.application.service;

import java.util.List;
import org.springframework.stereotype.Service;
import pe.indumotos.inventario.application.port.out.MotocicletaRepository;
import pe.indumotos.inventario.domain.Motocicleta;
import pe.indumotos.llegadas.application.port.in.ConsultarDetalleLlegadaUseCase;
import pe.indumotos.llegadas.application.port.out.LlegadaRepository;
import pe.indumotos.llegadas.domain.Llegada;

@Service
public class ConsultarDetalleLlegada implements ConsultarDetalleLlegadaUseCase {
    private final LlegadaRepository llegadas;
    private final MotocicletaRepository motocicletas;

    public ConsultarDetalleLlegada(LlegadaRepository llegadas, MotocicletaRepository motocicletas) {
        this.llegadas = llegadas;
        this.motocicletas = motocicletas;
    }

    @Override
    public Detalle consultar(long llegadaId) {
        Llegada llegada = llegadas.buscarPorId(llegadaId);
        List<Motocicleta> fichas = motocicletas.listarPorLlegada(llegadaId);
        var confirmacion = llegadas.confirmacion(llegadaId);
        return new Detalle(
                llegada,
                fichas,
                fichas.size(),
                llegada.cantidadRecibida() - fichas.size(),
                confirmacion.map(LlegadaRepository.Confirmacion::usuario).orElse(null),
                confirmacion.map(LlegadaRepository.Confirmacion::fecha).orElse(null));
    }
}

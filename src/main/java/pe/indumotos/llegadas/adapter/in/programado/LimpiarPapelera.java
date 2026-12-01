package pe.indumotos.llegadas.adapter.in.programado;

import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LimpiarPapelera {
    private final CorregirLlegadaUseCase correcciones;

    public LimpiarPapelera(CorregirLlegadaUseCase correcciones) {
        this.correcciones = correcciones;
    }

    @Scheduled(cron = "0 15 2 * * *", zone = "America/Lima")
    public void ejecutar() { correcciones.purgarVencidas(); }
}

package pe.indumotos.llegadas.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.llegadas.application.port.in.ConsultarDetalleLlegadaUseCase;

@RestController
@RequestMapping("/api/v1/llegadas")
public class LlegadaDetalleController {
    private final ConsultarDetalleLlegadaUseCase detalle;

    public LlegadaDetalleController(ConsultarDetalleLlegadaUseCase detalle) {
        this.detalle = detalle;
    }

    @GetMapping("/{id}/detalle")
    public ConsultarDetalleLlegadaUseCase.Detalle consultar(@PathVariable long id) {
        return detalle.consultar(id);
    }

}

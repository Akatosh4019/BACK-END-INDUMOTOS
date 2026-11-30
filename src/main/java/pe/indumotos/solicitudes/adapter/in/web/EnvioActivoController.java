package pe.indumotos.solicitudes.adapter.in.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.solicitudes.application.port.in.GestionarEnviosUseCase;

@RestController
@RequestMapping("/api/v1/motocicletas/{id}/envio-activo")
public class EnvioActivoController {
    private final GestionarEnviosUseCase envios;
    public EnvioActivoController(GestionarEnviosUseCase envios) { this.envios = envios; }
    @GetMapping
    public GestionarEnviosUseCase.Envio consultar(@PathVariable long id) { return envios.activoDeMotocicleta(id); }
}

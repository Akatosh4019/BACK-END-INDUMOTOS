package pe.indumotos.solicitudes.adapter.in.web;

import pe.indumotos.solicitudes.application.port.in.GestionarSeguimientoUseCase;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.solicitudes.application.port.in.AnularSolicitudUseCase;

@RestController
@RequestMapping("/api/v1/solicitudes/{id}/anulacion")
public class AnulacionController {
    private final AnularSolicitudUseCase servicio;
    public AnulacionController(AnularSolicitudUseCase servicio) { this.servicio=servicio; }
    public record Peticion(String motivo) {}

    @PostMapping
    public GestionarSeguimientoUseCase.Evento anular(@PathVariable long id,@RequestBody Peticion datos,
        Authentication usuario) {
        return servicio.anular(id,datos.motivo(),usuario.getName());
    }
}

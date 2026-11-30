package pe.indumotos.trabajadores.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase;
import pe.indumotos.trabajadores.application.port.in.SedesTrabajadorUseCase.Sede;

/** Sedes donde trabaja cada trabajador: consultar (USUARIOS_CONSULTAR) y cambiar (USUARIOS_CREAR). */
@RestController
@RequestMapping("/api/v1/usuarios/{id}/sedes")
public class SedeTrabajadorController {
    public record CambioSedes(@Size(max = 10) List<Long> sedes, Long principalId) {}

    private final SedesTrabajadorUseCase sedes;

    public SedeTrabajadorController(SedesTrabajadorUseCase sedes) { this.sedes = sedes; }

    @GetMapping
    public List<Sede> consultar(@PathVariable long id) {
        return sedes.consultar(id);
    }

    @PutMapping
    public List<Sede> cambiar(@PathVariable long id, @Valid @RequestBody CambioSedes cambio, Authentication actor) {
        return sedes.cambiar(id, cambio.sedes(), cambio.principalId(), actor.getName());
    }
}

package pe.indumotos.seguridad.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.seguridad.application.port.in.PermisosUseCase;

@RestController
@RequestMapping("/api/v1/usuarios/{usuarioId}")
public class PermisoController {
    private final PermisosUseCase permisos;

    public PermisoController(PermisosUseCase permisos) {
        this.permisos = permisos;
    }

    public record CambioRol(@NotBlank String rolCodigo) {}
    public record CambioExcepcion(@NotBlank String decision) {}

    @GetMapping("/permisos")
    public PermisosUseCase.Accesos consultar(@PathVariable long usuarioId) {
        return permisos.consultar(usuarioId);
    }

    @PutMapping("/rol")
    public PermisosUseCase.Accesos cambiarRol(@PathVariable long usuarioId,
        @Valid @RequestBody CambioRol request, Authentication actor) {
        return permisos.cambiarRol(usuarioId, request.rolCodigo(), actor.getName());
    }

    @PutMapping("/permisos/{codigo}")
    public PermisosUseCase.Accesos guardarExcepcion(@PathVariable long usuarioId,
        @PathVariable String codigo, @Valid @RequestBody CambioExcepcion request, Authentication actor) {
        return permisos.guardarExcepcion(usuarioId, codigo, request.decision(), actor.getName());
    }

    @DeleteMapping("/permisos/{codigo}")
    public PermisosUseCase.Accesos retirarExcepcion(@PathVariable long usuarioId,
        @PathVariable String codigo, Authentication actor) {
        return permisos.retirarExcepcion(usuarioId, codigo, actor.getName());
    }
}

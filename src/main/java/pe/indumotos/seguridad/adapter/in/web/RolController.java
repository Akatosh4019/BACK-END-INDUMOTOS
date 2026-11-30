package pe.indumotos.seguridad.adapter.in.web;

import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase.Detalle;
import pe.indumotos.seguridad.application.port.in.GestionarRolesUseCase.Rol;

@RestController
@RequestMapping("/api/v1/roles")
public class RolController {
    public record CambioPermisos(List<String> codigos) {}
    public record DatosRol(String codigo, String nombre, String descripcion) {}
    public record EditarRol(String nombre, String descripcion, String estado) {}

    private final GestionarRolesUseCase roles;

    public RolController(GestionarRolesUseCase roles) { this.roles = roles; }

    @GetMapping
    public List<Rol> listar(Authentication actor) {
        return roles.listar(nombre(actor));
    }

    @PostMapping
    public Rol crear(@RequestBody DatosRol datos, Authentication actor) {
        return datos == null ? roles.crear(null, null, null, nombre(actor))
            : roles.crear(datos.codigo(), datos.nombre(), datos.descripcion(), nombre(actor));
    }

    @PutMapping("/{codigo}")
    public Rol editar(@PathVariable String codigo, @RequestBody EditarRol datos, Authentication actor) {
        return datos == null ? roles.editar(codigo, null, null, null, nombre(actor))
            : roles.editar(codigo, datos.nombre(), datos.descripcion(), datos.estado(), nombre(actor));
    }

    @DeleteMapping("/{codigo}")
    public ResponseEntity<Void> eliminar(@PathVariable String codigo, Authentication actor) {
        roles.eliminar(codigo, nombre(actor));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{codigo}")
    public Detalle consultar(@PathVariable String codigo, Authentication actor) {
        return roles.consultar(codigo, nombre(actor));
    }

    @PutMapping("/{codigo}/permisos")
    public Detalle actualizar(@PathVariable String codigo, @RequestBody CambioPermisos cambio, Authentication actor) {
        return roles.actualizarPermisos(codigo, cambio == null ? null : cambio.codigos(), nombre(actor));
    }

    private static String nombre(Authentication actor) {
        return actor == null ? null : actor.getName();
    }
}

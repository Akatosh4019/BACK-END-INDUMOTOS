package pe.indumotos.presentation.trabajadores;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.trabajadores.RestablecerClave;

/** Restablecer la contraseña de un trabajador (solo Administración, permiso USUARIOS_CREAR). */
@RestController
public class ClaveTrabajadorController {
    public record Restablecimiento(String claveTemporal) {}

    private final RestablecerClave restablecer;

    public ClaveTrabajadorController(RestablecerClave restablecer) { this.restablecer = restablecer; }

    @PutMapping("/api/v1/usuarios/{id}/clave")
    public ResponseEntity<Void> restablecer(@PathVariable long id, @RequestBody Restablecimiento cuerpo, Authentication actor) {
        restablecer.ejecutar(actor.getName(), id, cuerpo.claveTemporal());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("error", ex.getReason()));
    }
}

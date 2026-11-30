package pe.indumotos.seguridad.adapter.in.web;

import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.seguridad.application.port.in.RecuperacionAccesoUseCase;

/**
 * Recuperación de acceso con aprobación de Administración (sin correo).
 * Pública (sin sesión): /api/v1/auth/recuperacion/solicitar.
 * Administración (USUARIOS_CREAR): /api/v1/solicitudes-acceso para ver, aprobar o rechazar.
 */
@RestController
public class RecuperacionController {
    /** Mismo mensaje exista o no la cuenta, para no revelar quién está registrado. */
    static final String MENSAJE_SOLICITUD = "Si tu usuario y tu documento son correctos, tu solicitud llegó a Administración. "
        + "Cuando la aprueben, te entregarán una contraseña temporal en persona.";

    public record Solicitud(@NotBlank @Size(max = 160) String usuario, @Size(max = 20) String documento) {}
    public record Rechazo(@Size(max = 300) String motivo) {}

    private final RecuperacionAccesoUseCase recuperacion;

    public RecuperacionController(RecuperacionAccesoUseCase recuperacion) { this.recuperacion = recuperacion; }

    @PostMapping("/api/v1/auth/recuperacion/solicitar")
    public ResponseEntity<Map<String, String>> solicitar(@Valid @RequestBody Solicitud s, HttpServletRequest http) {
        recuperacion.solicitar(s.usuario(), s.documento(), AuthController.ipCliente(http));
        return ResponseEntity.accepted().body(Map.of("mensaje", MENSAJE_SOLICITUD));
    }

    @GetMapping("/api/v1/solicitudes-acceso")
    public List<RecuperacionAccesoUseCase.Pendiente> pendientes() { return recuperacion.pendientes(); }

    @PostMapping("/api/v1/solicitudes-acceso/{id}/aprobar")
    public RecuperacionAccesoUseCase.Aprobacion aprobar(@PathVariable long id, Authentication actor) {
        return recuperacion.aprobar(id, actor.getName());
    }

    @PostMapping("/api/v1/solicitudes-acceso/{id}/rechazar")
    public ResponseEntity<Void> rechazar(@PathVariable long id, @Valid @RequestBody(required = false) Rechazo r,
                                         Authentication actor) {
        recuperacion.rechazar(id, actor.getName(), r == null ? null : r.motivo());
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(RecuperacionAccesoUseCase.DemasiadasSolicitudes.class)
    public ResponseEntity<Map<String, String>> demasiadas() {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .body(Map.of("error", "Hiciste varias solicitudes seguidas. Espera una hora o pide ayuda a Administración."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode())
            .body(Map.of("error", e.getReason() == null ? "No se pudo completar la operación." : e.getReason()));
    }

    @ExceptionHandler(org.springframework.web.bind.MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> invalido() {
        return ResponseEntity.badRequest().body(Map.of("error", "Revisa los datos ingresados."));
    }
}

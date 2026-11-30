package pe.indumotos.trabajadores.adapter.in.web;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.trabajadores.application.service.PerfilService;
import pe.indumotos.seguridad.adapter.out.persistence.SesionRenovableRepository;

@RestController
@RequestMapping("/api/v1/auth/perfil")
public class PerfilController {
    private final PerfilService perfiles;
    private final SesionRenovableRepository sesiones;

    public PerfilController(PerfilService perfiles, SesionRenovableRepository sesiones) {
        this.perfiles = perfiles;
        this.sesiones = sesiones;
    }

    /** El largo y la composición los valida PoliticaClave, con un mensaje claro. */
    public record CambiarClave(@NotBlank String claveActual, @NotBlank String claveNueva) {}
    /** Ya no exige la contraseña; si un cliente anterior la envía, se ignora. */
    public record CambiarTelefono(@Size(max = 30) String telefono) {}

    @GetMapping
    public PerfilService.Perfil consultar(Authentication actor) {
        return perfiles.consultar(actor.getName());
    }

    @PutMapping("/clave")
    public ResponseEntity<Void> cambiarClave(@Valid @RequestBody CambiarClave cambio,
        Authentication actor) {
        perfiles.cambiarClave(actor.getName(), cambio.claveActual(), cambio.claveNueva());
        return ResponseEntity.noContent().build();
    }

    /** Cierra la cuenta en los demás dispositivos y deja abierta la sesión actual. */
    @PostMapping("/cerrar-otras-sesiones")
    public Map<String, Integer> cerrarOtrasSesiones(JwtAuthenticationToken actor) {
        if (perfiles.esCuentaCompartida(actor.getName()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Las sesiones de una cuenta compartida las gestiona Administración");
        String sid = actor.getToken().getClaimAsString("sid");
        int cerradas = sesiones.revocarOtras(actor.getName(), sid == null ? null : UUID.fromString(sid), Instant.now());
        return Map.of("cerradas", cerradas);
    }

    @PutMapping("/telefono")
    public PerfilService.Perfil cambiarTelefono(@Valid @RequestBody CambiarTelefono cambio,
        Authentication actor) {
        return perfiles.cambiarTelefono(actor.getName(), cambio.telefono());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
            .body(Map.of("error", ex.getReason() == null ? "Solicitud inválida" : ex.getReason()));
    }

    /** Demasiados intentos con la contraseña actual: mismo bloqueo temporal que el inicio de sesión. */
    @ExceptionHandler(pe.indumotos.shared.security.IntentosLogin.Bloqueado.class)
    public ResponseEntity<Map<String, String>> demasiadosIntentos(pe.indumotos.shared.security.IntentosLogin.Bloqueado e) {
        long minutos = Math.max(1, (e.segundos() + 59) / 60);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(Map.of("error",
            "Demasiados intentos con tu contraseña actual. Espera " + minutos + (minutos == 1 ? " minuto." : " minutos.")));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> datosInvalidos() {
        return ResponseEntity.badRequest().body(Map.of("error", "Revisa los datos ingresados"));
    }
}

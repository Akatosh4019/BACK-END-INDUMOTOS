package pe.indumotos.trabajadores.adapter.in.web;

import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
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
import pe.indumotos.trabajadores.application.port.in.PerfilUseCase;

@RestController
@RequestMapping("/api/v1/auth/perfil")
public class PerfilController {
    private final PerfilUseCase perfiles;

    public PerfilController(PerfilUseCase perfiles) {
        this.perfiles = perfiles;
    }

    /** El largo y la composición los valida PoliticaClave, con un mensaje claro. */
    public record CambiarClave(@NotBlank String claveActual, @NotBlank String claveNueva) {}
    /** Ya no exige la contraseña; si un cliente anterior la envía, se ignora. */
    public record CambiarTelefono(@Size(max = 30) String telefono) {}

    @GetMapping
    public PerfilUseCase.Perfil consultar(Authentication actor) {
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
        int cerradas = perfiles.cerrarOtrasSesiones(actor.getName(), actor.getToken().getClaimAsString("sid"));
        return Map.of("cerradas", cerradas);
    }

    @PutMapping("/telefono")
    public PerfilUseCase.Perfil cambiarTelefono(@Valid @RequestBody CambiarTelefono cambio,
        Authentication actor) {
        return perfiles.cambiarTelefono(actor.getName(), cambio.telefono());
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

package pe.indumotos.trabajadores.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.CambioDatos;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.FichaTrabajador;

@RestController
@RequestMapping("/api/v1/usuarios/{id}/datos")
public class TrabajadorController {
    public record Cambio(@NotBlank @Size(max=180) String nombreCompleto,
        @NotBlank @Size(min=3,max=80) @Pattern(regexp="[A-Za-z0-9._-]+") String nombreUsuario,
        @Pattern(regexp="|[A-Za-z0-9-]{5,20}") String documento,
        @Pattern(regexp="|[+0-9 -]{6,30}") String telefono,
        @Size(max=12) String tipoDocumento,
        @Size(max=160) String correo) {}

    private final RegistroTrabajadoresUseCase trabajadores;

    public TrabajadorController(RegistroTrabajadoresUseCase trabajadores) { this.trabajadores = trabajadores; }

    @GetMapping
    public FichaTrabajador consultar(@PathVariable long id) {
        return trabajadores.ficha(id);
    }

    @PutMapping
    public FichaTrabajador actualizar(@PathVariable long id, @Valid @RequestBody Cambio c, Authentication actor) {
        return trabajadores.actualizarDatos(id, new CambioDatos(c.nombreCompleto(), c.nombreUsuario(), c.tipoDocumento(),
            c.documento(), c.telefono(), c.correo()), actor.getName());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String,String>> invalido() {
        return ResponseEntity.badRequest().body(Map.of("error","Revisa los datos del trabajador"));
    }
}

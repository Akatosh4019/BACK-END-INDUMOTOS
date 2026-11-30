package pe.indumotos.trabajadores.adapter.in.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.EventoClave;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.NuevoTrabajador;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.PaginaUsuarios;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.RolAsignable;
import pe.indumotos.trabajadores.application.port.in.RegistroTrabajadoresUseCase.UsuarioCreado;

@RestController
@RequestMapping("/api/v1/usuarios")
public class UsuarioController {
    private final RegistroTrabajadoresUseCase trabajadores;

    public UsuarioController(RegistroTrabajadoresUseCase trabajadores) { this.trabajadores = trabajadores; }

    public record CrearUsuario(@NotBlank @Size(max=180) String nombreCompleto,
        @NotBlank @Size(min=3, max=80) @Pattern(regexp="[A-Za-z0-9._-]+") String nombreUsuario,
        @NotBlank @Size(min=12, max=100) String clave,
        @NotBlank @Size(max=50) @Pattern(regexp="[A-Za-z_]+") String rolCodigo,
        Long tiendaId,
        @Pattern(regexp="|[A-Za-z0-9-]{5,20}") String documento,
        @Pattern(regexp="|[+0-9 -]{6,30}") String telefono,
        @Size(max=12) String tipoDocumento,
        @Size(max=160) String correo,
        @Size(max=10) List<Long> sedes,
        Long sedePrincipalId) {
        /** Constructor anterior (sin tipo de documento, correo ni sedes), usado por pruebas y clientes existentes. */
        public CrearUsuario(String nombreCompleto, String nombreUsuario, String clave, String rolCodigo,
                            Long tiendaId, String documento, String telefono) {
            this(nombreCompleto, nombreUsuario, clave, rolCodigo, tiendaId, documento, telefono, null, null, null, null);
        }
    }
    /** Contraseña temporal que Administración entrega al trabajador; deberá cambiarla al ingresar. */
    public record RestablecerClave(@NotBlank String clave) {} // largo y composición: PoliticaClave

    @GetMapping("/disponibilidad")
    public RegistroTrabajadoresUseCase.Disponibilidad disponibilidad(@RequestParam String nombreUsuario) {
        return trabajadores.disponibilidad(nombreUsuario);
    }

    @GetMapping("/roles")
    public List<RolAsignable> rolesAsignables() {
        return trabajadores.rolesAsignables();
    }

    @GetMapping
    public PaginaUsuarios listar(@RequestParam(defaultValue = "") String buscar,
        @RequestParam(defaultValue = "") String rol,
        @RequestParam(defaultValue = "") String estado,
        @RequestParam(defaultValue = "0") long sede,
        @RequestParam(defaultValue = "0") int pagina,
        @RequestParam(defaultValue = "10") int tamano) {
        return trabajadores.listar(buscar, rol, estado, sede, pagina, tamano);
    }

    @PostMapping
    public ResponseEntity<UsuarioCreado> crear(@Valid @RequestBody CrearUsuario r, Authentication actor) {
        var creado = trabajadores.crear(new NuevoTrabajador(r.nombreCompleto(), r.nombreUsuario(), r.clave(), r.rolCodigo(),
            r.tiendaId(), r.documento(), r.telefono(), r.tipoDocumento(), r.correo(), r.sedes(), r.sedePrincipalId()),
            actor.getName());
        return ResponseEntity.created(URI.create("/api/v1/usuarios/" + creado.id())).body(creado);
    }

    /** Administración asigna una contraseña temporal cuando el trabajador la olvidó. */
    @PutMapping("/{id}/clave")
    public ResponseEntity<Void> restablecerClave(@PathVariable long id, @Valid @RequestBody RestablecerClave request,
                                                 Authentication actor) {
        trabajadores.restablecerClave(id, request.clave(), actor.getName());
        return ResponseEntity.noContent().build();
    }

    /** Historial de cambios de contraseña de un trabajador (los 10 más recientes) para la ficha. */
    @GetMapping("/{id}/clave/historial")
    public List<EventoClave> historialClave(@PathVariable long id) {
        return trabajadores.historialClave(id);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> datosInvalidos(MethodArgumentNotValidException ex) {
        List<String> campos = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> error.getField()).distinct().sorted().toList();
        return ResponseEntity.badRequest().body(Map.of("error", "Datos inválidos para crear la cuenta", "campos", campos));
    }
}

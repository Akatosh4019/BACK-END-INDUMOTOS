package pe.indumotos.trabajadores.adapter.in.web;

import java.util.List;
import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.trabajadores.application.service.SedesTrabajador;

/** Sedes donde trabaja cada trabajador: consultar (USUARIOS_CONSULTAR) y cambiar (USUARIOS_CREAR). */
@RestController
@RequestMapping("/api/v1/usuarios/{id}/sedes")
public class SedeTrabajadorController {
    public record CambioSedes(@Size(max = 10) List<Long> sedes, Long principalId) {}

    private final SedesTrabajador sedes;
    private final JdbcTemplate jdbc;

    public SedeTrabajadorController(SedesTrabajador sedes, JdbcTemplate jdbc) {
        this.sedes = sedes;
        this.jdbc = jdbc;
    }

    @GetMapping
    public List<SedesTrabajador.Sede> consultar(@PathVariable long id) {
        existe(id);
        return sedes.listar(id);
    }

    @PutMapping
    @Transactional
    public List<SedesTrabajador.Sede> cambiar(@PathVariable long id, @Valid @RequestBody CambioSedes cambio,
                                              Authentication actor) {
        String rol = jdbc.query("SELECT r.codigo FROM usuario u JOIN rol r ON r.id_rol=u.id_rol " +
            "WHERE u.id_usuario=? AND u.estado='ACTIVO' FOR UPDATE OF u",
            rs -> rs.next() ? rs.getString(1) : null, id);
        if (rol == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabajador no encontrado o inactivo");
        return sedes.guardar(id, cambio.sedes(), cambio.principalId(), rol, actor.getName());
    }

    private void existe(long id) {
        if (!Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM usuario WHERE id_usuario=?)",
            Boolean.class, id)))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Trabajador no encontrado");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode())
            .body(Map.of("error", ex.getReason() == null ? "Solicitud inválida" : ex.getReason()));
    }
}

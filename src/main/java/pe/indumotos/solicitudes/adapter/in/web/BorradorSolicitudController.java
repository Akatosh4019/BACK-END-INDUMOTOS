package pe.indumotos.solicitudes.adapter.in.web;

import pe.indumotos.solicitudes.application.port.in.BorradorSolicitudUseCase;
import pe.indumotos.shared.domain.ReglaNegocioException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/solicitudes/borrador")
public class BorradorSolicitudController {
    private final BorradorSolicitudUseCase borradores;
    private final ObjectMapper mapper = new ObjectMapper();

    public BorradorSolicitudController(BorradorSolicitudUseCase borradores) {
        this.borradores = borradores;
    }

    @GetMapping
    public Map<String, Object> consultar(Authentication actor) {
        var contenido = borradores.consultar(actor.getName());
        if (contenido.isEmpty()) return Map.of();
        try { return Map.of("contenido", mapper.readTree(contenido.get())); }
        catch (Exception ex) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR); }
    }

    @PutMapping
    public void guardar(@RequestBody JsonNode contenido, Authentication actor) {
        if (!contenido.isObject() || !contenido.path("lineas").isArray()
            || contenido.path("lineas").size() > 50 || contenido.toString().length() > 20000)
            throw ReglaNegocioException.invalido("Borrador inválido");
        borradores.guardar(actor.getName(), contenido.toString());
    }

    @DeleteMapping
    public void eliminar(Authentication actor) {
        borradores.eliminar(actor.getName());
    }
}

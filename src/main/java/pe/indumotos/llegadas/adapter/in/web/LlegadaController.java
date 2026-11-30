package pe.indumotos.llegadas.adapter.in.web;

import java.util.Map;
import java.util.List;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import pe.indumotos.llegadas.application.service.RegistrarLlegada;
import pe.indumotos.llegadas.domain.Llegada;

@RestController
@RequestMapping("/api/v1/llegadas")
public class LlegadaController {
    private final RegistrarLlegada registrar;

    public LlegadaController(RegistrarLlegada registrar) {
        this.registrar = registrar;
    }

    @GetMapping("/{id}")
    public Llegada consultar(@PathVariable long id) {
        return registrar.consultar(id);
    }

    @GetMapping
    public List<Llegada> buscarPorGuia(@RequestParam String numeroGuia) {
        return registrar.buscarPorGuia(numeroGuia);
    }

    @GetMapping("/pagina")
    public RegistrarLlegada.PaginaLlegadas listar(@RequestParam(defaultValue="") String numeroGuia,
        @RequestParam(defaultValue="0") int pagina,
        @RequestParam(defaultValue="") String estado,
        @RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate fecha,
        @RequestParam(required=false) Integer cantidad,
        @RequestParam(defaultValue="") String receptor) {
        return registrar.listar(numeroGuia, pagina, estado, fecha, cantidad, receptor);
    }

    @ExceptionHandler(RegistrarLlegada.DatosInvalidos.class)
    public ResponseEntity<Map<String, Object>> invalidos(RegistrarLlegada.DatosInvalidos ex) {
        return respuestaInvalida(ex.errores());
    }

    private ResponseEntity<Map<String, Object>> respuestaInvalida(Map<String, String> errores) {
        return ResponseEntity.badRequest().body(Map.of(
            "error", "Revisa los campos indicados antes de registrar la llegada.",
            "campos", errores.keySet().stream().sorted().toList(), "errores", errores));
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    public ResponseEntity<Map<String, String>> noEncontrado() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "Llegada no encontrada"));
    }
}

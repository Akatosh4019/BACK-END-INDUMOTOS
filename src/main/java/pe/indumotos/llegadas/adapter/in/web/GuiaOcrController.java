package pe.indumotos.llegadas.adapter.in.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.llegadas.application.port.in.ExtraerBorradoresGuiaUseCase;

@RestController
@RequestMapping("/api/v1/llegadas")
public class GuiaOcrController {
    private final ExtraerBorradoresGuiaUseCase extractor;

    public GuiaOcrController(ExtraerBorradoresGuiaUseCase extractor) { this.extractor = extractor; }

    @GetMapping("/{id}/sugerencias-ocr")
    public ResponseEntity<ExtraerBorradoresGuiaUseCase.Resultado> sugerencias(
            @PathVariable long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(extractor.extraer(id));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> errorOcr(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "error", ex.getReason() == null ? "No se pudo leer la guía" : ex.getReason()));
    }
}

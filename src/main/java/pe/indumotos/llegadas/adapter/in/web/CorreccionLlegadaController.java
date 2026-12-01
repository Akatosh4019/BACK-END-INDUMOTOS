package pe.indumotos.llegadas.adapter.in.web;

import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.llegadas.application.port.in.CorregirLlegadaUseCase;
import pe.indumotos.llegadas.application.port.in.RegistrarGuiaLlegadaUseCase;

@RestController
@RequestMapping("/api/v1/llegadas")
public class CorreccionLlegadaController {
    private final CorregirLlegadaUseCase correcciones;

    public CorreccionLlegadaController(CorregirLlegadaUseCase correcciones) {
        this.correcciones = correcciones;
    }

    public record Motivo(String motivo) {}

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> retirar(@PathVariable long id, @RequestBody Motivo datos,
            Authentication usuario) {
        correcciones.retirar(id, datos == null ? null : datos.motivo(), usuario.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/papelera")
    public List<CorregirLlegadaUseCase.EnPapelera> papelera() { return correcciones.papelera(); }

    @GetMapping("/retiros")
    public List<CorregirLlegadaUseCase.RetiroHistorico> retiros(
            @RequestParam(defaultValue = "0") int pagina) {
        return correcciones.retiros(pagina);
    }

    @PostMapping("/{id}/restaurar")
    public ResponseEntity<Void> restaurar(@PathVariable long id, Authentication usuario) {
        correcciones.restaurar(id, usuario.getName());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/historial")
    public List<CorregirLlegadaUseCase.Evento> historial(@PathVariable long id) {
        return correcciones.historial(id);
    }

    @PutMapping(path = "/{id}/guias", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> reemplazar(@PathVariable long id,
            @RequestParam("imagenes") List<MultipartFile> imagenes,
            Authentication usuario) throws IOException {
        if (imagenes.size() < 1 || imagenes.size() > RegistrarGuiaLlegadaUseCase.MAX_IMAGENES)
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Adjunta entre una y tres fotos.");
        var fotos = new java.util.ArrayList<RegistrarGuiaLlegadaUseCase.ImagenNueva>();
        for (var imagen : imagenes) {
            if (imagen.isEmpty() || imagen.getSize() > RegistrarGuiaLlegadaUseCase.MAX_BYTES)
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Cada foto debe pesar hasta 5 MB.");
            fotos.add(new RegistrarGuiaLlegadaUseCase.ImagenNueva(
                    imagen.getOriginalFilename(), imagen.getContentType(), imagen.getBytes()));
        }
        correcciones.reemplazarFotos(id, fotos, usuario.getName());
        return ResponseEntity.noContent().build();
    }
}

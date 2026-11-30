package pe.indumotos.catalogo.adapter.in.web;

import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.ImagenNueva;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase.Modelo;

@RestController
@RequestMapping("/api/v1/catalogo-modelos")
public class CatalogoModeloController {
    private final GestionModelosUseCase modelos;

    public CatalogoModeloController(GestionModelosUseCase modelos) { this.modelos = modelos; }

    @GetMapping
    public List<Modelo> listar() {
        return modelos.listar();
    }

    @GetMapping("/{id}/imagen")
    public ResponseEntity<byte[]> imagen(@PathVariable long id) {
        var imagen = modelos.portada(id);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(imagen.mime())).body(imagen.contenido());
    }

    @PutMapping(value="/{id}", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public Modelo actualizar(@PathVariable long id,
        @RequestParam String descripcion, @RequestParam boolean activo,
        @RequestParam(defaultValue="false") boolean quitarImagen,
        @RequestParam(required=false) MultipartFile imagen, Authentication actor) throws Exception {
        var nueva = imagen == null || imagen.isEmpty() ? null
            : new ImagenNueva(imagen.getContentType(), imagen.getSize(), imagen.getBytes());
        return modelos.actualizar(id, descripcion, activo, quitarImagen, nueva, actor.getName());
    }
}

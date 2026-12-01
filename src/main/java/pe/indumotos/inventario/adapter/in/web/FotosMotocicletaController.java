package pe.indumotos.inventario.adapter.in.web;

import java.io.IOException;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.application.port.in.FotosMotocicletaUseCase;

/**
 * Fotografías propias de cada motocicleta. Consultar exige INVENTARIO_CONSULTAR; adjuntar y quitar,
 * FICHAS_EDITAR (reglas en SecurityConfig). Adjuntar y quitar responden la ficha ampliada actualizada,
 * el mismo contrato que usa el aplicativo móvil.
 */
@RestController
@RequestMapping("/api/v1/motocicletas/{id}/fotos")
public class FotosMotocicletaController {
    private final FotosMotocicletaUseCase fotos;
    private final FichaAmpliadaUseCase fichas;

    public FotosMotocicletaController(FotosMotocicletaUseCase fotos, FichaAmpliadaUseCase fichas) {
        this.fotos = fotos;
        this.fichas = fichas;
    }

    @GetMapping
    public List<FotosMotocicletaUseCase.Foto> listar(@PathVariable long id) {
        return fotos.listar(id);
    }

    @GetMapping("/{fotoId}")
    public ResponseEntity<byte[]> contenido(@PathVariable long id, @PathVariable long fotoId) {
        var foto = fotos.contenido(id, fotoId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType(foto.mime())).body(foto.bytes());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<FichaAmpliadaUseCase.Ficha> adjuntar(@PathVariable long id, @RequestParam MultipartFile imagen,
                                                               Authentication actor) throws IOException {
        fotos.agregar(id, imagen.getContentType(), imagen.getBytes(), actor.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(fichas.consultar(id));
    }

    @DeleteMapping("/{fotoId}")
    public FichaAmpliadaUseCase.Ficha quitar(@PathVariable long id, @PathVariable long fotoId, Authentication actor) {
        fotos.quitar(id, fotoId, actor.getName());
        return fichas.consultar(id);
    }
}

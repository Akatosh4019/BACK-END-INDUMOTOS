package pe.indumotos.catalogo.adapter.in.web;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import pe.indumotos.catalogo.domain.FichaTecnica;
import pe.indumotos.catalogo.application.port.in.FotosModeloUseCase;
import pe.indumotos.catalogo.application.port.in.GestionModelosUseCase;

/**
 * Administración del detalle de un modelo: ficha técnica, muestras de color y galería.
 * Todo exige CATALOGO_GESTIONAR (regla /api/v1/catalogo-modelos/** en SecurityConfig).
 */
@RestController
@RequestMapping("/api/v1/catalogo-modelos/{id}")
public class CatalogoFichaController {
    public record CambioColor(String color, String colorHex) {}
    public record Orden(List<Long> ids) {}

    private final GestionModelosUseCase modelos;
    private final FotosModeloUseCase fotos;

    public CatalogoFichaController(GestionModelosUseCase modelos, FotosModeloUseCase fotos) {
        this.modelos = modelos;
        this.fotos = fotos;
    }

    @GetMapping
    public GestionModelosUseCase.Detalle detalle(@PathVariable long id) { return modelos.detalle(id); }

    @PutMapping("/ficha")
    public GestionModelosUseCase.Detalle ficha(@PathVariable long id, @RequestBody FichaTecnica ficha, Authentication actor) {
        return modelos.actualizarFicha(id, ficha, actor.getName());
    }

    @PutMapping("/colores")
    public GestionModelosUseCase.Detalle color(@PathVariable long id, @RequestBody CambioColor cambio) {
        return modelos.actualizarColor(id, cambio == null ? null : cambio.color(), cambio == null ? null : cambio.colorHex());
    }

    @GetMapping("/fotos")
    public List<FotosModeloUseCase.Foto> fotos(@PathVariable long id) { return fotos.listar(id); }

    @GetMapping("/fotos/{fotoId}")
    public ResponseEntity<byte[]> foto(@PathVariable long id, @PathVariable long fotoId) {
        var foto = fotos.contenido(id, fotoId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(foto.mime()))
            .cacheControl(CacheControl.noCache()).body(foto.bytes());
    }

    @PostMapping(value = "/fotos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public FotosModeloUseCase.Foto subir(@PathVariable long id, @RequestParam MultipartFile imagen,
        @RequestParam(required = false) String color, Authentication actor) throws java.io.IOException {
        return fotos.agregar(id, color, imagen.getContentType(), imagen.getBytes(), actor.getName());
    }

    @PutMapping("/fotos/orden")
    public List<FotosModeloUseCase.Foto> reordenar(@PathVariable long id, @RequestBody Orden orden) {
        return fotos.reordenar(id, orden == null ? null : orden.ids());
    }

    @DeleteMapping("/fotos/{fotoId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable long id, @PathVariable long fotoId) { fotos.eliminar(id, fotoId); }
}

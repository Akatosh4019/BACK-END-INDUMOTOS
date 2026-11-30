package pe.indumotos.presentation;

import java.util.Map;
import java.util.List;
import java.nio.charset.StandardCharsets;
import org.springframework.http.*;
import org.springframework.web.multipart.MultipartFile;
import pe.indumotos.application.ventas.AdjuntosVentaService;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.ventas.RegistroVentasService;

@RestController
@RequestMapping("/api/v1/comercial/ventas")
public class RegistroVentasController {
    private final RegistroVentasService servicio;
    private final AdjuntosVentaService adjuntos;
    public RegistroVentasController(RegistroVentasService servicio,AdjuntosVentaService adjuntos){this.servicio=servicio;this.adjuntos=adjuntos;}
    @GetMapping public RegistroVentasService.Pagina listar(@RequestParam(defaultValue="") String buscar,@RequestParam(defaultValue="") String desde,@RequestParam(defaultValue="") String hasta,@RequestParam(defaultValue="0") int pagina,Authentication a){return servicio.listar(buscar,desde,hasta,pagina,a.getName());}
    @PostMapping(consumes=MediaType.APPLICATION_JSON_VALUE) public ResponseEntity<RegistroVentasService.Registro> crear(@RequestBody RegistroVentasService.Entrada e,Authentication a){return ResponseEntity.status(201).body(servicio.guardar(null,e,a.getName()));}
    @PutMapping(value="/{id}",consumes=MediaType.APPLICATION_JSON_VALUE) public RegistroVentasService.Registro editar(@PathVariable long id,@RequestBody RegistroVentasService.Entrada e,Authentication a){return servicio.guardar(id,e,a.getName());}
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RegistroVentasService.Registro> crearConArchivos(@RequestPart RegistroVentasService.Entrada entrada,@RequestPart(required=false) List<Long> conservar,@RequestPart(required=false) List<MultipartFile> archivos,Authentication a){return ResponseEntity.status(201).body(adjuntos.guardar(null,entrada,conservar,archivos,a.getName()));}
    @PutMapping(value="/{id}",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public RegistroVentasService.Registro editarConArchivos(@PathVariable long id,@RequestPart RegistroVentasService.Entrada entrada,@RequestPart(required=false) List<Long> conservar,@RequestPart(required=false) List<MultipartFile> archivos,Authentication a){return adjuntos.guardar(id,entrada,conservar,archivos,a.getName());}
    @GetMapping("/{id}/adjuntos") public List<AdjuntosVentaService.Adjunto> listarAdjuntos(@PathVariable long id,Authentication a){return adjuntos.listar(id,a.getName());}
    @GetMapping("/{id}/adjuntos/{adjunto}") public ResponseEntity<byte[]> archivo(@PathVariable long id,@PathVariable long adjunto,Authentication a){var f=adjuntos.descargar(id,adjunto,a.getName());return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff").header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(f.nombre(),StandardCharsets.UTF_8).build().toString()).contentType(MediaType.parseMediaType(f.tipo())).body(f.contenido());}
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> error(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()==null?"No se pudo guardar el registro":e.getReason()));}
    @ExceptionHandler(DuplicateKeyException.class) public ResponseEntity<Map<String,String>> duplicado(){return ResponseEntity.status(409).body(Map.of("error","La moto o el comprobante ya tiene un registro. Actualiza la lista."));}
}

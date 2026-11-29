package pe.indumotos.presentation;

import java.util.Map;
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
    public RegistroVentasController(RegistroVentasService servicio){this.servicio=servicio;}
    @GetMapping public RegistroVentasService.Pagina listar(@RequestParam(defaultValue="") String buscar,@RequestParam(defaultValue="") String desde,@RequestParam(defaultValue="") String hasta,@RequestParam(defaultValue="0") int pagina,Authentication a){return servicio.listar(buscar,desde,hasta,pagina,a.getName());}
    @PostMapping public ResponseEntity<RegistroVentasService.Registro> crear(@RequestBody RegistroVentasService.Entrada e,Authentication a){return ResponseEntity.status(201).body(servicio.guardar(null,e,a.getName()));}
    @PutMapping("/{id}") public RegistroVentasService.Registro editar(@PathVariable long id,@RequestBody RegistroVentasService.Entrada e,Authentication a){return servicio.guardar(id,e,a.getName());}
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> error(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()==null?"No se pudo guardar el registro":e.getReason()));}
    @ExceptionHandler(DuplicateKeyException.class) public ResponseEntity<Map<String,String>> duplicado(){return ResponseEntity.status(409).body(Map.of("error","La moto o el comprobante ya tiene un registro. Actualiza la lista."));}
}

package pe.indumotos.presentation;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.EnsamblajeService;
@RestController @RequestMapping("/api/v1/ensamblaje")
public class EnsamblajeController {
 private final EnsamblajeService s;public EnsamblajeController(EnsamblajeService s){this.s=s;}
 @GetMapping("/mecanicos") public List<String> mecanicos(Authentication a){return s.mecanicos(a.getName());}
 @GetMapping public List<EnsamblajeService.Pedido> listar(Authentication a){return s.listar(a.getName());}
 @PostMapping public EnsamblajeService.Pedido crear(@RequestBody EnsamblajeService.Entrada e,Authentication a){return s.crear(e,a.getName());}
 public record Cambio(String estado){}
 @PostMapping("/{id}/avance") public void avanzar(@PathVariable long id,@RequestBody Cambio c,Authentication a){s.avanzar(id,c.estado(),a.getName());}
 @GetMapping("/reposiciones") public List<EnsamblajeService.Envio> envios(Authentication a){return s.envios(a.getName());}
 @PostMapping("/reposiciones/{id}/enviar") public void enviar(@PathVariable long id,Authentication a){s.enviar(id,a.getName());}
 @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> error(ResponseStatusException e){return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()));}
}

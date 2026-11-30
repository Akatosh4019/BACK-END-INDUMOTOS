package pe.indumotos.presentation;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.ComercialService;

@RestController
@RequestMapping("/api/v1/comercial")
public class ComercialController {
    private final ComercialService servicio;
    public ComercialController(ComercialService servicio) {this.servicio=servicio;}
    public record Nueva(long motocicletaId,boolean requiereArmado,String observacion) {}
    public record Cambio(String accion,String motivo) {}
    public record Preparacion(String estado,String motivo) {}
    public record Venta(Long tiendaId,String referenciaPago,String comprobante,BigDecimal importe) {}
    public record Edicion(boolean requiereArmado,String observacion,String motivo,java.time.OffsetDateTime actualizadaEn) {}
    public record NuevoArmado(long motocicletaId,long mecanicoId,String observacion) {}
    @GetMapping("/mecanicos") public List<ComercialService.Mecanico> mecanicos() {return servicio.mecanicos();}
    @PostMapping("/armados") public ResponseEntity<ComercialService.PedidoArmado> armado(@RequestBody NuevoArmado d,Authentication a) {return ResponseEntity.status(201).body(servicio.pedirArmado(d.motocicletaId(),d.mecanicoId(),d.observacion(),a.getName()));}
    @GetMapping("/opciones") public List<ComercialService.Opcion> opciones() {return servicio.opciones();}
    @GetMapping("/ubicaciones") public List<ComercialService.Sede> ubicaciones() {return servicio.ubicacionesBusqueda();}
    @GetMapping("/motos/{id}/imagen") public ResponseEntity<byte[]> imagen(@PathVariable long id) {
        var foto=servicio.imagen(id);
        if(foto==null)return ResponseEntity.noContent().cacheControl(org.springframework.http.CacheControl.noCache()).build();
        return ResponseEntity.ok().contentType(org.springframework.http.MediaType.parseMediaType(foto.mime())).cacheControl(org.springframework.http.CacheControl.noCache()).body(foto.bytes());
    }
    @PutMapping("/solicitudes/{id}") public ComercialService.Solicitud editar(@PathVariable long id,@RequestBody Edicion d,Authentication a) {
        return servicio.editar(id,d.requiereArmado(),d.observacion(),d.motivo(),d.actualizadaEn(),a.getName());
    }
    @GetMapping("/motos") public ComercialService.Pagina<ComercialService.Moto> buscar(
        @RequestParam(defaultValue="") String marca,@RequestParam(defaultValue="") String modelo,
        @RequestParam(defaultValue="") String color,@RequestParam(defaultValue="") String chasis,@RequestParam(defaultValue="0") int pagina,@RequestParam(required=false) Long ubicacionId,Authentication a) {
        return servicio.buscar(marca,modelo,color,chasis,ubicacionId,pagina,a.getName());
    }
    @GetMapping("/motos/{id}") public ComercialService.Moto moto(@PathVariable long id,Authentication a) {return servicio.moto(id,a.getName());}
    @PostMapping("/solicitudes/{id}/vista") public ComercialService.Solicitud vista(@PathVariable long id,Authentication a) {return servicio.marcarVista(id,a.getName());}
    @PostMapping("/solicitudes") public ResponseEntity<ComercialService.Solicitud> crear(@RequestBody Nueva datos,Authentication a) {
        return ResponseEntity.status(201).body(servicio.crear(datos.motocicletaId(),datos.requiereArmado(),datos.observacion(),a.getName()));
    }
    @GetMapping("/solicitudes") public ComercialService.Pagina<ComercialService.Solicitud> listar(
        @RequestParam(defaultValue="mis") String vista,@RequestParam(defaultValue="") String estado,@RequestParam(defaultValue="0") int pagina,Authentication a) {
        return servicio.listar(vista,estado,pagina,a.getName());
    }
    @GetMapping("/solicitudes/{id}") public ComercialService.Solicitud detalle(@PathVariable long id,Authentication a) {return servicio.detalle(id,a.getName());}
    @GetMapping("/solicitudes/{id}/historial") public List<ComercialService.Evento> historial(@PathVariable long id,Authentication a) {return servicio.historial(id,a.getName());}
    @PostMapping("/solicitudes/{id}/cancelacion") public ComercialService.Solicitud cancelar(@PathVariable long id,@RequestBody Cambio datos,Authentication a) {
        return servicio.cancelar(id,datos.motivo(),a.getName());
    }
    @PostMapping("/solicitudes/{id}/atencion") public ComercialService.Solicitud atender(@PathVariable long id,@RequestBody Cambio datos,Authentication a) {
        return servicio.atender(id,datos.accion(),datos.motivo(),a.getName());
    }
    @PostMapping("/solicitudes/{id}/preparacion") public ComercialService.Solicitud preparar(@PathVariable long id,@RequestBody Preparacion datos,Authentication a) {
        return servicio.preparar(id,datos.estado(),datos.motivo(),a.getName());
    }
    @PostMapping("/solicitudes/{id}/venta") public ComercialService.Solicitud vender(@PathVariable long id,@RequestBody Venta datos,Authentication a) {
        return servicio.vender(id,datos.tiendaId(),datos.referenciaPago(),datos.comprobante(),datos.importe(),a.getName());
    }
    @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Map<String,String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",e.getReason()==null?"No se pudo completar la operación":e.getReason()));
    }
}

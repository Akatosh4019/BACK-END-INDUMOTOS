package pe.indumotos.presentation.ventas;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import pe.indumotos.application.ventas.solicitudes.SolicitudesVenta;

/**
 * Ventas → Buscar motos y Solicitudes de venta. Los permisos por ruta están en SecurityConfig;
 * el alcance por sede y las reglas del flujo, en {@link SolicitudesVenta}.
 */
@RestController
@RequestMapping("/api/v1/comercial")
public class SolicitudVentaController {
    private final SolicitudesVenta servicio;

    public SolicitudVentaController(SolicitudesVenta servicio) { this.servicio = servicio; }

    public record Nueva(long motocicletaId, boolean requiereArmado, String observacion) {}
    public record Cambio(String accion, String motivo) {}
    public record Preparacion(String estado, String motivo) {}
    public record Venta(Long tiendaId, String referenciaPago, String comprobante, BigDecimal importe) {}

    /** Detalle de una moto (por ejemplo, al abrir la venta desde Inventario). */
    @GetMapping("/motos/{id}")
    public SolicitudesVenta.Moto moto(@PathVariable long id, Authentication actor) {
        return servicio.moto(id, actor.getName());
    }

    /** Facturación registra que abrió la solicitud. */
    @PostMapping("/solicitudes/{id}/vista")
    public SolicitudesVenta.Solicitud vista(@PathVariable long id, Authentication actor) {
        return servicio.marcarVista(id, actor.getName());
    }

    @GetMapping("/opciones")
    public List<SolicitudesVenta.Opcion> opciones() { return servicio.opciones(); }

    @GetMapping("/motos")
    public SolicitudesVenta.Pagina<SolicitudesVenta.Moto> buscar(@RequestParam(defaultValue = "") String marca,
        @RequestParam(defaultValue = "") String modelo, @RequestParam(defaultValue = "") String color,
        @RequestParam(defaultValue = "") String chasis, @RequestParam(defaultValue = "0") int pagina, Authentication actor) {
        return servicio.buscar(marca, modelo, color, chasis, pagina, actor.getName());
    }

    @PostMapping("/solicitudes")
    public ResponseEntity<SolicitudesVenta.Solicitud> crear(@RequestBody Nueva datos, Authentication actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(servicio.crear(datos.motocicletaId(), datos.requiereArmado(), datos.observacion(), actor.getName()));
    }

    @GetMapping("/solicitudes")
    public SolicitudesVenta.Pagina<SolicitudesVenta.Solicitud> listar(@RequestParam(defaultValue = "mis") String vista,
        @RequestParam(defaultValue = "") String estado, @RequestParam(defaultValue = "0") int pagina, Authentication actor) {
        return servicio.listar(vista, estado, pagina, actor.getName());
    }

    @GetMapping("/solicitudes/{id}")
    public SolicitudesVenta.Solicitud detalle(@PathVariable long id, Authentication actor) {
        return servicio.detalle(id, actor.getName());
    }

    @GetMapping("/solicitudes/{id}/historial")
    public List<SolicitudesVenta.Evento> historial(@PathVariable long id, Authentication actor) {
        return servicio.historial(id, actor.getName());
    }

    @PostMapping("/solicitudes/{id}/cancelacion")
    public SolicitudesVenta.Solicitud cancelar(@PathVariable long id, @RequestBody Cambio datos, Authentication actor) {
        return servicio.cancelar(id, datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/atencion")
    public SolicitudesVenta.Solicitud atender(@PathVariable long id, @RequestBody Cambio datos, Authentication actor) {
        return servicio.atender(id, datos.accion(), datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/preparacion")
    public SolicitudesVenta.Solicitud preparar(@PathVariable long id, @RequestBody Preparacion datos, Authentication actor) {
        return servicio.preparar(id, datos.estado(), datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/venta")
    public SolicitudesVenta.Solicitud vender(@PathVariable long id, @RequestBody Venta datos, Authentication actor) {
        return servicio.vender(id, datos.tiendaId(), datos.referenciaPago(), datos.comprobante(), datos.importe(), actor.getName());
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(Map.of("error",
            e.getReason() == null ? "No se pudo completar la operación" : e.getReason()));
    }
}

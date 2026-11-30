package pe.indumotos.ventas.adapter.in.web;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.ventas.application.port.in.SolicitudesVentaUseCase;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.SolicitudVenta;

/**
 * Adaptador de entrada (REST): Ventas → Buscar motos y Solicitudes de venta. Solo traduce HTTP al puerto
 * {@link SolicitudesVentaUseCase}. Los permisos por ruta están en SecurityConfig; los errores de negocio los
 * responde ManejadorReglasNegocio con {"error": "..."}.
 */
@RestController
@RequestMapping("/api/v1/comercial")
public class SolicitudVentaController {
    private final SolicitudesVentaUseCase solicitudes;

    public SolicitudVentaController(SolicitudesVentaUseCase solicitudes) { this.solicitudes = solicitudes; }

    public record Nueva(long motocicletaId, boolean requiereArmado, String observacion) {}
    public record Cambio(String accion, String motivo) {}
    public record Preparacion(String estado, String motivo) {}
    public record Venta(Long tiendaId, String referenciaPago, String comprobante, BigDecimal importe) {}

    @GetMapping("/opciones")
    public List<OpcionMoto> opciones() { return solicitudes.opciones(); }

    @GetMapping("/motos")
    public Pagina<MotoVenta> buscar(@RequestParam(defaultValue = "") String marca,
        @RequestParam(defaultValue = "") String modelo, @RequestParam(defaultValue = "") String color,
        @RequestParam(defaultValue = "") String chasis, @RequestParam(defaultValue = "0") int pagina, Authentication actor) {
        return solicitudes.buscar(marca, modelo, color, chasis, pagina, actor.getName());
    }

    @PostMapping("/solicitudes")
    public ResponseEntity<SolicitudVenta> crear(@RequestBody Nueva datos, Authentication actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(solicitudes.crear(datos.motocicletaId(), datos.requiereArmado(), datos.observacion(), actor.getName()));
    }

    @GetMapping("/solicitudes")
    public Pagina<SolicitudVenta> listar(@RequestParam(defaultValue = "mis") String vista,
        @RequestParam(defaultValue = "") String estado, @RequestParam(defaultValue = "0") int pagina, Authentication actor) {
        return solicitudes.listar(vista, estado, pagina, actor.getName());
    }

    @GetMapping("/solicitudes/{id}")
    public SolicitudVenta detalle(@PathVariable long id, Authentication actor) { return solicitudes.detalle(id, actor.getName()); }

    @GetMapping("/solicitudes/{id}/historial")
    public List<EventoSolicitud> historial(@PathVariable long id, Authentication actor) {
        return solicitudes.historial(id, actor.getName());
    }

    @PostMapping("/solicitudes/{id}/cancelacion")
    public SolicitudVenta cancelar(@PathVariable long id, @RequestBody Cambio datos, Authentication actor) {
        return solicitudes.cancelar(id, datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/atencion")
    public SolicitudVenta atender(@PathVariable long id, @RequestBody Cambio datos, Authentication actor) {
        return solicitudes.atender(id, datos.accion(), datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/preparacion")
    public SolicitudVenta preparar(@PathVariable long id, @RequestBody Preparacion datos, Authentication actor) {
        return solicitudes.preparar(id, datos.estado(), datos.motivo(), actor.getName());
    }

    @PostMapping("/solicitudes/{id}/venta")
    public SolicitudVenta vender(@PathVariable long id, @RequestBody Venta datos, Authentication actor) {
        return solicitudes.vender(id, datos.tiendaId(), datos.referenciaPago(), datos.comprobante(), datos.importe(), actor.getName());
    }
}

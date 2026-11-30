package pe.indumotos.ventas.adapter.in.web;

import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.ventas.application.port.in.SolicitudesVentaUseCase;
import pe.indumotos.ventas.domain.EventoSolicitud;
import pe.indumotos.ventas.domain.MotoVenta;
import pe.indumotos.ventas.domain.OpcionMoto;
import pe.indumotos.ventas.domain.Pagina;
import pe.indumotos.ventas.domain.SedeBusqueda;
import pe.indumotos.ventas.domain.SolicitudVenta;

/** Adaptador de entrada (REST): Buscar motos y Solicitudes de venta. Solo traduce HTTP al puerto. */
@RestController
@RequestMapping("/api/v1/comercial")
public class SolicitudVentaController {
    private final SolicitudesVentaUseCase servicio;

    public SolicitudVentaController(SolicitudesVentaUseCase servicio) { this.servicio = servicio; }

    public record Nueva(long motocicletaId, boolean requiereArmado, String observacion) {}
    public record Cambio(String accion, String motivo) {}
    public record Edicion(boolean requiereArmado, String observacion, String motivo, OffsetDateTime actualizadaEn) {}

    @GetMapping("/opciones")
    public List<OpcionMoto> opciones() { return servicio.opciones(); }

    @GetMapping("/ubicaciones")
    public List<SedeBusqueda> ubicaciones() { return servicio.ubicaciones(); }

    /** Foto de referencia del modelo; 204 si no hay. */
    @GetMapping("/motos/{id}/imagen")
    public ResponseEntity<byte[]> imagen(@PathVariable long id) {
        var foto = servicio.foto(id);
        if (foto == null) return ResponseEntity.noContent().cacheControl(CacheControl.noCache()).build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(foto.mime())).cacheControl(CacheControl.noCache())
            .body(foto.contenido());
    }

    @GetMapping("/motos")
    public Pagina<MotoVenta> buscar(@RequestParam(defaultValue = "") String marca, @RequestParam(defaultValue = "") String modelo,
                                    @RequestParam(defaultValue = "") String color, @RequestParam(defaultValue = "") String chasis,
                                    @RequestParam(defaultValue = "0") int pagina, @RequestParam(required = false) Long ubicacionId,
                                    Authentication a) {
        return servicio.buscar(marca, modelo, color, chasis, ubicacionId, pagina, a.getName());
    }

    @GetMapping("/motos/{id}")
    public MotoVenta moto(@PathVariable long id, Authentication a) { return servicio.moto(id, a.getName()); }

    @PostMapping("/solicitudes")
    public ResponseEntity<SolicitudVenta> crear(@RequestBody Nueva datos, Authentication a) {
        return ResponseEntity.status(201).body(servicio.crear(datos.motocicletaId(), datos.requiereArmado(), datos.observacion(), a.getName()));
    }

    @GetMapping("/solicitudes")
    public Pagina<SolicitudVenta> listar(@RequestParam(defaultValue = "mis") String vista, @RequestParam(defaultValue = "") String estado,
                                         @RequestParam(defaultValue = "0") int pagina, Authentication a) {
        return servicio.listar(vista, estado, pagina, a.getName());
    }

    @GetMapping("/solicitudes/{id}")
    public SolicitudVenta detalle(@PathVariable long id, Authentication a) { return servicio.detalle(id, a.getName()); }

    @PutMapping("/solicitudes/{id}")
    public SolicitudVenta editar(@PathVariable long id, @RequestBody Edicion d, Authentication a) {
        return servicio.editar(id, d.requiereArmado(), d.observacion(), d.motivo(), d.actualizadaEn(), a.getName());
    }

    @PostMapping("/solicitudes/{id}/vista")
    public SolicitudVenta vista(@PathVariable long id, Authentication a) { return servicio.marcarVista(id, a.getName()); }

    @GetMapping("/solicitudes/{id}/historial")
    public List<EventoSolicitud> historial(@PathVariable long id, Authentication a) { return servicio.historial(id, a.getName()); }

    @PostMapping("/solicitudes/{id}/cancelacion")
    public SolicitudVenta cancelar(@PathVariable long id, @RequestBody Cambio datos, Authentication a) {
        return servicio.cancelar(id, datos.motivo(), a.getName());
    }

    @PostMapping("/solicitudes/{id}/atencion")
    public SolicitudVenta atender(@PathVariable long id, @RequestBody Cambio datos, Authentication a) {
        return servicio.atender(id, datos.accion(), datos.motivo(), a.getName());
    }
}

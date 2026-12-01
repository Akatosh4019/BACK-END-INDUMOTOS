package pe.indumotos.inventario.adapter.in.web;

import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import pe.indumotos.inventario.application.port.in.ConsultarMotocicletasFiltradasUseCase;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase;
import pe.indumotos.inventario.application.port.in.RecorridoMotocicletaUseCase;

/** Consultas de solo lectura: recorrido de una moto y estado de varias motos. */
@RestController
@RequestMapping("/api/v1")
public class SeguimientoMotoController {
    private final RecorridoMotocicletaUseCase recorrido;
    private final DisponibilidadUseCase disponibilidad;

    private final ConsultarMotocicletasFiltradasUseCase inventario;

    public SeguimientoMotoController(RecorridoMotocicletaUseCase recorrido,
            DisponibilidadUseCase disponibilidad,
            ConsultarMotocicletasFiltradasUseCase inventario) {
        this.recorrido = recorrido;
        this.disponibilidad = disponibilidad;
        this.inventario = inventario;
    }

    public record EstadoResumen(long id, String estado, boolean puedeOfrecerse) {}

    public record Candidata(
            long id, String marca, String modelo, String color, String chasisVista) {}

    @GetMapping("/motocicletas/recorridos")
    public List<Candidata> buscar(@RequestParam String chasis) {
        if (chasis.isBlank() || chasis.length() > 120)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica un chasis válido");
        return inventario.consultar(null, null, null, chasis, null, null, 0, 10)
                .items()
                .stream()
                .map(moto -> new Candidata(
                        moto.id(), moto.marca(), moto.modelo(), moto.color(), moto.chasisVista()))
                .toList();
    }

    @GetMapping("/motocicletas/{id}/recorrido")
    public RecorridoMotocicletaUseCase.Recorrido recorrido(@PathVariable long id) {
        return recorrido.consultar(id);
    }

    /**
     * Estado de disponibilidad de las motos que se ven en una página del inventario (máximo 50).
     */
    @GetMapping("/disponibilidad/estados")
    public List<EstadoResumen> estados(@RequestParam List<Long> ids) {
        if (ids.isEmpty() || ids.size() > 50)
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Envía entre 1 y 50 motocicletas");
        return ids.stream().distinct().map(id -> {
            var unidad = disponibilidad.consultar(id);
            return new EstadoResumen(unidad.id(), unidad.estado(), unidad.puedeOfrecerse());
        }).toList();
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of(
                "error",
                ex.getReason() == null ? "No se pudo completar la operación" : ex.getReason()));
    }
}

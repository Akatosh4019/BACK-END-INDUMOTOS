package pe.indumotos.trabajadores.adapter.in.web;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.shared.adapter.in.web.ManejadorReglasNegocio;
import pe.indumotos.shared.domain.ReglaNegocioException;
import pe.indumotos.trabajadores.application.port.in.ConsultarDniUseCase;

/** Autocompletar el registro de un trabajador a partir de su DNI. Solo para quien puede crear cuentas (USUARIOS_CREAR). */
@RestController
@RequestMapping("/api/v1/consulta-dni")
public class ConsultaDniController {
    private final ConsultarDniUseCase dni;

    public ConsultaDniController(ConsultarDniUseCase dni) { this.dni = dni; }

    @GetMapping("/{dni}")
    public ResponseEntity<?> consultar(@PathVariable String dni) {
        try {
            return ResponseEntity.ok(this.dni.consultar(dni));
        } catch (ReglaNegocioException e) {
            return ResponseEntity.status(ManejadorReglasNegocio.estado(e.motivo())).body(Map.of("error", e.getMessage()));
        }
    }
}

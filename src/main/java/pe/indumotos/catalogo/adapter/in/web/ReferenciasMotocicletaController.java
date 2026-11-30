package pe.indumotos.catalogo.adapter.in.web;
import org.springframework.web.bind.annotation.*;
import pe.indumotos.catalogo.application.port.in.ReferenciasMotocicletasUseCase;
@RestController
@RequestMapping("/api/v1/referencias-motocicletas")
public class ReferenciasMotocicletaController {
    private final ReferenciasMotocicletasUseCase referencias;
    public ReferenciasMotocicletaController(ReferenciasMotocicletasUseCase referencias) { this.referencias=referencias; }
    @GetMapping public ReferenciasMotocicletasUseCase.Referencias listar() { return referencias.listar(); }
}

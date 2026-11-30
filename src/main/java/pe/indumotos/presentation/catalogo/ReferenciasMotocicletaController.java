package pe.indumotos.presentation.catalogo;
import org.springframework.web.bind.annotation.*;
import pe.indumotos.application.catalogo.ReferenciasMotocicletas;
@RestController
@RequestMapping("/api/v1/referencias-motocicletas")
public class ReferenciasMotocicletaController {
    private final ReferenciasMotocicletas referencias;
    public ReferenciasMotocicletaController(ReferenciasMotocicletas referencias) { this.referencias=referencias; }
    @GetMapping public ReferenciasMotocicletas.Referencias listar() { return referencias.listar(); }
}

package pe.indumotos.inventario.adapter.in.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.inventario.application.port.in.FichaAmpliadaUseCase;
import pe.indumotos.inventario.domain.FichaAmpliada;

/**
 * Ficha ampliada de una motocicleta. Consultar exige INVENTARIO_CONSULTAR y guardar FICHAS_EDITAR
 * (reglas en SecurityConfig). El mismo contrato lo usan la web y el aplicativo móvil.
 */
@RestController
@RequestMapping("/api/v1/motocicletas/{id}/ficha-ampliada")
public class FichaAmpliadaController {
    private final FichaAmpliadaUseCase fichas;

    public FichaAmpliadaController(FichaAmpliadaUseCase fichas) {
        this.fichas = fichas;
    }

    @GetMapping
    public FichaAmpliadaUseCase.Ficha consultar(@PathVariable long id) {
        return fichas.consultar(id);
    }

    @PutMapping
    public FichaAmpliadaUseCase.Ficha guardar(@PathVariable long id, @RequestBody FichaAmpliada datos,
                                              Authentication actor) {
        return fichas.guardar(id, datos, actor.getName());
    }

    @GetMapping("/historial")
    public java.util.List<FichaAmpliadaUseCase.Cambio> historial(@PathVariable long id) {
        return fichas.historial(id);
    }
}

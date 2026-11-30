package pe.indumotos.catalogo.adapter.in.web;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import pe.indumotos.catalogo.application.port.in.TiposMotoUseCase;
import pe.indumotos.seguridad.application.port.in.PermisosUseCase;

/**
 * Tipos de moto. Leer requiere CATALOGO_GESTIONAR o CATALOGO_VER; crear y editar,
 * CATALOGO_GESTIONAR (ver SecurityConfig). Solo la administración ve los inactivos.
 */
@RestController
@RequestMapping("/api/v1/catalogo-tipos")
public class CatalogoTipoController {
    private final TiposMotoUseCase tipos;
    private final PermisosUseCase permisos;

    public CatalogoTipoController(TiposMotoUseCase tipos, PermisosUseCase permisos) {
        this.tipos = tipos;
        this.permisos = permisos;
    }

    @GetMapping
    public List<TiposMotoUseCase.Tipo> listar(@RequestParam(defaultValue = "false") boolean incluirInactivos,
        org.springframework.security.core.Authentication actor) {
        boolean administra = actor != null && permisos.permitido(actor.getName(), "CATALOGO_GESTIONAR");
        return tipos.listar(incluirInactivos && administra);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TiposMotoUseCase.Tipo crear(@RequestBody TiposMotoUseCase.Datos datos) { return tipos.crear(datos); }

    @PutMapping("/{id}")
    public TiposMotoUseCase.Tipo actualizar(@PathVariable long id, @RequestBody TiposMotoUseCase.Datos datos) {
        return tipos.actualizar(id, datos);
    }
}

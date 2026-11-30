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
import pe.indumotos.catalogo.application.service.TiposMoto;
import pe.indumotos.seguridad.application.service.PermisoService;

/**
 * Tipos de moto. Leer requiere CATALOGO_GESTIONAR o CATALOGO_VER; crear y editar,
 * CATALOGO_GESTIONAR (ver SecurityConfig). Solo la administración ve los inactivos.
 */
@RestController
@RequestMapping("/api/v1/catalogo-tipos")
public class CatalogoTipoController {
    private final TiposMoto tipos;
    private final PermisoService permisos;

    public CatalogoTipoController(TiposMoto tipos, PermisoService permisos) {
        this.tipos = tipos;
        this.permisos = permisos;
    }

    @GetMapping
    public List<TiposMoto.Tipo> listar(@RequestParam(defaultValue = "false") boolean incluirInactivos,
        org.springframework.security.core.Authentication actor) {
        boolean administra = actor != null && permisos.permitido(actor.getName(), "CATALOGO_GESTIONAR");
        return tipos.listar(incluirInactivos && administra);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TiposMoto.Tipo crear(@RequestBody TiposMoto.Datos datos) { return tipos.crear(datos); }

    @PutMapping("/{id}")
    public TiposMoto.Tipo actualizar(@PathVariable long id, @RequestBody TiposMoto.Datos datos) {
        return tipos.actualizar(id, datos);
    }
}

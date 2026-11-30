package pe.indumotos.ventas.adapter.out.modulos;

import org.springframework.stereotype.Component;
import pe.indumotos.seguridad.application.service.PermisoService;
import pe.indumotos.ventas.application.port.out.PermisosPort;

/** Adaptador de salida hacia el módulo de seguridad: permisos efectivos de la cuenta. */
@Component
public class PermisosSeguridadAdapter implements PermisosPort {
    private final PermisoService permisos;

    public PermisosSeguridadAdapter(PermisoService permisos) { this.permisos = permisos; }

    @Override
    public boolean permitido(String usuario, String permiso) { return permisos.permitido(usuario, permiso); }
}

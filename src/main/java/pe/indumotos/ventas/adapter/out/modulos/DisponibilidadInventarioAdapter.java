package pe.indumotos.ventas.adapter.out.modulos;

import org.springframework.stereotype.Component;
import pe.indumotos.inventario.application.service.DisponibilidadService;
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.domain.DisponibilidadUnidad;

/** Adaptador de salida hacia el módulo de inventario: Ventas usa la misma disponibilidad que Inventario. */
@Component
public class DisponibilidadInventarioAdapter implements DisponibilidadMotosPort {
    private final DisponibilidadService disponibilidad;

    public DisponibilidadInventarioAdapter(DisponibilidadService disponibilidad) { this.disponibilidad = disponibilidad; }

    @Override
    public DisponibilidadUnidad consultar(long motoId) {
        var u = disponibilidad.consultar(motoId);
        return new DisponibilidadUnidad(u.id(), u.chasis(), u.marca(), u.modelo(), u.color(), u.ubicacion(), u.estado(),
            u.motivo(), u.puedeOfrecerse(), u.actualizadoEn());
    }
}

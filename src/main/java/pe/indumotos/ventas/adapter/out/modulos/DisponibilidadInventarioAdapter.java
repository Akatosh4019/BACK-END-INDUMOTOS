package pe.indumotos.ventas.adapter.out.modulos;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import pe.indumotos.inventario.application.port.in.DisponibilidadUseCase;
import pe.indumotos.ventas.application.port.out.DisponibilidadMotosPort;
import pe.indumotos.ventas.domain.DisponibilidadUnidad;

/** Adaptador de salida hacia el módulo de inventario: Ventas usa la misma disponibilidad que Inventario. */
@Component
public class DisponibilidadInventarioAdapter implements DisponibilidadMotosPort {
    private final DisponibilidadUseCase disponibilidad;

    public DisponibilidadInventarioAdapter(DisponibilidadUseCase disponibilidad) { this.disponibilidad = disponibilidad; }

    @Override
    public Map<Long, DisponibilidadUnidad> consultarVarias(List<Long> motoIds) {
        Map<Long, DisponibilidadUnidad> unidades = new LinkedHashMap<>();
        for (var u : disponibilidad.consultarVarias(motoIds))
            unidades.put(u.id(), new DisponibilidadUnidad(u.id(), u.chasis(), u.marca(), u.modelo(), u.color(),
                u.ubicacion(), u.estado(), u.motivo(), u.puedeOfrecerse(), u.actualizadoEn()));
        return unidades;
    }
}

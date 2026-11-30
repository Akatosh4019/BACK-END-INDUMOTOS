package pe.indumotos.ventas.application.port.out;

import java.util.List;
import java.util.Map;
import pe.indumotos.ventas.domain.DisponibilidadUnidad;

/** Puerto de salida: disponibilidad de las motos (la calcula el módulo de inventario con sus reglas). */
public interface DisponibilidadMotosPort {
    /** Disponibilidad de varias motos con una sola consulta; las que no existen no aparecen en el mapa. */
    Map<Long, DisponibilidadUnidad> consultarVarias(List<Long> motoIds);
}

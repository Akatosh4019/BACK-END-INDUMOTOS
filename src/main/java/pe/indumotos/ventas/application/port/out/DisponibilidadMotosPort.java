package pe.indumotos.ventas.application.port.out;

import pe.indumotos.ventas.domain.DisponibilidadUnidad;

/** Puerto de salida: disponibilidad de una moto (la calcula el módulo de inventario con sus reglas). */
public interface DisponibilidadMotosPort {
    DisponibilidadUnidad consultar(long motoId);
}

package pe.indumotos.ventas.domain;

import java.time.OffsetDateTime;

/** Lo que Ventas necesita saber de la disponibilidad de una moto (la calcula el módulo de inventario). */
public record DisponibilidadUnidad(long id, String chasis, String marca, String modelo, String color, String ubicacion,
    String estado, String motivo, boolean puedeOfrecerse, OffsetDateTime actualizadoEn) {}

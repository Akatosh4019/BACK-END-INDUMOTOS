package pe.indumotos.ventas.domain;

import java.time.OffsetDateTime;

/**
 * Unidad vista desde Ventas. Nunca lleva el chasis completo, el motor ni la DUA (solo {@code chasisVista}).
 * {@code solicitudesActivas}: cuántos pedidos abiertos tiene, de cualquier vendedor.
 */
public record MotoVenta(long id, String marca, String modelo, String color, String chasisVista, String ubicacion,
    String preparacion, String disponibilidad, String motivo, boolean puedeSolicitar,
    boolean solicitudPropiaActiva, int solicitudesActivas, OffsetDateTime actualizadoEn) {}

package pe.indumotos.ventas.domain;

import java.time.OffsetDateTime;

/**
 * Unidad vista desde Ventas. Lleva chasis completo, motor, DUA e ítem porque el vendedor y Facturación los copian para
 * distinguir unidades del mismo modelo y color (documento de flujo comercial).
 * {@code armadoPendiente}: tiene un pedido de ensamblaje sin terminar.
 */
public record MotoVenta(long id, String marca, String modelo, String color, String chasis, String numeroMotor,
    String dua, String itemDua, String ubicacion, String preparacion, String disponibilidad, String motivo,
    boolean puedeSolicitar, boolean solicitudPropiaActiva, boolean armadoPendiente, OffsetDateTime actualizadoEn) {}

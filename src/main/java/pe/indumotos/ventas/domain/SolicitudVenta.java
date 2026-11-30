package pe.indumotos.ventas.domain;

import java.time.OffsetDateTime;

/**
 * Solicitud de venta de una unidad concreta. Los estados y transiciones están en {@link FlujoSolicitudVenta}.
 * {@code vistaPor}/{@code vistaEn}: primera lectura de Facturación (no confirma venta ni armado).
 */
public record SolicitudVenta(long id, long motocicletaId, String solicitante, String responsable, String tienda,
    String estado, boolean requiereArmado, String observacion, OffsetDateTime creadaEn,
    OffsetDateTime actualizadaEn, String vistaPor, OffsetDateTime vistaEn, MotoVenta moto) {}

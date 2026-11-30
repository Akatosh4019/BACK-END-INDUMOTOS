package pe.indumotos.ventas.domain;

import java.time.OffsetDateTime;

/** Un paso del historial de una solicitud de venta (quién, cuándo y por qué). */
public record EventoSolicitud(String estado, String motivo, String actor, OffsetDateTime fecha) {}

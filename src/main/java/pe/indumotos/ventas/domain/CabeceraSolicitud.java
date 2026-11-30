package pe.indumotos.ventas.domain;

/** Datos mínimos de una solicitud bloqueada para cambiarla. */
public record CabeceraSolicitud(long id, long motoId, long solicitanteId, String estado) {}

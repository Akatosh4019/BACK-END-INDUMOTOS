-- Una solicitud comercial no reserva ni modifica el inventario.
DROP INDEX ux_solicitud_venta_activa;
CREATE UNIQUE INDEX ux_solicitud_venta_activa_por_solicitante
 ON solicitud_venta(id_motocicleta,id_solicitante)
 WHERE estado IN ('PENDIENTE','EN_ATENCION','CANCELACION_SOLICITADA');

-- Cada solicitud de venta queda asociada a la tienda del vendedor que la crea.
-- Así la bandeja del equipo muestra a Facturación solo las solicitudes de sus tiendas.
ALTER TABLE solicitud_venta ADD COLUMN id_tienda BIGINT REFERENCES ubicacion(id_ubicacion);

-- Solicitudes ya creadas: la tienda principal actual de quien la pidió (Administración queda sin tienda).
UPDATE solicitud_venta s SET id_tienda = ut.id_tienda
FROM usuario_tienda ut WHERE ut.id_usuario = s.id_solicitante;

CREATE INDEX ix_solicitud_venta_tienda ON solicitud_venta(id_tienda, creada_en DESC);

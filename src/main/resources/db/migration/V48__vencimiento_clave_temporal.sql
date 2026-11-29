-- Vencimiento de la contraseña inicial o temporal que entrega Administración.
-- Si la persona no la reemplaza a tiempo, ya no sirve para ingresar y Administración debe asignar otra.
ALTER TABLE usuario ADD COLUMN clave_temporal_vence TIMESTAMPTZ;

-- Las contraseñas pendientes que ya existen reciben el plazo completo desde hoy (no se invalidan de golpe).
UPDATE usuario SET clave_temporal_vence = CURRENT_TIMESTAMP + INTERVAL '72 hours' WHERE debe_cambiar_clave;

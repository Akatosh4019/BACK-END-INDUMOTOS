-- Contraseña temporal asignada por Administración: la persona debe reemplazarla al ingresar.
ALTER TABLE usuario ADD COLUMN debe_cambiar_clave BOOLEAN NOT NULL DEFAULT FALSE;

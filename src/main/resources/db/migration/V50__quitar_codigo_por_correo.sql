-- La recuperación de acceso por código al correo se retiró: queda solo la aprobación de Administración
-- con contraseña temporal. Se elimina la tabla de códigos (no contenía contraseñas, solo hashes de códigos).
DROP TABLE IF EXISTS codigo_recuperacion;
-- Las solicitudes nuevas siempre se resuelven con contraseña temporal.
UPDATE solicitud_acceso SET metodo='TEMPORAL' WHERE metodo='CORREO';

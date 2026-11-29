-- La cuenta compartida de Vitrina no tiene dueño que pueda cambiar su contraseña (PoliticaClave.esCuentaCompartida).
-- Las cuentas de Vitrina creadas antes de esa regla quedaron con el cambio obligatorio pendiente: el sistema les
-- exigía cambiarla y a la vez se lo impedía. Su contraseña la gestiona Administración desde Trabajadores.
UPDATE usuario u SET debe_cambiar_clave = false, clave_temporal_vence = NULL
FROM rol r
WHERE r.id_rol = u.id_rol AND r.codigo = 'VITRINA' AND u.debe_cambiar_clave;

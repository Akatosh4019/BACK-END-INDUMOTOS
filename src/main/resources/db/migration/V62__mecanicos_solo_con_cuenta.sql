-- Corrige V58/V59: un pedido de ensamblaje solo puede ir a un mecánico con cuenta activa,
-- porque el mecánico consulta y avanza sus pedidos desde su propia sesión.
-- Los nombres sueltos sin cuenta se desactivan (no se borran: pedidos antiguos los referencian por nombre).
UPDATE mecanico_taller SET activo=false WHERE id_usuario IS NULL;

-- Mecánicos disponibles: los vinculados (p. ej. Moisés, cuenta de Almacén) cuyo rol tiene el permiso de
-- preparación, y toda cuenta activa con rol Ensamblaje.
CREATE VIEW mecanico_disponible AS
SELECT m.nombre, u.id_usuario
FROM mecanico_taller m
JOIN usuario u ON u.id_usuario = m.id_usuario
WHERE m.activo AND u.estado = 'ACTIVO'
  AND EXISTS (SELECT 1 FROM rol_permiso rp JOIN permiso p ON p.id_permiso = rp.id_permiso
              WHERE rp.id_rol = u.id_rol AND p.codigo = 'PREPARACION_ACTUALIZAR')
UNION
SELECT upper(u.nombre_completo), u.id_usuario
FROM usuario u
JOIN rol r ON r.id_rol = u.id_rol
WHERE u.estado = 'ACTIVO' AND r.codigo = 'ENSAMBLAJE'
  AND NOT EXISTS (SELECT 1 FROM mecanico_taller m WHERE m.id_usuario = u.id_usuario);

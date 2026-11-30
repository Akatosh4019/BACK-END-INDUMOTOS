ALTER TABLE mecanico_taller ADD COLUMN id_usuario BIGINT UNIQUE REFERENCES usuario(id_usuario);
UPDATE mecanico_taller m SET id_usuario=u.id_usuario FROM usuario u
WHERE upper(u.nombre_usuario)=m.nombre AND u.estado='ACTIVO';
ALTER TABLE pedido_armado ADD COLUMN id_destinatario BIGINT REFERENCES usuario(id_usuario);
ALTER TABLE pedido_armado ADD COLUMN visto_por BIGINT REFERENCES usuario(id_usuario);
ALTER TABLE pedido_armado ADD COLUMN visto_en TIMESTAMPTZ;
UPDATE pedido_armado p SET id_destinatario=coalesce(p.id_mecanico,m.id_usuario)
FROM mecanico_taller m WHERE m.nombre=upper(p.mecanico_nombre);
UPDATE pedido_armado SET id_destinatario=id_mecanico WHERE id_destinatario IS NULL AND id_mecanico IS NOT NULL;
ALTER TABLE pedido_armado ADD CONSTRAINT ck_lectura_armado CHECK((visto_por IS NULL)=(visto_en IS NULL));
ALTER TABLE pedido_armado_evento ADD COLUMN motivo VARCHAR(1000) NOT NULL DEFAULT '';
CREATE INDEX ix_armado_destinatario ON pedido_armado(id_destinatario,id_pedido DESC);

DELETE FROM rol_permiso rp USING rol r,permiso p WHERE rp.id_rol=r.id_rol AND rp.id_permiso=p.id_permiso AND r.codigo='ENSAMBLAJE' AND p.codigo IN ('SOLICITUDES_CONSULTAR','SOLICITUDES_AVANZAR');

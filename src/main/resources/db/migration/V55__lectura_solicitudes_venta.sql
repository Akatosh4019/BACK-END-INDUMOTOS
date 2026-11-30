ALTER TABLE solicitud_venta ADD COLUMN vista_por BIGINT REFERENCES usuario(id_usuario);
ALTER TABLE solicitud_venta ADD COLUMN vista_en TIMESTAMPTZ;
ALTER TABLE solicitud_venta ADD CONSTRAINT ck_solicitud_vista CHECK ((vista_por IS NULL) = (vista_en IS NULL));

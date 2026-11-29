-- Datos completos del trabajador: tipo de documento, correo, quién creó la cuenta y
-- obligación de cambiar la contraseña inicial que entrega Administración.
ALTER TABLE usuario
    ADD COLUMN tipo_documento VARCHAR(12),
    ADD COLUMN correo VARCHAR(160),
    ADD COLUMN id_creador BIGINT REFERENCES usuario(id_usuario),
    ADD COLUMN debe_cambiar_clave BOOLEAN NOT NULL DEFAULT false;

-- Los documentos ya registrados conservan su valor; se clasifican sin inventar datos.
UPDATE usuario SET tipo_documento = CASE
    WHEN documento ~ '^[0-9]{8}$' THEN 'DNI'
    WHEN documento IS NOT NULL THEN 'OTRO'
END;

ALTER TABLE usuario ADD CONSTRAINT ck_usuario_tipo_documento
    CHECK (tipo_documento IS NULL OR tipo_documento IN ('DNI', 'CE', 'PASAPORTE', 'OTRO'));
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_documento_con_tipo
    CHECK ((documento IS NULL) = (tipo_documento IS NULL));
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_dni_ocho_digitos
    CHECK (tipo_documento IS DISTINCT FROM 'DNI' OR documento ~ '^[0-9]{8}$');
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_correo
    CHECK (correo IS NULL OR correo ~* '^[^@\s]+@[^@\s]+\.[^@\s]+$');

CREATE UNIQUE INDEX ux_usuario_correo ON usuario (lower(correo)) WHERE correo IS NOT NULL;

-- Bitácora de los datos nuevos (la función de V34 no se modifica).
CREATE FUNCTION auditar_contacto_usuario() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO bitacora_cambio(entidad, entidad_id, accion, datos_antes, datos_despues, actor)
    VALUES ('usuario', NEW.id_usuario, 'UPDATE',
        jsonb_build_object('correo', OLD.correo, 'tipoDocumento', OLD.tipo_documento),
        jsonb_build_object('correo', NEW.correo, 'tipoDocumento', NEW.tipo_documento),
        NULLIF(current_setting('indumotos.actor', true), ''));
    RETURN NEW;
END;
$$;
CREATE TRIGGER trg_auditar_contacto_usuario AFTER UPDATE OF correo, tipo_documento ON usuario
FOR EACH ROW WHEN (OLD.correo IS DISTINCT FROM NEW.correo OR OLD.tipo_documento IS DISTINCT FROM NEW.tipo_documento)
EXECUTE FUNCTION auditar_contacto_usuario();

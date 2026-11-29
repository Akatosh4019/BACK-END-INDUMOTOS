-- Un trabajador puede trabajar en una o varias sedes (almacén, tienda o taller); una es la principal.
-- usuario_tienda (V26) se conserva como la tienda principal que usan los módulos por tienda.
CREATE TABLE usuario_sede (
    id_usuario BIGINT NOT NULL REFERENCES usuario(id_usuario),
    id_ubicacion BIGINT NOT NULL REFERENCES ubicacion(id_ubicacion),
    principal BOOLEAN NOT NULL DEFAULT false,
    id_asignador BIGINT REFERENCES usuario(id_usuario),
    asignada_en TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_usuario, id_ubicacion)
);
CREATE UNIQUE INDEX ux_usuario_sede_principal ON usuario_sede(id_usuario) WHERE principal;
CREATE INDEX ix_usuario_sede_ubicacion ON usuario_sede(id_ubicacion);

-- Las tiendas ya asignadas pasan a ser la sede principal de cada cuenta.
INSERT INTO usuario_sede(id_usuario, id_ubicacion, principal, id_asignador, asignada_en)
SELECT id_usuario, id_tienda, true, id_asignador, asignada_en FROM usuario_tienda
ON CONFLICT DO NOTHING;

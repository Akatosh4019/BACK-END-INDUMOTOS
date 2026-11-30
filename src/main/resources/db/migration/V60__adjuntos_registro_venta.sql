CREATE TABLE registro_venta_adjunto (
 id_adjunto bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
 id_registro bigint NOT NULL REFERENCES registro_venta_comercial(id_registro),
 nombre varchar(180) NOT NULL,
 tipo varchar(30) NOT NULL CHECK(tipo IN ('image/jpeg','image/png','application/pdf')),
 contenido bytea NOT NULL CHECK(octet_length(contenido) BETWEEN 1 AND 5242880),
 creado_en timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX ix_registro_venta_adjunto_registro ON registro_venta_adjunto(id_registro);

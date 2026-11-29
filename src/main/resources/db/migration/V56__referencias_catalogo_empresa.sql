-- Combinaciones identificadas en las 25 filas proporcionadas por la empresa. No se importan motos.
INSERT INTO catalogo_motocicleta(marca,modelo,color) VALUES
('RONCO','PANTERA 200S','NEGRO AMARILLO'),
('RONCO','URBAN 1.2','NEGRO ROJO'),
('GREENLINE','VMP S1','AZUL'),
('DAVEST','SNAKE','ROJO'),
('RONCO','RC 125C','NEGRO'),
('JCH','MT200','AZUL ROJO'),
('JCH','MT200','PLATA VERDE'),
('JCH','TITAN 200','ROJO'),
('RONCO','DEMOLITION 250X','ROJO GRIS'),
('RONCO','DEMOLITION 250X','NEGRO BLANCO'),
('WANXIN','AMARU200','NEGRO ANARANJADO'),
('JCH','URBAN T-29','BLANCO'),
('RONCO','TR 150TERRA','PLATA ROJO'),
('AMAO','TEKKEN 300','NEGRO ANARANJADO'),
('ARMOT','MORA 300','NEGRO VERDE'),
('SHALOM','SHALOM 200PRO','NEGRO ROJO'),
('SHALOM','SHALOM 200BOX','VERDE'),
('RONCO','DOMINATOR 250','ANARANJADO NEGRO'),
('KATER''S','KT250-RIO','GRIS NEGRO'),
('RONCO','FLEX 5.0','ROJO'),
('ULTRA','DRIF 150','ROJO'),
('ULTRA','DRIF 150','NEGRO'),
('ARMOT','AT200-B','NEGRO ROJO'),
('ARMOT','AT150-F','ROJO NEGRO')
ON CONFLICT DO NOTHING;

INSERT INTO catalogo_modelo(marca,modelo)
SELECT DISTINCT ON (lower(btrim(marca)),lower(btrim(modelo))) marca,modelo FROM catalogo_motocicleta
ORDER BY lower(btrim(marca)),lower(btrim(modelo)),id_catalogo
ON CONFLICT DO NOTHING;

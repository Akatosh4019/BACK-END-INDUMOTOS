-- Las unidades nuevas recibidas por guía ingresan en caja.
-- El evento se crea en la misma transacción que la ficha: un borrador no crea inventario.
CREATE FUNCTION registrar_preparacion_inicial_en_caja() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
 INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)
 VALUES(NEW.id_motocicleta,'EN_CAJA','Ingreso de motocicleta nueva por guía de recepción',NEW.id_creador,NEW.creado_en);
 RETURN NEW;
END;
$$;
CREATE TRIGGER trg_motocicleta_preparacion_inicial
AFTER INSERT ON motocicleta FOR EACH ROW EXECUTE FUNCTION registrar_preparacion_inicial_en_caja();

-- Completar únicamente fichas anteriores de guías finalizadas que siguen en almacén,
-- sin preparación registrada. No reemplazar avances, motos armadas ni vendidas.
INSERT INTO preparacion_motocicleta_evento(id_motocicleta,estado,motivo,id_actor,fecha)
SELECT m.id_motocicleta,'EN_CAJA','Preparación inicial de recepción en almacén',m.id_creador,m.creado_en
FROM motocicleta m
JOIN llegada l ON l.id_llegada=m.id_llegada AND l.estado_registro='CONFIRMADA'
JOIN motocicleta_ubicacion_actual a ON a.id_motocicleta=m.id_motocicleta
JOIN ubicacion u ON u.id_ubicacion=a.id_ubicacion AND u.tipo='ALMACEN'
WHERE NOT EXISTS(SELECT 1 FROM preparacion_motocicleta_evento p WHERE p.id_motocicleta=m.id_motocicleta)
 AND NOT EXISTS(SELECT 1 FROM venta_motocicleta v WHERE v.id_motocicleta=m.id_motocicleta)
 AND NOT EXISTS(SELECT 1 FROM pedido_armado p WHERE p.id_motocicleta=m.id_motocicleta);

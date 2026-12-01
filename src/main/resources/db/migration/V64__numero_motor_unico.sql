-- Un motor identifica una sola ficha, sin distinguir mayúsculas ni espacios exteriores.
CREATE UNIQUE INDEX ux_motocicleta_numero_motor
    ON motocicleta (upper(btrim(numero_motor)));

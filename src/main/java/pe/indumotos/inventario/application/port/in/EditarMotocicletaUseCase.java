package pe.indumotos.inventario.application.port.in;

import pe.indumotos.inventario.domain.Motocicleta;

/** Caso de uso: corregir los datos de una ficha registrada (sin cambiar su llegada). */
public interface EditarMotocicletaUseCase {
    Motocicleta ejecutar(long id, String marca, String modelo, String color, String chasisCompleto,
                         String numeroMotor, String dua, String itemDua);

    /** Igual, dejando a {@code actor} como autor del cambio en la bitácora. */
    Motocicleta ejecutar(long id, String marca, String modelo, String color, String chasisCompleto,
                         String numeroMotor, String dua, String itemDua, String actor);
}

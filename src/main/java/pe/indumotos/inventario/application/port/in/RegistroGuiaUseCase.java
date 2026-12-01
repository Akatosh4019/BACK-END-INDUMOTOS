package pe.indumotos.inventario.application.port.in;

import java.util.List;

/**
 * Caso de uso: registrar por bloques las motos de una guía y finalizarla en el almacén que la
 * recibió.
 */
public interface RegistroGuiaUseCase {
    record Borrador(int posicion, String marca, String modelo, String color,
        String chasisCompleto, String numeroMotor, String dua, String itemDua) {}
    record Estado(boolean terminado, int recibidas, int registradas, List<Borrador> borradores) {}

    Estado consultar(long id);

    /** Guarda el bloque de una moto pendiente; no crea inventario hasta finalizar. */
    Estado guardar(long id, int posicion, Borrador borrador, String usuario);

    /** Registra todas las fichas, las ubica en el almacén y confirma la guía. */
    Estado finalizar(long id, long almacenId, String usuario);
}

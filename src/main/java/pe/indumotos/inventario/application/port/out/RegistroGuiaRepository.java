package pe.indumotos.inventario.application.port.out;

import java.util.List;
import pe.indumotos.inventario.application.port.in.RegistroGuiaUseCase.Borrador;

/** Puerto de salida: guía en registro, sus borradores y su confirmación. */
public interface RegistroGuiaRepository {
    /** Motos recibidas según la guía, o null si no existe. */
    Integer recibidas(long llegadaId);

    /** Bloquea la guía activa y devuelve sus motos recibidas, o null. */
    Integer bloquear(long llegadaId);

    int registradas(long llegadaId);

    boolean terminada(long llegadaId);

    List<Borrador> borradores(long llegadaId);

    boolean modeloInactivo(String marca, String modelo);

    boolean combinacionInactiva(String marca, String modelo, String color);

    /** El chasis ya está en una ficha o en otro borrador de la guía. */
    boolean chasisEnUso(long llegadaId, int posicion, String chasis);

    /** El motor ya está en una ficha o en otro borrador de la misma guía. */
    boolean motorEnUso(long llegadaId, int posicion, String numeroMotor);

    /** Agrega el modelo y la combinación al catálogo si no existían. */
    void asegurarCatalogo(String marca, String modelo, String color, String usuario);

    void guardarBorrador(long llegadaId, Borrador borrador, String usuario);

    List<Long> motosDeLaGuia(long llegadaId);

    /** Guarda el almacén, borra los borradores y deja la guía confirmada por {@code usuario}. */
    void confirmar(long llegadaId, long almacenId, String usuario);
}

package pe.indumotos.inventario.application.port.out;

/** Puerto de salida: eventos de preparación de las motos (preparacion_motocicleta_evento). */
public interface PreparacionRepository {
    void registrar(long motoId, String etapa, String motivo, long actorId);

    /** Registra la etapa solo si la moto no está ya en ella; devuelve 1 si cambió. */
    int registrarSiCambia(long motoId, String etapa, String motivo, String usuario);
}

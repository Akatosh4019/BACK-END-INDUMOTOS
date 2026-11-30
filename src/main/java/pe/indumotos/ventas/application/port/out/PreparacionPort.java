package pe.indumotos.ventas.application.port.out;

/** Puerto de salida: registra la etapa de preparación de una moto (dato único del módulo de inventario). */
public interface PreparacionPort {
    void registrar(long motoId, String etapa, String motivo, long actorId);
}

package pe.indumotos.inventario.application.port.in;

import java.util.List;
import pe.indumotos.inventario.domain.EtapaPreparacion;

/** Caso de uso: preparación física de cada moto (en caja, en espera, en ensamblaje, armada). */
public interface PreparacionMotosUseCase {
    String ARMADA = EtapaPreparacion.ARMADA;

    /** Registra la etapa de una moto; {@code actorId} es el id del usuario que la confirma. */
    void registrar(long motoId, String etapa, String motivo, long actorId);

    /**
     * Registra la etapa en varias motos, omitiendo las que ya están en ella. Devuelve cuántas
     * cambiaron.
     */
    int registrarVarias(List<Long> motoIds, String etapa, String motivo, String usuario);
}

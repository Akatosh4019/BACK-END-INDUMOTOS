package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/** Caso de uso (HU-22): estado único de cada moto y bloqueo o habilitación manual. */
public interface DisponibilidadUseCase {
    record Unidad(long id, String chasis, String marca, String modelo, String color,
        String ubicacion, String estado, String motivo, OffsetDateTime actualizadoEn,
        String registradoPor, boolean puedeOfrecerse) {}
    record Evento(String estado, String motivo, String registrador, OffsetDateTime fecha) {}
    record Pagina(List<Unidad> items, int pagina, long totalElementos) {}
    /**
     * Hechos registrados de una moto. Cada par fecha/usuario es null cuando el hecho no existe.
     * {@code ubicacion} es null si nunca se confirmó una ubicación.
     */
    record Hechos(long id, String chasis, String marca, String modelo, String color,
        String ubicacion, OffsetDateTime ubicacionEn, String ubicacionPor,
        OffsetDateTime ventaEn, String ventaPor,
        OffsetDateTime envioEn, String envioPor,
        String bloqueoEstado, String bloqueoMotivo, OffsetDateTime bloqueoEn, String bloqueoPor,
        String diferenciaCampo, OffsetDateTime diferenciaEn, String diferenciaPor,
        OffsetDateTime asignadaEn, String asignadaPor) {}

    Pagina buscar(String chasis, int pagina);

    Unidad consultar(long id);

    /**
     * Estado de varias motos con una sola consulta, en el mismo orden; las que no existen se
     * omiten.
     */
    List<Unidad> consultarVarias(List<Long> ids);

    List<Evento> historial(long id);

    /** @param estado BLOQUEADA o HABILITADA. */
    Unidad cambiar(long id, String estado, String motivo, String actor);
}

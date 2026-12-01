package pe.indumotos.inventario.application.port.in;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Caso de uso: línea de tiempo de una moto (llegada, registro, ubicaciones, envíos, disponibilidad,
 * venta).
 */
public interface RecorridoMotocicletaUseCase {
    record Moto(long id, String marca, String modelo, String color, String chasis) {}
    record Evento(String tipo, String titulo, String detalle, String origen, String destino,
        String responsable, OffsetDateTime fecha) {}
    record EnCamino(String origen, String destino, OffsetDateTime desde) {}
    record Recorrido(Moto moto, String ubicacionActual, EnCamino enCamino, boolean vendida,
            List<Evento> eventos) {}

    Recorrido consultar(long id);
}

package pe.indumotos.inventario.application.port.in;

import java.util.List;

import java.time.OffsetDateTime;

import java.time.LocalDate;

/** Puerto de entrada: casos de uso que ofrece ConsultarHistorialMotocicleta. */
public interface ConsultarHistorialMotocicletaUseCase {
    record Pagina(Unidad motocicleta, List<Evento> items, int pagina, int tamano,
        long totalElementos, int totalPaginas, List<String> fuentesDisponibles) {}

    record Evento(String clave, OffsetDateTime fecha, String tipo, String descripcion,
        String registradoPor, String origen, String destino, Long solicitudId) {}

    record Unidad(long id, String chasisCompleto, String marca, String modelo, String color) {}

    ConsultarHistorialMotocicletaUseCase.Pagina consultar(long id, LocalDate desde,
            LocalDate hasta, int pagina, int tamano);
}

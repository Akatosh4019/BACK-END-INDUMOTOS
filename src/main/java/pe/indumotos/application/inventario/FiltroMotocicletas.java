package pe.indumotos.application.inventario;

/**
 * Filtros públicos y paginación para consultar fichas de inventario.
 * Todos los filtros son opcionales; la consulta sin filtros lista las fichas paginadas.
 * {@code ubicacionId} filtra por la ubicación confirmada y {@code llegadaId} por la guía de origen.
 */
public record FiltroMotocicletas(String marca, String modelo, String color, String chasis,
    Long ubicacionId, Long llegadaId, int pagina, int tamano) {}

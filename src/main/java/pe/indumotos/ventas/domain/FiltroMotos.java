package pe.indumotos.ventas.domain;

/**
 * Filtros de "Buscar motos": marca, modelo y color exactos, el chasis completo o sus últimos 4 caracteres,
 * y opcionalmente la sede donde está la moto. Sin filtros se lista todo el inventario (paginado).
 */
public record FiltroMotos(String marca, String modelo, String color, String chasis, Long ubicacionId) {}

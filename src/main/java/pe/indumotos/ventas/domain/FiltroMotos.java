package pe.indumotos.ventas.domain;

/** Filtros de "Buscar motos": marca, modelo y color exactos, o el chasis completo o sus últimos 4 caracteres. */
public record FiltroMotos(String marca, String modelo, String color, String chasis) {}

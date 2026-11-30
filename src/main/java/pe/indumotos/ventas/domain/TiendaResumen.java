package pe.indumotos.ventas.domain;

/** Tienda con sus motos disponibles y sus ventas. */
public record TiendaResumen(long id, String nombre, long disponibles, long vendidas) {}

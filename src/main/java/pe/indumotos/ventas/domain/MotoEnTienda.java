package pe.indumotos.ventas.domain;

/** Moto disponible en el stock de una tienda. */
public record MotoEnTienda(long id, String chasis, String marca, String modelo, String color) {}

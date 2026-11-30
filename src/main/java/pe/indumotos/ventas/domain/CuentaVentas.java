package pe.indumotos.ventas.domain;

/** Cuenta activa que opera en Ventas: su id y su rol (que decide su alcance por sede). */
public record CuentaVentas(long id, String rol) {}

package pe.indumotos.ventas.domain;

/** Identificación de la moto copiada al registro de venta (se conserva aunque luego se corrija la ficha). */
public record UnidadRegistrada(String marca, String modelo, String color, String chasis, String motor, String dua,
    String itemDua) {}

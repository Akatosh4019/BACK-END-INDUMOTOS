package pe.indumotos.ventas.domain;

import java.util.List;

/** Una página de resultados. */
public record Pagina<T>(List<T> items, int pagina, long totalElementos) {}

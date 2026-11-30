package pe.indumotos.inventario.domain;

import java.util.List;

public record PaginaMotocicletas(List<MotocicletaResumen> items, int pagina, int tamano,
    long totalElementos, int totalPaginas) {}

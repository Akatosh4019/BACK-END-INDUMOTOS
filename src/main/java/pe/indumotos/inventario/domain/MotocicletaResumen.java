package pe.indumotos.inventario.domain;

import pe.indumotos.inventario.application.service.DisponibilidadService;

/**
 * Vista de inventario: evita exponer datos sensibles de la ficha completa.
 *
 * <p>{@code chasisVista} sigue oculto salvo los últimos cuatro caracteres. La guía de origen,
 * la ubicación confirmada y el estado derivado permiten ver el inventario sin abrir cada ficha.
 * {@code ubicacion} y {@code estado} son {@code null} hasta que el servicio los completa.</p>
 */
public record MotocicletaResumen(long id, String marca, String modelo, String color,
    String chasisVista, Long llegadaId, String numeroGuia, String ubicacion, String estado,
    boolean puedeOfrecerse) {

    /** Resumen leído del repositorio, todavía sin estado ni ubicación. */
    public MotocicletaResumen(long id, String marca, String modelo, String color,
        String chasisVista, Long llegadaId, String numeroGuia) {
        this(id, marca, modelo, color, chasisVista, llegadaId, numeroGuia, null, null, false);
    }

    /** Copia del resumen con el estado y la ubicación derivados por {@link DisponibilidadService}. */
    public MotocicletaResumen conEstado(String ubicacion, String estado, boolean puedeOfrecerse) {
        return new MotocicletaResumen(id, marca, modelo, color, chasisVista, llegadaId, numeroGuia,
            ubicacion, estado, puedeOfrecerse);
    }
}

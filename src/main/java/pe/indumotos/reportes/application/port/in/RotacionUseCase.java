package pe.indumotos.reportes.application.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Caso de uso: rotación de modelos y stock mínimo sugerido, de toda la empresa o de una tienda. */
public interface RotacionUseCase {
    enum Rotacion { ALTA, MEDIA, BAJA, SIN_VENTAS }

    /**
     * Datos de un modelo antes de clasificarlo. {@code tiendasSinStock}: tiendas donde no hay ninguna
     * unidad ni una en camino; solo se avisa si el modelo resulta de alta rotación.
     */
    record Fila(String marca, String modelo, long vendidas, long enAlmacen, long enTienda, long enCamino, long total,
        List<String> tiendasSinStock) {}

    record ModeloRotacion(String marca, String modelo, Rotacion rotacion, long vendidas, BigDecimal ventaMensual,
        long enAlmacen, long enTienda, long enCamino, long otrasSedes, long stock, long minimoSugerido, long faltante,
        boolean sinStockEnTienda, List<String> tiendasSinStock) {}

    record Resumen(long alta, long media, long baja, long sinVentas, long alertasTienda, long conFaltante) {}

    record Tienda(long id, String nombre) {}

    /** {@code tienda} es null cuando el reporte es de toda la empresa. */
    record ReporteRotacion(int dias, LocalDate desde, LocalDate hasta, Tienda tienda, List<Tienda> tiendas,
        String criterio, Resumen resumen, List<ModeloRotacion> modelos) {}

    /** @param dias 30, 60, 90 (por defecto) o 180; {@code tiendaId} null para toda la empresa. */
    ReporteRotacion reporte(Integer dias, Long tiendaId);
}

package pe.indumotos.reportes.application.port.in;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Caso de uso: reporte de ventas registradas por Facturación y stock actual (solo lectura). */
public interface ReportesUseCase {
    enum Periodo {
        SEMANA("7 days", "day", 7), MES("30 days", "day", 30), ANIO("12 months", "month", 12);
        private final String intervalo;
        private final String unidad;
        private final int puntos;

        Periodo(String intervalo, String unidad, int puntos) {
            this.intervalo = intervalo; this.unidad = unidad; this.puntos = puntos;
        }

        /** Duración del periodo (p. ej. "7 days"). */
        public String intervalo() { return intervalo; }
        /** Unidad de cada punto de la serie: "day" o "month". */
        public String unidad() { return unidad; }
        public int puntos() { return puntos; }
    }

    record Modelo(String marca, String modelo, long cantidad, BigDecimal importe) {}
    record Tienda(String tienda, long cantidad, BigDecimal importe) {}
    record Punto(LocalDate fecha, long cantidad) {}
    record Stock(String marca, String modelo, long total, long enAlmacen, long enTienda, long enCamino, long otrasSedes) {}
    record Sede(String sede, String tipo, long enSede, long llegando) {}
    record ReporteVentas(String periodo, LocalDate desde, LocalDate hasta, long unidadesVendidas,
        BigDecimal importeTotal, List<Modelo> masVendidos, List<Modelo> menosVendidos, List<Tienda> porTienda,
        List<Punto> serie, List<Stock> stock, List<Sede> porSede) {}

    /** @param periodo SEMANA, MES (por defecto) o ANIO. */
    ReporteVentas ventas(String periodo);

    ReporteVentas ventas(Periodo periodo);
}

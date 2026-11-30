package pe.indumotos.reportes.application.port.out;

import java.time.LocalDate;
import java.util.List;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.Periodo;
import pe.indumotos.reportes.application.port.in.ReportesUseCase.ReporteVentas;
import pe.indumotos.reportes.application.port.in.RotacionUseCase.Tienda;

/** Puerto de salida: consultas de solo lectura sobre ventas, stock y tiendas (hora de Lima). */
public interface ReportesRepository {
    /** Ventas de un modelo en una tienda. */
    record VentaModelo(String marca, String modelo, long tiendaId, long cantidad) {}
    /** Stock sin vender agrupado por ubicación; {@code destinoEnvio} no nulo si está en camino. */
    record StockModelo(String marca, String modelo, String tipoUbicacion, long ubicacionId, Long destinoEnvio, long cantidad) {}
    record MarcaModelo(String marca, String modelo) {}

    ReporteVentas ventas(Periodo periodo);

    List<Tienda> tiendasActivas();

    LocalDate hoy();

    List<VentaModelo> ventasDesde(LocalDate desde);

    List<StockModelo> stockSinVender();

    List<MarcaModelo> modelosActivos();
}
